using System.Runtime.InteropServices;
using Microsoft.Win32;

namespace SyncPlay;

// VLC 3's native API exposes millisecond time and embeds its own renderer in
// our window. No VLC HTTP password, open remote control port, or polling HTTP.
internal sealed class Vlc : IDisposable
{
    const string Lib = "libvlc";
    const CallingConvention Cdecl = CallingConvention.Cdecl;
    [DllImport("kernel32", CharSet = CharSet.Unicode, SetLastError = true)]
    static extern nint LoadLibraryEx(string path, nint file, uint flags);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern nint libvlc_new(int count, [In, MarshalAs(UnmanagedType.LPArray, ArraySubType=UnmanagedType.LPStr)] string[] args);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_release(nint instance);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern nint libvlc_media_new_path(nint instance, [MarshalAs(UnmanagedType.LPUTF8Str)] string path);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_media_add_option(nint media, [MarshalAs(UnmanagedType.LPUTF8Str)] string option);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_media_release(nint media);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern nint libvlc_media_player_new(nint instance);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_media_player_set_media(nint player, nint media);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_media_player_release(nint player);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_media_player_set_hwnd(nint player, nint handle);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_video_set_mouse_input(nint player, uint on);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_video_set_key_input(nint player, uint on);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern int libvlc_media_player_play(nint player);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_media_player_stop(nint player);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_media_player_set_pause(nint player, int pause);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern int libvlc_media_player_get_state(nint player);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern long libvlc_media_player_get_length(nint player);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern long libvlc_media_player_get_time(nint player);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_media_player_set_time(nint player, long ms);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern int libvlc_media_player_set_rate(nint player, float rate);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern int libvlc_audio_set_volume(nint player, int volume);
    [DllImport(Lib, CallingConvention = Cdecl)] static extern void libvlc_audio_set_mute(nint player, int muted);

    static bool resolved;
    static void Resolve()
    {
        if (resolved) return;
        var installed = Registry.GetValue(@"HKEY_LOCAL_MACHINE\SOFTWARE\VideoLAN\VLC", "InstallDir", null) as string;
        var dir = installed ?? Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "VideoLAN", "VLC");
        if (!Path.IsPathFullyQualified(dir)) throw new InvalidOperationException("مسیر نصب VLC معتبر نیست.");
        var path = Path.Combine(dir, "libvlc.dll");
        if (!File.Exists(path) || System.Diagnostics.FileVersionInfo.GetVersionInfo(path).FileMajorPart != 3)
            throw new InvalidOperationException("برای اجرای برنامه VLC 3 نسخهٔ ۶۴ بیتی را نصب کنید.");
        var handle = LoadLibraryEx(path, 0, 8);
        if (handle == 0) throw new InvalidOperationException("بارگذاری VLC ممکن نشد. نسخهٔ ۶۴ بیتی VLC 3 را بررسی کنید.");
        NativeLibrary.SetDllImportResolver(typeof(Vlc).Assembly, (name, _, _) => name == Lib ? handle : 0);
        resolved = true;
    }

    readonly bool softwareDecode = Environment.GetEnvironmentVariable("SYNCPLAY_HW_DECODE") != "1";
    readonly nint instance;
    nint player;
    int volume = 75;
    public long Length { get; private set; }
    public long Time => libvlc_media_player_get_time(player);
    public int State => libvlc_media_player_get_state(player);

    public Vlc(nint hwnd)
    {
        Resolve();
        // VLC 3.0.23's D3D11VA decoder can crash the process on replay or teardown.
        // Keep rendering enabled. Hardware decoding is opt-in on compatible drivers.
        string[] options = ["--intf=dummy", "--no-video-title-show", "--no-sub-autodetect-file", "--file-caching=150"];
        if (softwareDecode)
            options = [.. options, "--avcodec-hw=none"];
        if (hwnd == 0) options = [.. options, "--vout=dummy", "--aout=dummy"];
        instance = libvlc_new(options.Length, options);
        if (instance == 0) throw new InvalidOperationException("راه‌اندازی موتور VLC ممکن نشد.");
        player = libvlc_media_player_new(instance);
        if (player == 0) { libvlc_release(instance); throw new InvalidOperationException("VLC player creation failed."); }
        if (hwnd != 0)
        {
            libvlc_media_player_set_hwnd(player, hwnd);
            libvlc_video_set_mouse_input(player, 0);
            libvlc_video_set_key_input(player, 0);
        }
    }

    public void Open(string path)
    {
        var media = libvlc_media_new_path(instance, path);
        if (media == 0) throw new IOException("VLC نتوانست فایل را باز کند.");
        // The player can override instance defaults. Apply the option to every new media item too.
        if (softwareDecode) libvlc_media_add_option(media, ":avcodec-hw=none");
        libvlc_media_player_set_media(player, media);
        libvlc_media_release(media);
        libvlc_audio_set_mute(player, 1);
        if (libvlc_media_player_play(player) < 0) throw new IOException("پخش فایل ممکن نشد.");
        double timeout = Clock.Now + 12000;
        while (Clock.Now < timeout && State is not (6 or 7))
        {
            if (State == 3 && (Length = libvlc_media_player_get_length(player)) > 0 && (Time > 0 || Length < 800))
            {
                libvlc_media_player_set_pause(player, 1);
                while (State != 4 && Clock.Now < timeout) Thread.Sleep(10);
                if (State != 4) break;
                libvlc_media_player_set_time(player, 0);
                while (Time > 50 && Clock.Now < timeout) Thread.Sleep(10);
                return;
            }
            Thread.Sleep(10);
        }
        throw new IOException("VLC نتوانست زمان فیلم را بخواند. فایل دیگری را امتحان کنید.");
    }

    public void Volume(int value)
    {
        volume = Math.Clamp(value, 0, 100);
        libvlc_audio_set_volume(player, volume);
    }

    public void Apply(Anchor old, Anchor a, double now)
    {
        long target = (long)Math.Min(a.Position(now, Length), Math.Max(0, Length - 1));
        bool restart = State is 5 or 6 or 7;
        if (restart && !a.Playing && a.Pos >= Length) return;
        if (restart)
        {
            libvlc_media_player_stop(player);
            libvlc_media_player_play(player);
        }
        if (!a.Playing) libvlc_media_player_set_pause(player, 1);
        if (restart || old.Seek != a.Seek || (old.Playing && !a.Playing) || (!old.Playing && Math.Abs(target - Time) > 65))
            libvlc_media_player_set_time(player, target);
        if (restart || old.Rate != a.Rate)
            libvlc_media_player_set_rate(player, (float)a.Rate);
        if (a.Playing)
        {
            libvlc_media_player_set_pause(player, 0);
            libvlc_audio_set_volume(player, volume);
            libvlc_audio_set_mute(player, 0);
        }
    }

    public void Dispose()
    {
        if (player == 0) return;
        libvlc_media_player_stop(player);
        libvlc_media_player_release(player);
        libvlc_release(instance);
        player = 0;
    }
}
