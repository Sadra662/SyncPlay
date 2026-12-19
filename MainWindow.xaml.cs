using System.ComponentModel;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using Microsoft.Win32;

namespace SyncPlay;

public partial class MainWindow : Window
{
    readonly Room room = new();
    readonly DispatcherTimer timer = new() { Interval = TimeSpan.FromMilliseconds(100) };
    Vlc? vlc;
    LanServer? server;
    bool seeking, fullscreen, busy, closing, cleaned;
    WindowState previous;
    double volume = 75;
    int refresh;
    public MainWindow()
    {
        InitializeComponent();
        VideoHost.Child = new System.Windows.Forms.Panel { BackColor = System.Drawing.Color.Black };
        timer.Tick += (_, _) => Update();
        timer.Start();
        Shared.Click += (_, _) => room.AllowControls(Shared.IsChecked == true);
        Volume.ValueChanged += (_, _) =>
        {
            vlc?.Volume((int)Volume.Value);
            Speaker.Content = Volume.Value > 0 ? "\uE767" : "\uE74F";
        };
        Progress.PreviewMouseLeftButtonDown += (_, _) => seeking = true;
        PreviewMouseLeftButtonUp += (_, _) => CommitSeek();
        Progress.LostMouseCapture += (_, _) => CommitSeek();
        Progress.ValueChanged += (_, _) => { if (seeking) Elapsed.Text = Format(Progress.Value); };
        PreviewKeyDown += OnKey;
        Networks.SelectionChanged += async (_, _) =>
        {
            if (vlc != null && !busy && Networks.SelectedItem is Adapter) await Connect();
        };
        Refresh(this, new RoutedEventArgs());
        Drop += async (_, e) =>
        {
            if (!busy && e.Data.GetData(DataFormats.FileDrop) is string[] { Length: > 0 } paths)
                await Open(paths[0]);
        };
    }

    void CommitSeek()
    {
        if (!seeking) return;
        seeking = false;
        room.Command("seek", Progress.Value);
    }

    async void Refresh(object sender, RoutedEventArgs e)
    {
        if (busy) return;
        var available = Adapter.List();
        var last = Networks.SelectedItem as Adapter;
        Networks.ItemsSource = available;
        Networks.SelectedItem = available.FirstOrDefault(x => x == last) ?? available.FirstOrDefault();
        if (available.Length == 0)
        {
            if (server != null) await Connect();
            JoinHint.Text = "شبکه‌ای پیدا نشد. وای‌فای را وصل کنید و فهرست را تازه کنید.";
        }
    }

    void Busy(bool value)
    {
        busy = value;
        Choose.IsEnabled = Networks.IsEnabled = !value;
    }

    async Task Connect()
    {
        Busy(true);
        CopyLink.IsEnabled = false;
        Qr.Visibility = Visibility.Collapsed;
        try
        {
            if (server != null) await server.DisposeAsync();
            server = null;
            if (Networks.SelectedItem is not Adapter adapter) return;
            server = new LanServer(room);
            await server.Start(adapter.Address);
            using var stream = new MemoryStream(server.InvitationQr);
            var image = new BitmapImage();
            image.BeginInit();
            image.CacheOption = BitmapCacheOption.OnLoad;
            image.StreamSource = stream;
            image.EndInit();
            Qr.Source = image;
            Qr.Visibility = Visibility.Visible;
            CopyLink.IsEnabled = true;
            JoinHint.Text = "در همان شبکه، کد را با دوربین گوشی اسکن کنید.";
            CopyLink.ToolTip = server.Url;
            room.Write("LAN ready");
        }
        catch (Exception ex) { JoinHint.Text = "اتصال برقرار نشد. شبکه را تازه کنید."; room.Write(ex.Message); }
        finally { Busy(false); }
    }

    void Copy(object sender, RoutedEventArgs e)
    {
        if (server == null) return;
        try { Clipboard.SetText(server.Url); JoinHint.Text = "لینک جلسه کپی شد."; }
        catch { MessageBox.Show(this, server.Url, "SyncPlay"); }
    }

    async void SelectFile(object sender, RoutedEventArgs e)
    {
        var dialog = new OpenFileDialog { Filter = "Video (*.mp4;*.mkv;*.mov)|*.mp4;*.mkv;*.mov", CheckFileExists = true };
        if (dialog.ShowDialog(this) == true) await Open(dialog.FileName);
    }

    internal async Task Open(string path)
    {
        if (busy || closing) return;
        if (Media.ContentTypeFor(path) == null)
        {
            MessageBox.Show(this, "فایل MP4، MKV یا MOV انتخاب کنید.");
            return;
        }
        Busy(true);
        Transport.IsEnabled = false;
        Welcome.Visibility = Visibility.Collapsed;
        VideoHost.Visibility = Visibility.Visible;
        Filename.Text = "…";
        FileStream? file = null;
        try
        {
            room.Unload();
            var old = vlc;
            vlc = null;
            if (old != null) await Task.Run(old.Dispose);
            file = File.Open(path, FileMode.Open, FileAccess.Read, FileShare.Read);
            var hwnd = VideoHost.Child!.Handle;
            vlc = new Vlc(hwnd);
            var info = await Task.Run(() =>
            {
                vlc.Open(file.Name);
                return Media.Read(file, vlc.Length);
            });
            vlc.Volume((int)Volume.Value);
            room.Load(file, info, vlc);
            file = null;
            Filename.Text = info.Name;
            Transport.IsEnabled = true;
            if (server == null || !CopyLink.IsEnabled) await Connect();
        }
        catch (Exception ex)
        {
            file?.Dispose();
            vlc?.Dispose();
            vlc = null;
            VideoHost.Visibility = Visibility.Hidden;
            Welcome.Visibility = Visibility.Visible;
            Filename.Text = "";
#if DEBUG
            if (verifyMode) throw;
#endif
            MessageBox.Show(this, ex.Message, "SyncPlay", MessageBoxButton.OK, MessageBoxImage.Warning);
        }
        finally { Busy(false); }
    }

    static string Format(double value) => TimeSpan.FromMilliseconds(value).ToString(value >= 3600000 ? @"h\:mm\:ss" : @"mm\:ss");
    void Update()
    {
        var (s, events, devices, _) = room.Inspect();
        if (s.Media != null)
        {
            if (!seeking)
            {
                Progress.Maximum = s.Media.Duration;
                Progress.Value = s.Current.Position(s.Now, s.Media.Duration);
                Elapsed.Text = Format(Progress.Value);
            }
            Duration.Text = Format(s.Media.Duration);
            var desired = s.Next ?? s.Current;
            Play.Content = desired.Playing ? "\uE769" : "\uE768";
            Speed.Content = $"{desired.Rate}×";
        }
        if (++refresh % 5 != 0) return;
        Count.Text = $"دستگاه‌ها  ·  {s.Devices}";
        Devices.Text = string.Join("\n", devices);
        var lines = string.Join("\n", events);
        if (Logs.Text != lines) Logs.Text = lines;
    }

    void Back(object sender, RoutedEventArgs e) => room.Command("skip", -10000);
    void Forward(object sender, RoutedEventArgs e) => room.Command("skip", 10000);
    void Toggle(object sender, RoutedEventArgs e)
    {
        var s = room.Inspect().state;
        room.Command((s.Next ?? s.Current).Playing ? "pause" : "play");
    }
    void Mute(object sender, RoutedEventArgs e)
    {
        if (Volume.Value > 0) { volume = Volume.Value; Volume.Value = 0; }
        else Volume.Value = volume;
    }
    void Rates(object sender, RoutedEventArgs e)
    {
        var menu = new ContextMenu { PlacementTarget = Speed };
        foreach (var rate in Timeline.Rates)
        {
            var item = new MenuItem { Header = $"{rate}×" };
            item.Click += (_, _) => room.Command("rate", rate);
            menu.Items.Add(item);
        }
        menu.IsOpen = true;
    }
    void Full(object sender, RoutedEventArgs e)
    {
        fullscreen = !fullscreen;
        if (fullscreen) previous = WindowState;
        Sidebar.Visibility = Header.Visibility = fullscreen ? Visibility.Collapsed : Visibility.Visible;
        WindowState = WindowState.Normal;
        WindowStyle = fullscreen ? WindowStyle.None : WindowStyle.SingleBorderWindow;
        WindowState = fullscreen ? WindowState.Maximized : previous;
    }
    void OnKey(object sender, KeyEventArgs e)
    {
        if (!Transport.IsEnabled || Networks.IsDropDownOpen || Keyboard.Modifiers != ModifierKeys.None) return;
        if (e.Key == Key.Space) Toggle(sender, e);
        else if (e.Key == Key.Left) Back(sender, e);
        else if (e.Key == Key.Right) Forward(sender, e);
        else if (e.Key == Key.F || (e.Key == Key.Escape && fullscreen)) Full(sender, e);
        else if (e.Key == Key.M) Mute(sender, e);
        else return;
        e.Handled = true;
    }
    void SaveLog(object sender, RoutedEventArgs e)
    {
        var dlg = new SaveFileDialog { Filter = "Log (*.txt)|*.txt", FileName = "SyncPlay-" + DateTime.Now.ToString("yyyyMMdd-HHmmss") };
        if (dlg.ShowDialog(this) != true) return;
        try { File.WriteAllLines(dlg.FileName, room.Inspect().events.Reverse()); }
        catch (Exception ex) { MessageBox.Show(this, ex.Message); }
    }
    protected override async void OnClosing(CancelEventArgs e)
    {
        base.OnClosing(e);
        if (cleaned) return;
        e.Cancel = true;
        if (closing) return;
        closing = true;
        IsEnabled = false;
        await Task.Yield();
        while (busy) await Task.Delay(50);
        timer.Stop();
        if (server != null) await server.DisposeAsync();
        room.Dispose();
        if (vlc != null) await Task.Run(vlc.Dispose);
        cleaned = true;
        Close();
    }
}
