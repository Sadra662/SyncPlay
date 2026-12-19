using System.Windows;

namespace SyncPlay;

internal static class Program
{
    [STAThread]
    public static int Main(string[] args)
    {
#if DEBUG
        if (args is ["--verify", var mp4, var report])
            return Verification.Host(mp4, report).GetAwaiter().GetResult();
#endif
        var app = new Application();
        var window = new MainWindow();
#if DEBUG
        if (args is ["--verify-ui", var video, var prefix])
        {
            window.ShowActivated = false;
            window.ShowInTaskbar = false;
            window.WindowStartupLocation = WindowStartupLocation.Manual;
            window.Left = -6000;
            window.Loaded += async (_, _) => await window.VerifyUi(video, prefix);
        }
#endif
        if (args is [var path] && File.Exists(path))
            window.Loaded += async (_, _) => await window.Open(path);
        return app.Run(window);
    }
}
