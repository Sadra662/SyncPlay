package app.syncplay.lan;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private boolean english;
    private String tr(String message) {
        if (!english || message == null) return message;
        switch (message) {
            case "پیوستن": return "Join";
            case "برای میزبانی از گوشی، فایل MP3 یا MP4 انتخاب کنید.": return "Choose an MP3 or MP4 to host from your phone.";
            case "محتوای فایل با پسوند آن سازگار نیست.": return "The file contents don’t match the extension.";
            case "این فایل MP3 یا MP4 روی اندروید باز نشد.": return "Android couldn’t open this MP3 or MP4.";
            case "ابتدا فایل را روی حافظهٔ گوشی دانلود کنید.": return "Download the file to your phone first.";
            case "فایل رسانه کامل خوانده نشد.": return "Couldn’t read the entire media file.";
            case "نام فایل قابل خواندن نیست.": return "Couldn’t read the file name.";
            case "فایل در دسترس نیست.": return "File unavailable.";
            case "جست‌وجوی شبکه در دسترس نیست. از QR یا کد اینترنتی استفاده کنید.": return "Device discovery unavailable. Use a QR code or an online room.";
            case " درخواست را نپذیرفت. می‌توانید دوباره درخواست بدهید.": return " declined the request. You can try again.";
            case "درخواست ورود": return "Join request";
            case "دعوت به اتاق": return "Room invitation";
            case " می‌خواهد وارد اتاق شما شود. اجازه می‌دهید؟": return " wants to join your room. Allow access?";
            case "وارد اتاق ": return "Join the room hosted by ";
            case " می‌شوید؟": return "?";
            case "اجازه ورود": return "Allow";
            case "فعلاً نه": return "Not now";
            case "منتظر تأیید ": return "Waiting for approval from ";
            case "پاسخی نیامد. دوباره روی نام دستگاه بزنید یا QR را اسکن کنید.": return "No response. Tap the device again or scan the QR code.";
            case "دعوت فرستاده شد": return "Invitation sent";
            case "لینک مستقیم جلسهٔ SyncPlay را وارد کنید.": return "Enter the direct SyncPlay room link.";
            case "پلیر بسته شد. دوباره به جلسه وصل شوید.": return "Player closed. Rejoin the room.";
            case "لینک جلسهٔ SyncPlay": return "SyncPlay room link";
            case "لغو": return "Cancel";
            case "چسباندن": return "Paste";
            case "ورود": return "Join";
            case "لینک کامل جلسه را وارد کنید.": return "Enter the full room link.";
            case "دوربین در دسترس نیست. از «وارد کردن لینک» استفاده کنید.": return "Camera unavailable. Use Enter link.";
            case "اسکن QR جلسه": return "Scan room QR code";
            case "وارد کردن لینک": return "Enter link";
            case "برای اسکن به دوربین اجازه دهید، یا لینک جلسه را وارد کنید.": return "Allow camera access to scan or enter the room link.";
            case "لینک کامل جلسه را از گوشی میزبان یا برنامهٔ ویندوز بگیرید.": return "Get the full room link from the host phone or Windows app.";
            case "جلسه باز نشد. وای‌فای و لینک تازهٔ میزبان را بررسی کنید.": return "Couldn’t open the room. Check Wi-Fi and get a fresh link from the host.";
            case "وای‌فای یا هات‌اسپات را روشن کنید و روی هر دو گوشی SyncPlay را باز کنید. اگر شبکه دیده نشد از تنظیم دستی یا اتاق اینترنتی استفاده کنید.": return "Turn on Wi-Fi or a hotspot and open SyncPlay on both phones. If the network doesn’t appear, try manual setup or an online room.";
            case "نشانی گوشی در شبکهٔ محلی": return "Phone’s local IP address";
            case "اگر این گوشی هات‌اسپات ساخته، نشانی Gateway را در تنظیمات وای‌فای یکی از گوشی‌های متصل ببینید.": return "If this phone is the hotspot, check the gateway address in Wi-Fi settings on a connected phone.";
            case "ادامه": return "Continue";
            case "نشانی IPv4 خصوصی هات‌اسپات یا وای‌فای را وارد کنید.": return "Enter the private IPv4 address for your hotspot or Wi-Fi.";
            case "فایل‌خوان اندروید در دسترس نیست.": return "Android file picker unavailable.";
            case "در حال آماده‌سازی جلسه…": return "Preparing room…";
            case "ساخت جلسه ممکن نشد. فایل را روی گوشی ذخیره و دوباره انتخاب کنید.": return "Couldn’t create the room. Save the file to your phone and select it again.";
            default: return message;
        }
    }

    private boolean languageAction(WebView view, WebResourceRequest request, String base) {
        if (view != web || !request.isForMainFrame() || !request.hasGesture()) return false;
        String link = request.getUrl().toString();
        if (!link.equals(base+"language/en") && !link.equals(base+"language/fa")) return false;
        english = link.endsWith("/en");
        getPreferences(MODE_PRIVATE).edit().putBoolean("english", english).apply();
        return true;
    }

    private static final int PICK_FILE = 20;
    private static final int PICK_HOST_VIDEO = 21;
    private static final int SCAN_PERMISSION = 22;
    private static final int AUDIO_PERMISSION = 24;
    private static final int CAPTURE_CONSENT = 25;
    private static final int BACKGROUND = Color.rgb(14, 15, 19);
    private static final String APP_ORIGIN = "https://appassets.androidplatform.net";
    private static final String HOME = APP_ORIGIN + "/mobile/index.html";
    private FrameLayout root;
    private WebView web;
    private URI session;
    private View fullscreen;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private ValueCallback<Uri[]> pendingFile;
    private String previousLink = "";
    private String hostAddress;
    private LanHost hosting;
    private boolean captureOnline, capturePending, liveCapture;
    private PhoneAudioService.Listener captureOwner;
    private AlertDialog scanner;
    private boolean startingHost;
    private int hostAttempt;

    private Nearby nearby;
    private android.net.wifi.WifiManager.MulticastLock multicast;
    private final java.util.Map<String,Device> devices = new java.util.LinkedHashMap<>();
    private boolean prompting, onlinePage;
    private String selectedFriend = "";
    private static final class Device {
        String name, ip, room="", seen="", waiting="";
        long last, asked, prompted;
    }
    private void startNearby() {
        String label = null;
        try { label=android.provider.Settings.Global.getString(getContentResolver(),"device_name"); }
        catch (Exception ignored) { }
        if (label==null || label.trim().isEmpty()) label=android.os.Build.MODEL;
        nearby=new Nearby(label.substring(0,Math.min(label.length(),48)),this::destinations,
            (id,name,ip,room,kind,link)->runOnUiThread(()->receive(id,name,ip,room,kind,link)));
        try {
            android.net.wifi.WifiManager wifi=getSystemService(android.net.wifi.WifiManager.class);
            multicast=wifi.createMulticastLock("SyncPlay");
            multicast.setReferenceCounted(false);
            multicast.acquire();
        } catch(Exception ignored) { }
        nearby.start();
        root.post(tick);
    }
    private final Runnable tick=new Runnable() {
        public void run() {
            if(isDestroyed()) return;
            long now=android.os.SystemClock.elapsedRealtime();
            devices.values().removeIf(d->now-d.last>9500);
            showDevices();
            root.postDelayed(this,2200);
        }
    };
    private List<String> destinations() {
        java.util.Set<String> result=new java.util.LinkedHashSet<>();
        try {
            for(NetworkInterface nic:Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if(!nic.isUp() || nic.isLoopback() || nic.getName().matches("^(rmnet|pdp|ccmni|wwan|tun|tap|ipsec|clat).*")) continue;
                for(java.net.InterfaceAddress a:nic.getInterfaceAddresses())
                    if(a.getBroadcast()!=null && Nearby.local(a.getAddress().getHostAddress())) result.add(a.getBroadcast().getHostAddress());
            }
        } catch(Exception ignored) { }
        try {
            android.net.DhcpInfo info=getSystemService(android.net.wifi.WifiManager.class).getDhcpInfo();
            if(info!=null && info.gateway!=0) {
                int g=info.gateway;
                String ip=(g&255)+"."+((g>>>8)&255)+"."+((g>>>16)&255)+"."+(g>>>24);
                if(Nearby.local(ip)) result.add(ip);
            }
        } catch(Exception ignored) { }
        if(result.isEmpty()) result.add("255.255.255.255");
        return new ArrayList<>(result);
    }
    private void showDevices() {
        if(web==null || onlinePage || (session!=null && hosting==null)) return;
        org.json.JSONArray list=new org.json.JSONArray();
        for(java.util.Map.Entry<String,Device> item:devices.entrySet()){
            Device d=item.getValue();
            list.put(LanRoom.object("id",item.getKey(),"name",d.name,"host",!d.room.isEmpty()));
        }
        web.evaluateJavascript("window.nearbyDevices && window.nearbyDevices("+list+","+JSONObject.quote(nearby.name)+","+(hosting!=null)+")",null);
    }
    private void receive(String id,String name,String ip,String room,String kind,String link) {
        if(isDestroyed() || isFinishing() || nearby==null) return;
        if(kind.equals("failed")) {showHomeMessage(tr("جست‌وجوی شبکه در دسترس نیست. از QR یا کد اینترنتی استفاده کنید."));return;}
        if(!room.matches("([0-9a-f]{32})?") || (devices.size()>=40&&!devices.containsKey(id))) return;
        Device d=devices.computeIfAbsent(id,k->new Device());
        d.name=name;d.ip=ip;d.room=room;d.last=android.os.SystemClock.elapsedRealtime();
        if(onlinePage || !hasWindowFocus() || prompting || startingHost || scanner!=null) return;
        if(kind.equals("deny")) { d.waiting="";showHomeMessage(name+tr(" درخواست را نپذیرفت. می‌توانید دوباره درخواست بدهید."));return; }
        boolean ask=kind.equals("ask") && hosting!=null;
        boolean offer=kind.equals("invite") && session==null && SessionLink.parse(link)!=null;
        if(offer && d.waiting.equals(room) && !room.isEmpty() && d.last-d.asked<20000) {
            d.waiting="";open(link);return;
        }
        boolean found=session==null && !room.isEmpty() && !room.equals(d.seen) && (kind.equals("hi")||kind.equals("here"));
        if(!ask&&!offer&&!found) return;
        if(!found && d.prompted!=0 && d.last-d.prompted<2500) return;
        d.seen=room; d.prompted=d.last;
        prompting=true;
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(ask?tr("درخواست ورود"): tr("دعوت به اتاق"))
            .setMessage(ask?name+tr(" می‌خواهد وارد اتاق شما شود. اجازه می‌دهید؟"):tr("وارد اتاق ")+name+tr(" می‌شوید؟"))
            .setPositiveButton(ask?tr("اجازه ورود"):tr("پیوستن"),(v,k)->{
                if(!room.equals(d.room)) return;
                if(ask) invite(id,d);
                else if(offer) open(link);
                else requestRoom(id,d);
            }).setNegativeButton(tr("فعلاً نه"),(v,k)->nearby.send(ip,id,"deny","")).create();
        dialog.setOnDismissListener(v->prompting=false);
        dialog.show();
    }
    private void invite(String id,Device d) {
        if(hosting!=null) nearby.send(d.ip,id,"invite",hosting.inviteUrl());
    }
    private void requestRoom(String id,Device d) {
        d.seen=d.waiting=d.room; d.asked=android.os.SystemClock.elapsedRealtime();
        nearby.send(d.ip,id,"ask","");
        showHomeMessage(tr("منتظر تأیید ")+d.name+"…");
        long sent=d.asked;
        root.postDelayed(()->{
            if(session==null && d.asked==sent && !d.waiting.isEmpty()){
                d.waiting="";
                showHomeMessage(tr("پاسخی نیامد. دوباره روی نام دستگاه بزنید یا QR را اسکن کنید."));
            }
        },20000);
    }
    private void selectDevice(String id) {
        Device d=devices.get(id);
        if(d==null) return;
        if(hosting!=null) {invite(id,d); android.widget.Toast.makeText(this,tr("دعوت فرستاده شد"),0).show();}
        else if(!d.room.isEmpty()) requestRoom(id,d);
        else {selectedFriend=id;chooseHostAddress();}
    }
    private String preferredAddress(List<String> peers) {
        List<String> ips=localAddresses();
        for(String ip:peers) {
            try(java.net.DatagramSocket probe=new java.net.DatagramSocket()){
                probe.connect(InetAddress.getByName(ip),Nearby.PORT);
                String local=probe.getLocalAddress().getHostAddress();
                if(Nearby.local(local)) return local;
            } catch(Exception ignored) { }
        }
        return ips.isEmpty()?null:ips.get(0);
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        english = getPreferences(MODE_PRIVATE).getBoolean("english", false);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        root = new FrameLayout(this);
        root.setBackgroundColor(BACKGROUND);
        root.setOnApplyWindowInsetsListener((view, inset) -> {
            view.setPadding(inset.getSystemWindowInsetLeft(), inset.getSystemWindowInsetTop(),
                    inset.getSystemWindowInsetRight(), inset.getSystemWindowInsetBottom());
            return inset.consumeSystemWindowInsets();
        });
        setContentView(root);
        if (saved != null) previousLink = saved.getString("link", "");
        startNearby();
        showJoin("");
        acceptShare(getIntent());
    }

    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        root.requestApplyInsets();
    }

    @Override public void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        acceptShare(intent);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("link", previousLink);
        super.onSaveInstanceState(state);
    }

    private void acceptShare(Intent intent) {
        if (!Intent.ACTION_SEND.equals(intent.getAction())) return;
        String shared = intent.getStringExtra(Intent.EXTRA_TEXT);
        intent.setAction(Intent.ACTION_MAIN);
        if (SessionLink.parse(shared) != null) open(shared);
        else if (session == null) showJoin(tr("لینک مستقیم جلسهٔ SyncPlay را وارد کنید."));
    }

    private void showJoin(String error) {
        onlinePage=false;
        if(nearby!=null) nearby.visible=true;
        selectedFriend="";
        hostAttempt++;
        startingHost = false;
        closePlayer();
        stopHost();
        WebView browser = createBrowser();
        browser.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame() || view != web) return true;
                String url = request.getUrl().toString();
                if (url.equals(APP_ORIGIN + "/mobile/stop-audio") && onlinePage &&
                        (APP_ORIGIN+"/mobile/online.html").equals(view.getUrl())) { showJoin(""); return true; }
                if (!request.hasGesture()) return true;
                if (languageAction(view, request, APP_ORIGIN+"/mobile/")) {showHomeMessage("");return true;}
                if (url.equals(APP_ORIGIN + "/action/audio")) { beginPhoneAudio(false); return true; }
                if (url.equals(APP_ORIGIN + "/action/audio-online") && onlinePage) { beginPhoneAudio(true); return true; }
                if (url.equals(APP_ORIGIN + "/action/scan")) scanInvitation();
                else if (url.equals(APP_ORIGIN + "/action/join")) showLinkDialog();
                else if (url.equals(APP_ORIGIN + "/action/host") && !startingHost) {selectedFriend=""; chooseHostAddress();}
                else if (url.equals(APP_ORIGIN + "/action/manual") && !startingHost) {selectedFriend="";enterHostAddress();}
                else if (url.startsWith(APP_ORIGIN+"/action/device/") && !startingHost) selectDevice(request.getUrl().getLastPathSegment());
                else if (url.equals(APP_ORIGIN+"/mobile/online.html")) {onlinePage=true;nearby.visible=false;return false;}
                return true;
            }

            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if ("0.peerjs.com".equals(request.getUrl().getHost()) && "https".equals(request.getUrl().getScheme())) return null;
                if (!"GET".equals(request.getMethod())) return forbidden();
                String url = request.getUrl().toString();
                String asset;
                String type;
                if (url.equals(HOME)) { asset = "index.html"; type = "text/html"; }
                else if (url.equals(APP_ORIGIN+"/mobile/online.html")) {asset="online.html";type="text/html";}
                else if (url.equals(APP_ORIGIN+"/mobile/online.js")) {asset="online.js";type="text/javascript";}
                else if (url.equals(APP_ORIGIN+"/mobile/peerjs.min.js")) {asset="peerjs.min.js";type="text/javascript";}
                else if (url.equals(APP_ORIGIN + "/mobile/style.css")) { asset = "style.css"; type = "text/css"; }
                else if (url.equals(APP_ORIGIN+"/mobile/lang.js")) {asset="lang.js";type="text/javascript";}
                else if (url.equals(APP_ORIGIN + "/mobile/app.js")) { asset = "app.js"; type = "text/javascript"; }
                else if (url.equals(APP_ORIGIN + "/mobile/sync.js")) { asset = "sync.js"; type = "text/javascript"; }
                else if (url.equals(APP_ORIGIN + "/mobile/phone-audio.js")) { asset = "phone-audio.js"; type = "text/javascript"; }
                else return forbidden();
                try {
                    return new WebResourceResponse(type, "utf-8", 200, "OK", Collections.singletonMap(
                            "Content-Security-Policy", "default-src 'self'; connect-src https://0.peerjs.com wss://0.peerjs.com; media-src blob:; img-src 'self' data:; style-src 'self' 'unsafe-inline'"),
                            getAssets().open("mobile/" + asset));
                } catch (java.io.IOException exception) {
                    return forbidden();
                }
            }

            @Override public void onPageFinished(WebView view, String url) {
                if (view == web && (url.equals(HOME) || url.equals(APP_ORIGIN+"/mobile/online.html")))
                    view.evaluateJavascript("window.I18n && I18n.render('" + (english?"en":"fa") + "')", null);
                if(view==web && url.equals(HOME)){onlinePage=false;nearby.visible=true;}
                if (view == web && url.equals(HOME)) {showDevices(); if (!error.isEmpty()) showHomeMessage(error);}
            }

            @Override public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
                if (view == web) showJoin(tr("پلیر بسته شد. دوباره به جلسه وصل شوید."));
                return true;
            }
        });
        browser.loadUrl(HOME);
    }

    private void showHomeMessage(String error) {
        if (web == null || session != null || !HOME.equals(web.getUrl())) return;
        web.evaluateJavascript("document.getElementById('homeMessage').textContent=" + JSONObject.quote(error), null);
    }

    private void showLinkDialog() {
        EditText link = new EditText(this);
        link.setTextColor(Color.WHITE);
        link.setSingleLine(true);
        link.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        link.setTextDirection(View.TEXT_DIRECTION_LTR);
        link.setHint("http://192.168.…");
        link.setText(previousLink);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(tr("لینک جلسهٔ SyncPlay"))
                .setView(link).setNegativeButton(tr("لغو"), null)
                .setNeutralButton(tr("چسباندن"), null).setPositiveButton(tr("ورود"), null).create();
        dialog.setOnShowListener(unused -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                ClipboardManager clipboard = getSystemService(ClipboardManager.class);
                android.content.ClipData clip = clipboard.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) link.setText(clip.getItemAt(0).getText());
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                URI parsed = SessionLink.parse(link.getText().toString());
                if (parsed == null) { link.setError(tr("لینک کامل جلسه را وارد کنید.")); return; }
                dialog.dismiss();
                open(parsed.toString());
            });
        });
        dialog.show();
        link.selectAll();
    }

    private void scanInvitation() {
        if (scanner != null) return;
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, SCAN_PERMISSION);
            return;
        }
        QrPreview preview = new QrPreview(this, result -> {
            if (scanner == null) return;
            scanner.dismiss();
            open(result.toString());
        }, () -> {
            if (scanner == null) return;
            scanner.dismiss();
            showHomeMessage(tr("دوربین در دسترس نیست. از «وارد کردن لینک» استفاده کنید."));
        });
        FrameLayout panel = new FrameLayout(this);
        int height = (int) (Math.min(360, getResources().getConfiguration().screenWidthDp) *
                getResources().getDisplayMetrics().density);
        panel.addView(preview, new FrameLayout.LayoutParams(-1, height));
        scanner = new AlertDialog.Builder(this).setTitle(tr("اسکن QR جلسه"))
                .setView(panel).setNegativeButton(tr("لغو"), null)
                .setNeutralButton(tr("وارد کردن لینک"), (dialog, button) -> showLinkDialog()).create();
        scanner.setOnDismissListener(dialog -> {
            preview.close();
            scanner = null;
        });
        scanner.show();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == AUDIO_PERMISSION) {
            if (!capturePending) return;
            if (results.length == 1 && results[0] == PackageManager.PERMISSION_GRANTED) requestCapture();
            else {
                capturePending = false;
                audioMessage("اجازهٔ اشتراک صدا داده نشد.", "Audio sharing permission was declined.");
            }
            return;
        }
        if (code != SCAN_PERMISSION || session != null) return;
        if (results.length == 1 && results[0] == PackageManager.PERMISSION_GRANTED) scanInvitation();
        else showHomeMessage(tr("برای اسکن به دوربین اجازه دهید، یا لینک جلسه را وارد کنید."));
    }

    private void open(String address) {
        URI parsed = SessionLink.parse(address);
        if (parsed == null) {
            showHomeMessage(tr("لینک کامل جلسه را از گوشی میزبان یا برنامهٔ ویندوز بگیرید."));
            return;
        }
        hostAttempt++;
        startingHost = false;
        stopHost();
        previousLink = parsed.toString();
        openPlayer(parsed);
    }

    private void openPlayer(URI parsed) {
        closePlayer();
        session = parsed;
        WebView browser = createBrowser();
        browser.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (languageAction(view, request, parsed.toString())) return true;
                if (liveCapture && hosting != null && request.isForMainFrame() && request.hasGesture() &&
                        request.getUrl().toString().equals(parsed+"stop-audio")) { showJoin(""); return true; }
                if (hosting!=null && request.isForMainFrame() && request.hasGesture() && request.getUrl().toString().startsWith(parsed+"device/")) {
                    selectDevice(request.getUrl().getLastPathSegment());return true;
                }
                return !SessionLink.sameOrigin(parsed, request.getUrl().toString());
            }

            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String scheme = request.getUrl().getScheme();
                if (("http".equals(scheme) || "https".equals(scheme)) &&
                        !SessionLink.sameOrigin(parsed, request.getUrl().toString())) return forbidden();
                return null;
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) failed(view);
            }

            @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (request.isForMainFrame()) failed(view);
            }

            @Override public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
                if (view == web) showJoin(tr("پلیر بسته شد. دوباره به جلسه وصل شوید."));
                return true;
            }
        });
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        browser.loadUrl(session + (hosting != null ? "?native=1&invite=1" : "?native=1") + (english ? "&lang=en" : "&lang=fa"));
    }

    private static WebResourceResponse forbidden() {
        return new WebResourceResponse("text/plain", "utf-8", 403, "Forbidden",
                Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }

    private WebView createBrowser() {
        WebView browser = new WebView(this);
        web = browser;
        browser.setBackgroundColor(BACKGROUND);
        WebSettings settings = browser.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setMediaPlaybackRequiresUserGesture(false);
        browser.setWebChromeClient(new Chrome());
        root.addView(browser, new FrameLayout.LayoutParams(-1, -1));
        return browser;
    }

    private void failed(WebView view) {
        root.post(() -> {
            if (view == web) showJoin(tr("جلسه باز نشد. وای‌فای و لینک تازهٔ میزبان را بررسی کنید."));
        });
    }

    private void chooseHostAddress() {
        int attempt=++hostAttempt;
        startingHost=true;
        List<String> peers=new ArrayList<>();
        if(devices.containsKey(selectedFriend)) peers.add(devices.get(selectedFriend).ip);
        for(Device d:devices.values()) peers.add(d.ip);
        new Thread(()->{
            String address=preferredAddress(peers);
            runOnUiThread(()->{
                if(isDestroyed() || isFinishing() || hostAttempt!=attempt || onlinePage) return;
                startingHost=false;
                if(address!=null) pickHostMovie(address);
                else showHomeMessage(tr("وای‌فای یا هات‌اسپات را روشن کنید و روی هر دو گوشی SyncPlay را باز کنید. اگر شبکه دیده نشد از تنظیم دستی یا اتاق اینترنتی استفاده کنید."));
            });
        },"SyncPlay network selection").start();
    }

    private void enterHostAddress() {
        EditText address = new EditText(this);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint("192.168.43.1");
        address.setTextDirection(View.TEXT_DIRECTION_LTR);
        new AlertDialog.Builder(this).setTitle(tr("نشانی گوشی در شبکهٔ محلی"))
                .setMessage(tr("اگر این گوشی هات‌اسپات ساخته، نشانی Gateway را در تنظیمات وای‌فای یکی از گوشی‌های متصل ببینید."))
                .setView(address).setNegativeButton(tr("لغو"), null)
                .setPositiveButton(tr("ادامه"), (dialog, selected) -> pickHostMovie(address.getText().toString().trim())).show();
    }

    private void pickHostMovie(String address) {
        if (!isPrivateAddress(address)) {
            showHomeMessage(tr("نشانی IPv4 خصوصی هات‌اسپات یا وای‌فای را وارد کنید."));
            return;
        }
        hostAddress = address;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"video/mp4", "audio/mpeg", "audio/mp3"});
        try {
            startActivityForResult(intent, PICK_HOST_VIDEO);
        } catch (ActivityNotFoundException exception) {
            showHomeMessage(tr("فایل‌خوان اندروید در دسترس نیست."));
        }
    }

    private static List<String> localAddresses() {
        List<String> addresses = new ArrayList<>();
        try {
            for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String name = nic.getName().toLowerCase(Locale.ROOT);
                if (!nic.isUp() || nic.isLoopback() || name.matches("^(rmnet|pdp|ccmni|wwan|tun|tap|ipsec|clat).*")) continue;
                for (InetAddress addr : Collections.list(nic.getInetAddresses())) {
                    if (!(addr instanceof Inet4Address) || !isPrivateAddress(addr.getHostAddress())) continue;
                    if (name.startsWith("ap") || name.startsWith("swlan")) addresses.add(0, addr.getHostAddress());
                    else addresses.add(addr.getHostAddress());
                }
            }
        } catch (Exception ignored) { }
        return addresses;
    }

    private static boolean isPrivateAddress(String address) {
        String[] pieces = address.split("\\.", -1);
        if (pieces.length != 4) return false;
        int[] values = new int[4];
        for (int i = 0; i < 4; i++) {
            if (!pieces[i].matches("0|[1-9][0-9]{0,2}")) return false;
            values[i] = Integer.parseInt(pieces[i]);
            if (values[i] > 255) return false;
        }
        return values[0] == 10 || (values[0] == 192 && values[1] == 168) ||
                (values[0] == 172 && values[1] >= 16 && values[1] <= 31) ||
                (values[0] == 100 && values[1] >= 64 && values[1] <= 127);
    }

    private void hostMovie(Uri file) {
        if (hostAddress == null || file == null) return;
        int attempt = ++hostAttempt;
        String address = hostAddress;
        startingHost = true;
        showHomeMessage(tr("در حال آماده‌سازی جلسه…"));
        new Thread(() -> {
            LanHost server = null;
            try {
                AndroidMovie movie = new AndroidMovie(getContentResolver(), file);
                LanRoom room = movie.read(this);
                server = new LanHost(address, room, name -> getAssets().open("mobile/" + name), movie);
                server.open();
                LanHost started = server;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || hostAttempt != attempt) { started.stop(); return; }
                    startingHost = false;
                    hosting = started;
                    nearby.room=room.id;
                    Device friend=devices.get(selectedFriend);
                    if(friend!=null) invite(selectedFriend,friend);
                    selectedFriend="";
                    openPlayer(URI.create(started.ownUrl()));
                });
            } catch (Exception exception) {
                if (server != null) server.stop();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || hostAttempt != attempt) return;
                    startingHost = false;
                    showHomeMessage(exception instanceof java.io.IOException ?
                            tr(exception.getMessage()) : tr("ساخت جلسه ممکن نشد. فایل را روی گوشی ذخیره و دوباره انتخاب کنید."));
                });
            }
        }, "SyncPlay host startup").start();
    }

    private void audioMessage(String fa, String en) {
        String message = english ? en : fa;
        if (onlinePage && web != null)
            web.evaluateJavascript("window.phoneAudioError && window.phoneAudioError(" + JSONObject.quote(message) + ")", null);
        else showHomeMessage(message);
    }

    private void beginPhoneAudio(boolean internet) {
        if (capturePending || liveCapture || startingHost || session != null) return;
        if (android.os.Build.VERSION.SDK_INT < 29) {
            audioMessage("اشتراک صدای گوشی به اندروید ۱۰ یا بالاتر نیاز دارد.", "Phone audio sharing requires Android 10 or later.");
            return;
        }
        captureOnline = internet;
        if (!internet) {
            List<String> addresses = localAddresses();
            if (addresses.isEmpty()) {
                audioMessage("ابتدا وای‌فای یا هات‌اسپات را روشن کنید.", "Connect to Wi-Fi or a hotspot first.");
                return;
            }
            hostAddress = addresses.get(0);
        }
        capturePending = true;
        new AlertDialog.Builder(this).setTitle(english ? "Share phone audio" : "اشتراک صدای گوشی")
                .setMessage(english
                        ? "Android will ask for permission to share playback. Choose the entire screen if asked. SyncPlay only receives media audio. Some apps block capture."
                        : "اندروید اجازهٔ اشتراک پخش را می‌خواهد. اگر گزینهٔ انتخاب صفحه ظاهر شد، کل صفحه را انتخاب کنید. SyncPlay فقط صدای رسانه را دریافت می‌کند. بعضی برنامه‌ها اجازهٔ دریافت صدا نمی‌دهند.")
                .setPositiveButton(english ? "Continue" : "ادامه", (dialog, button) -> {
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
                        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, AUDIO_PERMISSION);
                    else requestCapture();
                }).setNegativeButton(english ? "Cancel" : "لغو", (dialog, button) -> capturePending = false)
                .setOnCancelListener(dialog -> capturePending = false).show();
    }

    private void requestCapture() {
        try {
            android.media.projection.MediaProjectionManager manager =
                    getSystemService(android.media.projection.MediaProjectionManager.class);
            startActivityForResult(manager.createScreenCaptureIntent(), CAPTURE_CONSENT);
        } catch (Exception exception) {
            capturePending = false;
            audioMessage("اشتراک صدای گوشی در دسترس نیست.", "Phone audio sharing is unavailable.");
        }
    }

    private void startPhoneAudio(int result, Intent consent) {
        if (liveCapture || isFinishing() || isDestroyed()) return;
        final boolean internet = captureOnline;
        final String address = hostAddress;
        final java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        final java.util.concurrent.atomic.AtomicBoolean audible = new java.util.concurrent.atomic.AtomicBoolean();
        final java.util.concurrent.atomic.AtomicReference<LanHost> audioHost = new java.util.concurrent.atomic.AtomicReference<>();
        liveCapture = true;
        PhoneAudioService.Listener listener = new PhoneAudioService.Listener() {
            @Override public void started() {
                if (captureOwner != this) return;
                if (internet) {
                    web.evaluateJavascript("window.startPhoneAudio && window.startPhoneAudio()", null);
                    return;
                }
                new Thread(() -> {
                    LanRoom room = new LanRoom("Live audio", 0, 0, "");
                    LanHost server = new LanHost(address, room, name -> getAssets().open("mobile/" + name), null, true);
                    try {
                        server.open();
                        runOnUiThread(() -> {
                            if (captureOwner != this || isDestroyed()) { server.stop(); return; }
                            hosting = server;
                            audioHost.set(server);
                            server.audioDetected = audible.get();
                            nearby.room = room.id;
                            openPlayer(URI.create(server.ownUrl()));
                        });
                    } catch (Exception exception) {
                        server.stop();
                        runOnUiThread(() -> {
                            if (captureOwner == this) {
                                stopPhoneAudio();
                                audioMessage("اتاق صدای زنده باز نشد.", "Couldn’t open the live audio room.");
                            }
                        });
                    }
                }, "SyncPlay live room").start();
            }

            @Override public void samples(byte[] pcm) {
                if (!internet) {
                    LanHost server = audioHost.get();
                    if (server != null) server.broadcastAudio(pcm);
                    return;
                }
                if (!queued.compareAndSet(false, true)) return;
                String encoded = android.util.Base64.encodeToString(pcm, android.util.Base64.NO_WRAP);
                runOnUiThread(() -> {
                    if (captureOwner != this || web == null || !onlinePage ||
                            !(APP_ORIGIN+"/mobile/online.html").equals(web.getUrl())) {
                        queued.set(false);
                        return;
                    }
                    web.evaluateJavascript("window.phoneAudioChunk && window.phoneAudioChunk(" + JSONObject.quote(encoded) + ")",
                            value -> queued.set(false));
                });
            }

            @Override public void signal(boolean heard) {
                audible.set(heard);
                LanHost server = audioHost.get();
                if (server != null) server.audioDetected = heard;
                if (internet) runOnUiThread(() -> {
                    if (captureOwner == this && web != null && onlinePage)
                        web.evaluateJavascript("window.phoneAudioSignal && window.phoneAudioSignal(" + audible.get() + ")", null);
                });
            }

            @Override public void ended(boolean failed) {
                if (captureOwner != this) return;
                showJoin(failed ? (english ? "Couldn’t capture phone audio." : "دریافت صدای گوشی ممکن نشد.") : "");
            }
        };
        captureOwner = listener;
        PhoneAudioService.requested = listener;
        Intent service = new Intent(this, PhoneAudioService.class)
                .putExtra("result", result).putExtra("consent", consent).putExtra("english", english);
        try { startForegroundService(service); }
        catch (Exception exception) {
            stopPhoneAudio();
            audioMessage("دریافت صدای گوشی ممکن نشد.", "Couldn’t capture phone audio.");
        }
    }

    private void stopPhoneAudio() {
        capturePending = false;
        if (captureOwner == null) return;
        if (PhoneAudioService.requested == captureOwner) PhoneAudioService.requested = null;
        captureOwner = null;
        liveCapture = false;
        stopService(new Intent(this, PhoneAudioService.class));
    }

    private void stopHost() {
        stopPhoneAudio();
        LanHost server = hosting;
        hosting = null;
        if(nearby!=null) nearby.room="";
        if (server != null) new Thread(server::stop, "SyncPlay host shutdown").start();
    }

    private void closePlayer() {
        if (scanner != null) scanner.dismiss();
        hideFullscreen();
        root.removeAllViews();
        if (pendingFile != null) {
            pendingFile.onReceiveValue(null);
            pendingFile = null;
        }
        if (web != null) {
            WebView closing = web;
            web = null;
            closing.destroy();
        }
        session = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void hideFullscreen() {
        if (fullscreen == null) return;
        root.removeView(fullscreen);
        fullscreen = null;
        if (web != null) web.setVisibility(View.VISIBLE);
        root.setSystemUiVisibility(0);
        root.requestApplyInsets();
        if (fullscreenCallback != null) fullscreenCallback.onCustomViewHidden();
        fullscreenCallback = null;
    }

    @Override public void onBackPressed() {
        if (fullscreen != null) hideFullscreen();
        else if (session != null || onlinePage) showJoin("");
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        root.removeCallbacks(tick);
        if(nearby!=null) nearby.close();
        if(multicast!=null && multicast.isHeld()) multicast.release();
        hostAttempt++;
        closePlayer();
        stopHost();
        super.onDestroy();
    }

    @Override protected void onStart() {
        super.onStart();
        if(nearby!=null) nearby.visible=!onlinePage;
        try { if(multicast!=null && !multicast.isHeld()) multicast.acquire(); }
        catch(Exception ignored) { }
    }

    @Override protected void onStop() {
        if (scanner != null) scanner.dismiss();
        if (nearby!=null) nearby.visible=liveCapture && !captureOnline;
        if(!liveCapture && multicast!=null && multicast.isHeld()) multicast.release();
        super.onStop();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CAPTURE_CONSENT) {
            if (!capturePending) return;
            capturePending = false;
            if (resultCode == RESULT_OK && data != null) startPhoneAudio(resultCode, data);
            else audioMessage("اجازهٔ اشتراک صدا داده نشد.", "Audio sharing permission was declined.");
            return;
        }
        if (requestCode == PICK_HOST_VIDEO) {
            if(resultCode!=RESULT_OK) selectedFriend="";
            if (resultCode == RESULT_OK && data != null) hostMovie(data.getData());
            return;
        }
        if (requestCode != PICK_FILE || pendingFile == null) return;
        ValueCallback<Uri[]> callback = pendingFile;
        pendingFile = null;
        callback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
    }

    private final class Chrome extends WebChromeClient {
        @Override public void onPermissionRequest(PermissionRequest request) {
            request.deny();
        }

        @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
            if (pendingFile != null) pendingFile.onReceiveValue(null);
            pendingFile = callback;
            Intent files = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            files.addCategory(Intent.CATEGORY_OPENABLE);
            String[] accepted = params.getAcceptTypes();
            boolean movie = false;
            for (String type : accepted) {
                if (type.equalsIgnoreCase("video/mp4") || type.equalsIgnoreCase(".mp4")) movie = true;
            }
            files.setType("*/*");
            if (movie) files.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"video/*","audio/mpeg","audio/mp3"});
            try {
                startActivityForResult(files, PICK_FILE);
            } catch (ActivityNotFoundException ignored) {
                pendingFile = null;
                callback.onReceiveValue(null);
            }
            return true;
        }

        @Override public void onShowCustomView(View view, CustomViewCallback callback) {
            hideFullscreen();
            if (web == null) { callback.onCustomViewHidden(); return; }
            fullscreen = view;
            fullscreenCallback = callback;
            web.setVisibility(View.GONE);
            root.addView(view, new FrameLayout.LayoutParams(-1, -1));
            root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN);
        }

        @Override public void onHideCustomView() {
            hideFullscreen();
        }
    }
}
