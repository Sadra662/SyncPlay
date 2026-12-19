#if DEBUG
using System.Net;
using System.Windows.Media.Imaging;
namespace SyncPlay;

public partial class MainWindow
{
    bool verifyMode;
    internal async Task VerifyUi(string path, string prefix)
    {
        try
        {
            verifyMode = true;
            for (int pass = 0; pass < 2; pass++)
            {
                LanguageChoice.Toggle(persist: false);
                ApplyLanguage();
                var expected = LanguageChoice.English ? "Choose video or music" : "انتخاب فیلم یا آهنگ";
                if (Choose.Content as string != expected ||
                    (NearbyList.FlowDirection == System.Windows.FlowDirection.LeftToRight) != LanguageChoice.English)
                    throw new Exception("Language switch failed");
            }
            Networks.ItemsSource = new[] { new Adapter(IPAddress.Loopback, "Loopback") };
            Networks.SelectedIndex = 0;
            Volume.Value = 0;
            await Open(path);
            if (!CopyLink.IsEnabled || Qr.Source == null) throw new Exception(JoinHint.Text + Logs.Text);
            room.Command("play");
            await Task.Delay(1800);
            room.Command("pause");
            await Task.Delay(600);
            var result = room.Inspect();
            if (result.actual < 900 || vlc?.State != 4) throw new Exception("VLC play/pause failed");
            var frame = new RenderTargetBitmap((int)ActualWidth, (int)ActualHeight, 96, 96, System.Windows.Media.PixelFormats.Pbgra32);
            frame.Render(this);
            var encoder = new PngBitmapEncoder();
            encoder.Frames.Add(BitmapFrame.Create(frame));
            using (var stream = File.Create(prefix + ".png")) encoder.Save(stream);
            await Open(path);
            room.Command("seek", 5700);
            await Task.Delay(800);
            var position = room.Inspect().actual;
            if (Math.Abs(position - 5700) > 250) throw new Exception("Second load failed: " + position + " state=" + vlc?.State + " " + string.Join(", ",room.Inspect().events));
            for (int i = 0; i < 3; i++)
            {
                room.Command("seek", vlc!.Length - 850);
                room.Command("play");
                await Task.Delay(1500);
                if (room.Inspect().state.Current.Playing) throw new Exception("End failed");
                room.Command("play");
                await Task.Delay(1100);
                var replay = room.Inspect();
                if (!replay.state.Current.Playing || replay.actual is < 250 or > 2000)
                    throw new Exception("Replay failed: " + replay.actual);
            }
            room.Command("pause");
            File.WriteAllText(prefix + ".ok", $"Paused at {result.actual} ms; second file at {position} ms");
        }
        catch (Exception ex) { File.WriteAllText(prefix + ".err", ex.ToString()); }
        finally { Close(); }
    }
}

internal static class Verification
{
    static void Check(bool success, string test)
    {
        if (!success) throw new InvalidOperationException(test);
    }
    static void TestTimeline()
    {
        var t = new Timeline(12000);
        Check(t.Request("play", 0, 100, 150), "play");
        Check(!t.Advance(249) && !t.Current.Playing, "early playback");
        t.Advance(250);
        Check(t.Current.Position(1000, t.Length) == 750, "start");
        t.Request("rate", 1.5, 1000, 150);
        t.Advance(1150);
        Check(t.Current.Position(1350, t.Length) == 1200, "rate continuity");
        t.Request("seek", 9000, 1350, 150);
        t.Request("pause", 0, 1370, 150);
        t.Advance(1500);
        Check(!t.Current.Playing && t.Current.Position(2000, t.Length) == 9000, "burst");
        Check(!t.Request("rate", 9, 2000, 100) && !t.Request("seek", double.NaN, 2000, 100), "validation");
        t.Request("play", 0, 2000, 0);
        Check(t.Advance(4000) && !t.Current.Playing && t.Current.Pos == t.Length, "end");
        t.Request("play", 0, 4000, 0);
        t.Advance(4000);
        Check(t.Current.Playing && t.Current.Pos == 0, "replay");
    }
    public static async Task<int> Host(string path, string report)
    {
        try
        {
            TestTimeline();
            using var player = new Vlc(0);
            using var room = new Room();
            var file = File.OpenRead(path);
            player.Open(file.Name);
            room.Load(file, Media.Read(file, player.Length), player);
            await using var server = new LanServer(room);
            await server.Start(IPAddress.Loopback);
            File.WriteAllText(report + ".url", server.Url);
            using var output = new StreamWriter(report + ".jsonl") { AutoFlush = true };
            double until = Clock.Now + 600000;
            bool shared = true;
            while (Clock.Now < until && !File.Exists(report + ".stop"))
            {
                if (shared == File.Exists(report + ".lock")) room.AllowControls(shared = !shared);
                var (state, events, metrics, actual) = room.Inspect();
                output.WriteLine(Room.Encode(new { state, actual, status = player.State, metrics, last = events.FirstOrDefault() }));
                await Task.Delay(100);
            }
            return 0;
        }
        catch (Exception ex) { File.WriteAllText(report + ".err", ex.ToString()); return 1; }
    }
}
#endif
