using System.Diagnostics;

namespace SyncPlay;

// All wire timestamps, including playback positions, use milliseconds.
internal static class Clock
{
    static readonly Stopwatch Watch = Stopwatch.StartNew();
    public static double Now => Watch.Elapsed.TotalMilliseconds;
}

internal record Media(string Id, string Name, long Size, string Fingerprint, long Duration, string ContentType)
{
    public static string? ContentTypeFor(string path) => Path.GetExtension(path).ToLowerInvariant() switch
    {
        ".mp3" => "audio/mpeg",
        ".mp4" => "video/mp4",
        ".mov" => "video/quicktime",
        ".mkv" => "video/x-matroska",
        _ => null
    };

    internal static Media Read(FileStream file, long duration)
    {
        if (file.Length == 0 || duration <= 0) throw new InvalidDataException("فایل رسانه معتبر نیست.");
        // A cheap mismatch check for optional local playback, not an authentication hash.
        var block = new byte[(int)Math.Min(32768, file.Length)];
        uint hash = 2166136261;
        foreach (long offset in new[] { 0, (file.Length - block.Length) / 2, file.Length - block.Length })
        {
            file.Position = offset;
            file.ReadExactly(block);
            foreach (byte value in block) hash = unchecked((hash ^ value) * 16777619);
        }
        file.Position = 0;
        var type = ContentTypeFor(file.Name) ?? throw new InvalidDataException("قالب فایل پشتیبانی نمی‌شود.");
        return new Media(Guid.NewGuid().ToString("N"), Path.GetFileName(file.Name), file.Length, hash.ToString("x8"), duration, type);
    }
}

internal record Anchor(long Rev, double At, double Pos, double Rate, bool Playing, long Seek)
{
    public double Position(double now, double length) =>
        Math.Clamp(Pos + (Playing ? Math.Max(0, now - At) * Rate : 0), 0, length);
}

internal record Snapshot(string Type, string Id, double Now, Anchor Current, Anchor? Next, int Devices, bool Shared, Media? Media = null);

internal sealed class Timeline
{
    public static readonly double[] Rates = [.5, .75, 1, 1.25, 1.5, 1.75, 2];
    public Anchor Current { get; private set; } = new(0, 0, 0, 1, false, 0);
    public Anchor? Next { get; private set; }
    public long Length { get; }
    public Timeline(long length) => Length = length;

    public bool Advance(double now)
    {
        if (Next is { } next && now >= next.At)
        {
            Current = next;
            Next = null;
        }
        if (Next == null && Current.Playing && Current.Position(now, Length) >= Length)
        {
            Current = new(Current.Rev + 1, now, Length, Current.Rate, false, Current.Seek);
            return true;
        }
        return false;
    }

    public bool Request(string op, double value, double now, double lead)
    {
        Advance(now);
        // Coalesce bursts at the original deadline. Preserve a pending seek when
        // a second controller changes speed, without advancing it twice.
        var basis = Next ?? Current;
        double at = Next?.At ?? now + lead;
        double pos = basis.Position(at, Length);
        bool play = basis.Playing;
        double rate = basis.Rate;
        long seek = basis.Seek;
        switch (op)
        {
            case "play":
                if (pos >= Length) { pos = 0; seek++; }
                play = true;
                break;
            case "pause": play = false; break;
            case "seek" when double.IsFinite(value):
            case "skip" when double.IsFinite(value):
                pos = Math.Clamp(op == "skip" ? pos + value : value, 0, Length);
                if (pos >= Length) play = false;
                seek++;
                break;
            case "rate" when Rates.Contains(value): rate = value; break;
            default: return false;
        }
        Next = new(basis.Rev + 1, at, pos, rate, play, seek);
        return true;
    }

    // Track sustained decoder delay rather than letting a stalled VLC drift away.
    public void Reanchor(double now, double position, bool playing)
    {
        Current = new(Current.Rev + 1, now, Math.Clamp(position, 0, Length), Current.Rate, playing, Current.Seek);
        Next = null;
    }
}
