using static SyncPlay.LanguageChoice;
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
    Nearby? nearby;
    readonly Dictionary<string, Nearby.Device> discovered = new();
    bool prompting;
    string inviteAfterOpen = "";
    double nextHello;
    Room? onlineRoom;
    LanServer? onlineServer;
    Func<string>? currentHint, localLabel;
    void ShowHint(Func<string> message)
    {
        currentHint = message;
        JoinHint.Text = message();
    }
    void SwitchLanguage(object sender, RoutedEventArgs e)
    {
        LanguageChoice.Toggle();
        ApplyLanguage();
    }
    void ApplyLanguage()
    {
        bool english = LanguageChoice.English;
        LanguageSwitch.Content = english ? "فارسی" : "English";
        Resources["ReadingOrder"] = english ? FlowDirection.LeftToRight : FlowDirection.RightToLeft;
        Resources["LabelAlignment"] = english ? TextAlignment.Left : TextAlignment.Right;
        Resources["ChooseMedia"] = L("انتخاب فیلم یا آهنگ");
        Resources["DropMedia"] = L("فیلم یا آهنگ را اینجا رها کنید");
        Resources["SoundHint"] = L("صدای همین کامپیوتر");
        Resources["FullHint"] = L("تمام‌صفحه (F)");
        Resources["OnlineCode"] = L("کد ۶ رقمی");
        Resources["OnlineHint"] = L("ساخت یا ورود به اتاق اینترنتی در مرورگر");
        Resources["NearbyEmpty"] = L("جست‌وجو در شبکه… برنامه را روی دستگاه دیگر هم باز کنید.");
        Resources["DeviceActionText"] = L("دعوت یا پیوستن به دستگاه انتخابی");
        Resources["NetworkSettings"] = L("تنظیمات شبکه");
        Resources["RefreshHint"] = L("به‌روزرسانی فهرست شبکه‌ها");
        Resources["NetworkHint"] = L("نشانی وای‌فای یا هات‌اسپات");
        Resources["JoinInstructions"] = L("روی هر دو دستگاه SyncPlay را باز کنید. برای ساخت اتاق یک فایل انتخاب کنید.");
        Resources["CopyText"] = L("کپی لینک جلسه");
        Resources["SharedControl"] = L("اجازهٔ کنترل پخش از گوشی‌ها");
        Resources["SaveReport"] = L("ذخیرهٔ گزارش همگام‌سازی");
        Resources["Events"] = L("رویدادها");
        Resources["SpeedHint"] = L("سرعت پخش");
        Resources["NearbyTitle"] = L("دستگاه‌های نزدیک");
        Resources["DevicesTitle"] = L("دستگاه‌ها");
        if (currentHint != null) JoinHint.Text = currentHint();
        if (localLabel != null) LocalName.Text = localLabel();
        NearbyList.Items.Refresh();
    }

    void EnableDiscovery()
    {
#if DEBUG
        if (Environment.GetCommandLineArgs().Contains("--verify-ui")) return;
#endif
        localLabel = () => L("این دستگاه · ") + Environment.MachineName;
        try { nearby = new Nearby((id,name,roomId,kind,ip,link)=>Dispatcher.InvokeAsync(()=>Receive(id,name,roomId,kind,ip,link))); }
        catch (System.Net.Sockets.SocketException) { localLabel = () => L("جست‌وجو در دسترس نیست. از QR استفاده کنید."); }
    }
    void RefreshNearby()
    {
        if(nearby==null || Clock.Now<nextHello || closing) return;
        nextHello=Clock.Now+2100;
        foreach(var d in discovered.Values.Where(d=>Clock.Now-d.Last>9500).ToArray()){
            discovered.Remove(d.Id); NearbyList.Items.Remove(d);
        }
        EmptyList.Visibility=discovered.Count==0?Visibility.Visible:Visibility.Collapsed;
        foreach(var d in discovered.Values.Where(d=>d.Waiting!="" && Clock.Now-d.Asked>=20000)){
            d.Waiting="";ShowHint(() => L("پاسخی نیامد. دوباره درخواست دهید یا از QR استفاده کنید."));
        }
        nearby.Announce();
    }
    void Receive(string id,string name,string roomId,string kind,System.Net.IPAddress ip,string link)
    {
        if(closing || nearby==null) return;
        if(!discovered.TryGetValue(id,out var d)){
            if(discovered.Count>=40) return;
            discovered[id]=d=new Nearby.Device(id);
            NearbyList.Items.Add(d);
            EmptyList.Visibility=Visibility.Collapsed;
        }
        bool update=d.Name!=name||d.Room!=roomId;
        d.Name=name;d.Room=roomId;d.Address=ip;d.Last=Clock.Now;
        if(update) NearbyList.Items.Refresh();
        if(kind=="deny"){d.Waiting="";ShowHint(() => name+L(" درخواست را نپذیرفت. می‌توانید دوباره تلاش کنید."));return;}
        if(kind=="invite" && link!="" && d.Waiting!="" && d.Waiting==roomId && Clock.Now-d.Asked<20000){
            d.Waiting=""; OpenBrowser(link);return;
        }
        if(busy || prompting) return;
        bool ask=kind=="ask" && server!=null && nearby.RoomId!="";
        bool invite=kind=="invite" && link!="";
        bool found=server==null && roomId!="" && d.Seen!=roomId && kind is "hi" or "here";
        if(!ask&&!invite&&!found || !found && Clock.Now-d.Prompted<2500)return;
        d.Seen=roomId; d.Prompted=Clock.Now;
        prompting=true;
        var answer=MessageBox.Show(this,ask?name+L(" می‌خواهد وارد اتاق شما شود. اجازه می‌دهید؟"):(LanguageChoice.English ? "Join the room hosted by "+name+" in your browser?" : L("در مرورگر وارد اتاق ")+name+L(" می‌شوید؟")),"SyncPlay",MessageBoxButton.YesNo,MessageBoxImage.Question);
        prompting=false;
        if(answer!=MessageBoxResult.Yes) nearby.Send(ip,id,"deny");
        else if(ask) Invite(d);
        else if(invite) OpenBrowser(link);
        else Ask(d);
    }
    void Invite(Nearby.Device d){
        if(server==null || nearby==null || nearby.RoomId=="")return;
        nearby.Send(d.Address,d.Id,"invite",server.Url);
        ShowHint(() => L("دعوت برای ")+d.Name+L(" فرستاده شد."));
    }
    void Ask(Nearby.Device d){
        d.Waiting=d.Seen=d.Room;d.Asked=Clock.Now;
        nearby?.Send(d.Address,d.Id,"ask");
        ShowHint(() => L("منتظر تأیید ")+d.Name+"…");
    }
    void DeviceAction(object sender,RoutedEventArgs e)
    {
        if(busy)return;
        if(NearbyList.SelectedItem is not Nearby.Device d){
            ShowHint(() => L("ابتدا یک دستگاه را از فهرست انتخاب کنید.")); return;
        }
        if(d.Room!=""){Ask(d);return;}
        if(server!=null && nearby?.RoomId!=""){Invite(d);return;}
        try {
            using var route=new System.Net.Sockets.UdpClient(System.Net.Sockets.AddressFamily.InterNetwork);
            route.Connect(d.Address,43821);
            if(route.Client.LocalEndPoint is System.Net.IPEndPoint ep &&
                Networks.Items.OfType<Adapter>().FirstOrDefault(n=>n.Address.Equals(ep.Address)) is Adapter match)
                Networks.SelectedItem=match;
        }catch(System.Net.Sockets.SocketException) { }
        inviteAfterOpen=d.Id;
        SelectFile(sender,e);
    }
    void OpenBrowser(string url){
        try {System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(url + (LanguageChoice.English ? "?lang=en" : "?lang=fa")){UseShellExecute=true});}
        catch(Exception){ ShowHint(() => L("مرورگر باز نشد. مرورگر پیش‌فرض را بررسی کنید.")); }
    }
    async void Online(object sender,RoutedEventArgs e)
    {
        if (closing || busy) return;
        Busy(true);
        try {
            if(onlineServer==null){
                onlineRoom=new Room();
                onlineServer=new LanServer(onlineRoom);
                await onlineServer.Start(System.Net.IPAddress.Loopback);
            }
            OpenBrowser(onlineServer.Url+"online.html");
        } catch(Exception ex) {
            ShowHint(() => L("ساخت صفحهٔ اینترنتی ممکن نشد."));room.Write(ex.Message);
            if(onlineServer!=null)await onlineServer.DisposeAsync();
            onlineServer=null;onlineRoom?.Dispose();onlineRoom=null;
        } finally { Busy(false); }
    }

    public MainWindow()
    {
        InitializeComponent();
        EnableDiscovery();
        ApplyLanguage();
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
            ShowHint(() => L("شبکه‌ای پیدا نشد. وای‌فای را وصل کنید و فهرست را تازه کنید."));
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
        if(nearby!=null) nearby.RoomId="";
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
            if(nearby!=null) nearby.RoomId=room.Inspect().state.Id;
            ShowHint(() => L("در همان شبکه، کد را با دوربین گوشی اسکن کنید."));
            CopyLink.ToolTip = server.Url;
            room.Write("LAN ready");
        }
        catch (Exception ex) { ShowHint(() => L("اتصال برقرار نشد. شبکه را تازه کنید.")); room.Write(ex.Message); }
        finally { Busy(false); }
    }

    void Copy(object sender, RoutedEventArgs e)
    {
        if (server == null) return;
        try { Clipboard.SetText(server.Url); ShowHint(() => L("لینک جلسه کپی شد.")); }
        catch { MessageBox.Show(this, server.Url, "SyncPlay"); }
    }

    async void SelectFile(object sender, RoutedEventArgs e)
    {
        var dialog = new OpenFileDialog { Filter = "Media (*.mp3;*.mp4;*.mkv;*.mov)|*.mp3;*.mp4;*.mkv;*.mov", CheckFileExists = true };
        if (dialog.ShowDialog(this) == true) await Open(dialog.FileName);
        inviteAfterOpen="";
    }

    internal async Task Open(string path)
    {
        if (busy || closing) return;
        if (Media.ContentTypeFor(path) == null)
        {
            MessageBox.Show(this, L("فایل MP3، MP4، MKV یا MOV انتخاب کنید."));
            return;
        }
        Busy(true);
        Transport.IsEnabled = false;
        MusicPanel.Visibility = Visibility.Collapsed;
        Welcome.Visibility = Visibility.Collapsed;
        VideoHost.Visibility = Visibility.Visible;
        Filename.Text = "…";
        FileStream? file = null;
        try
        {
            if(nearby!=null) nearby.RoomId="";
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
            bool music = info.ContentType == "audio/mpeg";
            VideoHost.Visibility = music ? Visibility.Hidden : Visibility.Visible;
            MusicName.Text = music ? Path.GetFileNameWithoutExtension(info.Name) : "";
            MusicPanel.Visibility = music ? Visibility.Visible : Visibility.Collapsed;
            Transport.IsEnabled = true;
            if (server == null || !CopyLink.IsEnabled) await Connect();
            if (nearby!=null && server!=null && CopyLink.IsEnabled) {
                nearby.RoomId=info.Id;
                if (discovered.TryGetValue(inviteAfterOpen,out var selected)) Invite(selected);
            }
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
            MessageBox.Show(this, L(ex.Message), "SyncPlay", MessageBoxButton.OK, MessageBoxImage.Warning);
        }
        finally { Busy(false); }
    }

    static string Format(double value) => TimeSpan.FromMilliseconds(value).ToString(value >= 3600000 ? @"h\:mm\:ss" : @"mm\:ss");
    void Update()
    {
        RefreshNearby();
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
        Count.Text = L("دستگاه‌ها") + "  ·  " + s.Devices;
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
        catch (Exception ex) { MessageBox.Show(this, L(ex.Message)); }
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
        nearby?.Dispose();
        if(onlineServer!=null) await onlineServer.DisposeAsync();
        onlineRoom?.Dispose();
        if (server != null) await server.DisposeAsync();
        room.Dispose();
        if (vlc != null) await Task.Run(vlc.Dispose);
        cleaned = true;
        Close();
    }
}
