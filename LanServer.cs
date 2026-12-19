using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Net.WebSockets;
using System.Reflection;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Threading.Channels;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.Logging;
using QRCoder;

namespace SyncPlay;

internal sealed record Adapter(IPAddress Address, string Name)
{
    public override string ToString() => Address + "  ·  " + Name;
    public static Adapter[] List() =>
        (from n in NetworkInterface.GetAllNetworkInterfaces()
         where n.OperationalStatus == OperationalStatus.Up && n.NetworkInterfaceType != NetworkInterfaceType.Loopback
         from addr in n.GetIPProperties().UnicastAddresses
         where addr.Address.AddressFamily == AddressFamily.InterNetwork && !addr.Address.ToString().StartsWith("169.254.")
         orderby n.NetworkInterfaceType == NetworkInterfaceType.Wireless80211 descending,
             addr.Address.ToString().StartsWith("192.168.") descending
         select new Adapter(addr.Address, n.Name)).ToArray();
}

internal sealed class LanServer(Room room) : IAsyncDisposable
{
    WebApplication? app;
    public string Url { get; private set; } = "";
    public byte[] InvitationQr { get; private set; } = [];

    public async Task Start(IPAddress address)
    {
        var builder = WebApplication.CreateSlimBuilder(new WebApplicationOptions
        {
            Args = [], ContentRootPath = AppContext.BaseDirectory
        });
        builder.Logging.ClearProviders();
        builder.WebHost.ConfigureKestrel(o =>
        {
            o.AddServerHeader = false;
            o.Limits.MaxRequestBodySize = 1024;
            o.Limits.MaxConcurrentConnections = 128;
            o.Limits.MaxConcurrentUpgradedConnections = 32;
            o.Listen(address, 0);
        });
        var server = builder.Build();
        app = server;
        var key = "/" + Convert.ToHexString(RandomNumberGenerator.GetBytes(16)).ToLowerInvariant() + "/";
        string authority = "";
        server.UseWebSockets(new WebSocketOptions { KeepAliveInterval = TimeSpan.FromSeconds(15) });
        server.Use(async (ctx, next) =>
        {
            var req = ctx.Request;
            var headers = ctx.Response.Headers;
            headers.CacheControl = "private, no-store";
            headers["Referrer-Policy"] = "no-referrer";
            headers["X-Content-Type-Options"] = "nosniff";
            headers["Cross-Origin-Resource-Policy"] = "same-origin";
            headers["Content-Security-Policy"] = $"default-src 'self'; connect-src 'self' ws://{authority} https://0.peerjs.com wss://0.peerjs.com; img-src 'self' data:; media-src 'self' blob:; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; object-src 'none'";
            if (req.Host.Value != authority || !(req.Path.Value?.StartsWith(key, StringComparison.Ordinal) ?? false))
            {
                ctx.Response.StatusCode = 404;
                return;
            }
            await next();
        });
        foreach (var (name, type) in new[] {
            ("index.html", "text/html"), ("online.html","text/html"), ("peerjs.min.js","text/javascript"), ("online.js","text/javascript"), ("phone-audio.js","text/javascript"), ("peerjs-LICENSE.txt","text/plain"), ("style.css", "text/css"), ("lang.js", "text/javascript"), ("app.js", "text/javascript"), ("sync.js", "text/javascript")
        })
        {
            using var stream = Assembly.GetExecutingAssembly().GetManifestResourceStream("SyncPlay.mobile." + name)
                ?? throw new FileNotFoundException(name);
            using var memory = new MemoryStream();
            stream.CopyTo(memory);
            byte[] data = memory.ToArray();
            server.MapGet(key + (name == "index.html" ? "" : name), () => Results.Bytes(data, type + "; charset=utf-8"));
        }
        server.MapGet(key + "invite.png", () => Results.Bytes(InvitationQr, "image/png"));
        server.MapMethods(key + "movie/{id}", ["GET", "HEAD"], IResult (string id) =>
            room.Stream(id) is { } movie
                ? Results.Stream(movie.File, movie.ContentType, enableRangeProcessing: true)
                : Results.NotFound());
        server.MapGet(key + "sync", async (HttpContext ctx) =>
        {
            if (!ctx.WebSockets.IsWebSocketRequest || ctx.Request.Headers.Origin != "http://" + authority)
            {
                ctx.Response.StatusCode = 403;
                return;
            }
            using WebSocket socket = await ctx.WebSockets.AcceptWebSocketAsync();
            var peer = new Peer(socket, room);
            await peer.Run(ctx.RequestAborted, server.Lifetime.ApplicationStopping);
        });
        await server.StartAsync();
        authority = new Uri(server.Urls.Single()).Authority;
        Url = "http://" + authority + key;
        InvitationQr = PngByteQRCodeHelper.GetQRCode(Url, QRCodeGenerator.ECCLevel.M, 8);
    }

    public async ValueTask DisposeAsync()
    {
        if (app == null) return;
        using var limit = new CancellationTokenSource(1500);
        try { await app.StopAsync(limit.Token); }
        catch (OperationCanceledException) { }
        await app.DisposeAsync();
        app = null;
    }
}

internal sealed class Peer(WebSocket socket, Room room)
{
    static int sequence;
    public int Number { get; } = Interlocked.Increment(ref sequence);
    volatile int ping = -1;
    volatile string status = "joining";
    public int? Rtt => ping >= 0 ? ping : null;
    public string Display => $"#{Number}   RTT {Rtt?.ToString() ?? "—"} ms   {status}";
    readonly Channel<string> output = Channel.CreateBounded<string>(new BoundedChannelOptions(12)
    {
        SingleReader = true, FullMode = BoundedChannelFullMode.DropOldest
    });
    public void Enqueue(string packet) => output.Writer.TryWrite(packet);
    async Task Send(CancellationToken token)
    {
        await foreach (var packet in output.Reader.ReadAllAsync(token))
            await socket.SendAsync(Encoding.UTF8.GetBytes(packet), WebSocketMessageType.Text, true, token);
    }
    public async Task Run(CancellationToken aborted, CancellationToken stopping)
    {
        using var cancel = CancellationTokenSource.CreateLinkedTokenSource(aborted, stopping);
        var sending = Send(cancel.Token);
        room.Enter(this);
        try
        {
            var bytes = new byte[1024];
            double since = Clock.Now;
            int messages = 0;
            while (socket.State == WebSocketState.Open && !sending.IsCompleted)
            {
                cancel.CancelAfter(20000);
                int filled = 0;
                WebSocketReceiveResult result;
                do
                {
                    if (filled >= bytes.Length) return;
                    result = await socket.ReceiveAsync(new ArraySegment<byte>(bytes, filled, bytes.Length - filled), cancel.Token);
                    if (result.MessageType != WebSocketMessageType.Text) return;
                    filled += result.Count;
                } while (!result.EndOfMessage);
                double now = Clock.Now;
                if (now - since > 1000) { since = now; messages = 0; }
                if (++messages > 40) return;
                using var doc = JsonDocument.Parse(bytes.AsMemory(0, filled), new JsonDocumentOptions { MaxDepth = 4 });
                var data = doc.RootElement;
                if (data.ValueKind != JsonValueKind.Object || !data.TryGetProperty("type", out var type)) continue;
                switch (type.GetString())
                {
                    case "ping":
                        if (!NumberField(data, "t", out double t)) break;
                        Enqueue(Room.Encode(new { type = "pong", t, received = now, sent = Clock.Now }));
                        if (NumberField(data, "rtt", out double rtt)) ping = (int)Math.Clamp(rtt, 0, 10000);
                        string mode = data.TryGetProperty("mode", out var m) && m.GetString() == "local" ? "file" : "LAN";
                        string phase = data.TryGetProperty("phase", out var p) ? p.GetString() ?? "" : "";
                        if (phase is not ("playing" or "paused" or "waiting" or "blocked" or "error")) phase = "joining";
                        var delta = NumberField(data, "drift", out var drift) ? $"{Math.Clamp(drift, -999999, 999999):+0;-0;0} ms" : "—";
                        status = $"{mode}   {phase}   Δ {delta}";
                        break;
                    case "hello": room.Refresh(this); break;
                    case "cmd":
                        if (!data.TryGetProperty("op", out var op) || !data.TryGetProperty("id", out var id)) break;
                        string action = op.GetString() ?? "";
                        if (!NumberField(data, "value", out var value) && action is not ("play" or "pause")) break;
                        room.Command(action, value, this, id.GetString());
                        break;
                }
            }
        }
        catch (Exception e) when (e is WebSocketException or OperationCanceledException or JsonException or InvalidOperationException) { }
        finally
        {
            room.Leave(this);
            output.Writer.TryComplete();
            cancel.CancelAfter(600);
            try
            {
                await sending;
                if (socket.State == WebSocketState.CloseReceived)
                    await socket.CloseOutputAsync(WebSocketCloseStatus.NormalClosure, "", cancel.Token);
            }
            catch (Exception e) when (e is WebSocketException or OperationCanceledException) { }
            if (socket.State != WebSocketState.Closed) socket.Abort();
        }
    }

    static bool NumberField(JsonElement data, string name, out double value)
    {
        value = 0;
        return data.TryGetProperty(name, out var item) && item.ValueKind == JsonValueKind.Number &&
            item.TryGetDouble(out value) && double.IsFinite(value);
    }
}
