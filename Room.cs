using System.Collections.Concurrent;
using System.Globalization;
using System.Text.Json;

namespace SyncPlay;

internal sealed class Room : IDisposable
{
    readonly object gate = new();
    readonly CancellationTokenSource stop = new();
    readonly Task pump;
    readonly ConcurrentDictionary<Peer, byte> peers = new();
    readonly Queue<string> log = new();
    static readonly JsonSerializerOptions Json = new(JsonSerializerDefaults.Web)
    {
        DefaultIgnoreCondition = System.Text.Json.Serialization.JsonIgnoreCondition.WhenWritingNull
    };
    public static string Encode<T>(T message) => JsonSerializer.Serialize(message, Json);
    Timeline timeline = new(0);
    Vlc? vlc;
    FileStream? selected;
    Media? media;
    bool shared = true;
    long lastTime = -1;
    double nextCheck, lastBroadcast, lastMetrics;
    int badSamples;
    int pauseRetries;
    double? vlcError;
    public Room() => pump = Task.Run(Run);

    public void Load(FileStream file, Media info, Vlc engine)
    {
        lock (gate)
        {
            selected = file;
            media = info;
            vlc = engine;
            timeline = new(info.Duration);
            lastTime = -1;
            badSamples = 0;
            pauseRetries = 0;
            vlcError = null;
            Write("VLC ready");
            Broadcast(true);
        }
    }

    public void Unload()
    {
        lock (gate)
        {
            selected?.Dispose();
            selected = null;
            vlc = null;
            media = null;
            timeline = new(0);
            Broadcast(true);
        }
    }

    public (FileStream File, string ContentType)? Stream(string id)
    {
        lock (gate)
        {
            if (selected == null || media?.Id != id) return null;
            var file = new FileStream(selected.Name, FileMode.Open, FileAccess.Read, FileShare.Read,
                64 * 1024, FileOptions.Asynchronous | FileOptions.RandomAccess);
            return (file, media.ContentType);
        }
    }

    public void AllowControls(bool allow)
    {
        lock (gate) { shared = allow; Broadcast(); }
    }

    public void Enter(Peer peer)
    {
        lock (gate)
        {
            peers.TryAdd(peer, 0);
            Write($"#{peer.Number} joined");
            peer.Enqueue(Encode(State(true)));
            Broadcast();
        }
    }
    public void Leave(Peer peer)
    {
        lock (gate)
        {
            peers.TryRemove(peer, out _);
            Write($"#{peer.Number} left");
            Broadcast();
        }
    }
    public void Refresh(Peer peer)
    {
        lock (gate) peer.Enqueue(Encode(State(true)));
    }

    public void Command(string op, double value = 0, Peer? sender = null, string? id = null)
    {
        lock (gate)
        {
            if (media == null || (sender != null && (!shared || media.Id != id))) return;
            double lead = peers.IsEmpty ? 0 : Math.Clamp(100 + peers.Keys.Max(p => p.Rtt ?? 40), 125, 350);
            double now = Clock.Now;
            // Flush an expired command to the native player before replacing
            // the pending anchor, even between two ticks of the playback pump.
            if (vlc != null) Tick(vlc, now);
            if (!timeline.Request(op, value, now, lead)) return;
            string source = sender == null ? "VLC" : "#" + sender.Number;
            var a = timeline.Next!;
            Write(FormattableString.Invariant($"{source}  {op}   {a.Pos / 1000:F2}s  {a.Rate}×  +{lead:F0}ms"));
            Broadcast();
        }
    }

    Snapshot State(bool includeMedia = false) => new("state", media?.Id ?? "", Clock.Now, timeline.Current,
        timeline.Next, peers.Count + 1, shared, includeMedia ? media : null);

    public (Snapshot state, string[] events, string[] metrics, long actual) Inspect()
    {
        lock (gate)
        {
            string lag = vlcError.HasValue ? $"{vlcError:+0;-0;0} ms" : "—";
            string[] devices = [$"VLC   Δ {lag}", .. peers.Keys.OrderBy(p => p.Number).Select(p => p.Display)];
            return (State(true), log.Reverse().ToArray(), devices, vlc?.Time ?? -1);
        }
    }
    public void Write(string line)
    {
        lock (gate)
        {
            if (log.Count >= 240) log.Dequeue();
            log.Enqueue(DateTime.Now.ToString("HH:mm:ss.fff", CultureInfo.InvariantCulture) + "  " + line);
        }
    }
    void Broadcast(bool full = false)
    {
        lastBroadcast = Clock.Now;
        if (peers.IsEmpty) return;
        var packet = Encode(State(full));
        foreach (var peer in peers.Keys) peer.Enqueue(packet);
    }

    async Task Run()
    {
        using var timer = new PeriodicTimer(TimeSpan.FromMilliseconds(12));
        try
        {
            while (await timer.WaitForNextTickAsync(stop.Token))
            {
                lock (gate)
                {
                    double now = Clock.Now;
                    if (vlc != null) Tick(vlc, now);
                    if (now - lastBroadcast >= (timeline.Current.Playing ? 1600 : 4000)) Broadcast();
                    if (now - lastMetrics >= 5000 && peers.Count > 0 && timeline.Current.Playing)
                    {
                        lastMetrics = now;
                        Write(string.Join(" | ", peers.Keys.Select(p => p.Display)));
                    }
                }
            }
        }
        catch (OperationCanceledException) when (stop.IsCancellationRequested) { }
    }

    void Tick(Vlc player, double now)
    {
        var old = timeline.Current;
        bool end = timeline.Advance(now);
        var a = timeline.Current;
        if (a != old)
        {
            player.Apply(old, a, now);
            lastTime = -1;
            nextCheck = now + 320;
            badSamples = 0;
            pauseRetries = a.Playing || a.Pos >= timeline.Length ? 0 : 3;
            vlcError = null;
            if (end) { Write("End"); Broadcast(); }
        }
        if (timeline.Next != null || now < nextCheck) return;
        if (!a.Playing)
        {
            if (pauseRetries > 0)
            {
                nextCheck = now + 350;
                pauseRetries--;
                if (Math.Abs(player.Time - a.Pos) > 65)
                    player.Apply(a with { Seek = -1 }, a, now);
                else pauseRetries = 0;
            }
            return;
        }
        nextCheck = now + 25;
        int state = player.State;
        if (state is 6 or 7)
        {
            timeline.Reanchor(now, state == 6 ? timeline.Length : a.Position(now, timeline.Length), false);
            Write(state == 6 ? "End" : "VLC decode error");
            Broadcast();
            return;
        }
        // VLC time advances in coarse steps. Only use fresh samples, never
        // mistake a cached time value between two ticks for drift.
        long raw = player.Time;
        if (raw < 0 || raw == lastTime) return;
        bool first = lastTime < 0;
        lastTime = raw;
        if (first) return;
        double drift = raw - a.Position(now, timeline.Length);
        vlcError = drift;
        badSamples = Math.Abs(drift) > 85 * Math.Max(1, a.Rate) ? badSamples + 1 : 0;
        if (badSamples >= 2)
        {
            timeline.Reanchor(now, raw, true);
            Write($"VLC clock correction  {drift:+0;-0;0} ms");
            badSamples = 0;
            Broadcast();
        }
    }

    public void Dispose()
    {
        stop.Cancel();
        pump.GetAwaiter().GetResult();
        stop.Dispose();
        Unload();
    }
}
