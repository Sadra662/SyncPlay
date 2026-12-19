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
    private static final int PICK_FILE = 20;
    private static final int PICK_HOST_VIDEO = 21;
    private static final int SCAN_PERMISSION = 22;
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
    private AlertDialog scanner;
    private boolean startingHost;
    private int hostAttempt;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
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
        else if (session == null) showJoin("لینک مستقیم جلسهٔ SyncPlay را وارد کنید.");
    }

    private void showJoin(String error) {
        hostAttempt++;
        startingHost = false;
        closePlayer();
        stopHost();
        WebView browser = createBrowser();
        browser.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame() || !request.hasGesture() || view != web) return true;
                String url = request.getUrl().toString();
                if (url.equals(APP_ORIGIN + "/action/scan")) scanInvitation();
                else if (url.equals(APP_ORIGIN + "/action/join")) showLinkDialog();
                else if (url.equals(APP_ORIGIN + "/action/host") && !startingHost) chooseHostAddress();
                return true;
            }

            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (!"GET".equals(request.getMethod())) return forbidden();
                String url = request.getUrl().toString();
                String asset;
                String type;
                if (url.equals(HOME)) { asset = "index.html"; type = "text/html"; }
                else if (url.equals(APP_ORIGIN + "/mobile/style.css")) { asset = "style.css"; type = "text/css"; }
                else if (url.equals(APP_ORIGIN + "/mobile/app.js")) { asset = "app.js"; type = "text/javascript"; }
                else if (url.equals(APP_ORIGIN + "/mobile/sync.js")) { asset = "sync.js"; type = "text/javascript"; }
                else return forbidden();
                try {
                    return new WebResourceResponse(type, "utf-8", 200, "OK", Collections.singletonMap(
                            "Content-Security-Policy", "default-src 'self'; connect-src 'none'; img-src 'self' data:; style-src 'self' 'unsafe-inline'"),
                            getAssets().open("mobile/" + asset));
                } catch (java.io.IOException exception) {
                    return forbidden();
                }
            }

            @Override public void onPageFinished(WebView view, String url) {
                if (view == web && url.equals(HOME) && !error.isEmpty()) showHomeMessage(error);
            }

            @Override public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
                if (view == web) showJoin("پلیر بسته شد. دوباره به جلسه وصل شوید.");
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
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("لینک جلسهٔ SyncPlay")
                .setView(link).setNegativeButton("لغو", null)
                .setNeutralButton("چسباندن", null).setPositiveButton("ورود", null).create();
        dialog.setOnShowListener(unused -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                ClipboardManager clipboard = getSystemService(ClipboardManager.class);
                android.content.ClipData clip = clipboard.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) link.setText(clip.getItemAt(0).getText());
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                URI parsed = SessionLink.parse(link.getText().toString());
                if (parsed == null) { link.setError("لینک کامل جلسه را وارد کنید."); return; }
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
            showHomeMessage("دوربین در دسترس نیست. از «وارد کردن لینک» استفاده کنید.");
        });
        FrameLayout panel = new FrameLayout(this);
        int height = (int) (Math.min(360, getResources().getConfiguration().screenWidthDp) *
                getResources().getDisplayMetrics().density);
        panel.addView(preview, new FrameLayout.LayoutParams(-1, height));
        scanner = new AlertDialog.Builder(this).setTitle("اسکن QR جلسه")
                .setView(panel).setNegativeButton("لغو", null)
                .setNeutralButton("وارد کردن لینک", (dialog, button) -> showLinkDialog()).create();
        scanner.setOnDismissListener(dialog -> {
            preview.close();
            scanner = null;
        });
        scanner.show();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != SCAN_PERMISSION || session != null) return;
        if (results.length == 1 && results[0] == PackageManager.PERMISSION_GRANTED) scanInvitation();
        else showHomeMessage("برای اسکن به دوربین اجازه دهید، یا لینک جلسه را وارد کنید.");
    }

    private void open(String address) {
        URI parsed = SessionLink.parse(address);
        if (parsed == null) {
            showHomeMessage("لینک کامل جلسه را از گوشی میزبان یا برنامهٔ ویندوز بگیرید.");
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
                if (view == web) showJoin("پلیر بسته شد. دوباره به جلسه وصل شوید.");
                return true;
            }
        });
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        browser.loadUrl(session + (hosting != null ? "?invite=1" : ""));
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
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setMediaPlaybackRequiresUserGesture(true);
        browser.setWebChromeClient(new Chrome());
        root.addView(browser, new FrameLayout.LayoutParams(-1, -1));
        return browser;
    }

    private void failed(WebView view) {
        root.post(() -> {
            if (view == web) showJoin("جلسه باز نشد. وای‌فای و لینک تازهٔ میزبان را بررسی کنید.");
        });
    }

    private void chooseHostAddress() {
        List<String> addresses = localAddresses();
        if (addresses.isEmpty()) {
            enterHostAddress();
            return;
        }
        String[] choices = addresses.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("نشانی وای‌فای یا هات‌اسپات این گوشی")
                .setItems(choices, (dialog, selected) -> pickHostMovie(choices[selected]))
                .setNegativeButton("لغو", null).setNeutralButton("ورود دستی", (dialog, selected) -> enterHostAddress()).show();
    }

    private void enterHostAddress() {
        EditText address = new EditText(this);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint("192.168.43.1");
        address.setTextDirection(View.TEXT_DIRECTION_LTR);
        new AlertDialog.Builder(this).setTitle("نشانی گوشی در شبکهٔ محلی")
                .setMessage("اگر این گوشی هات‌اسپات ساخته، نشانی Gateway را در تنظیمات وای‌فای یکی از گوشی‌های متصل ببینید.")
                .setView(address).setNegativeButton("لغو", null)
                .setPositiveButton("ادامه", (dialog, selected) -> pickHostMovie(address.getText().toString().trim())).show();
    }

    private void pickHostMovie(String address) {
        if (!isPrivateAddress(address)) {
            showHomeMessage("نشانی IPv4 خصوصی هات‌اسپات یا وای‌فای را وارد کنید.");
            return;
        }
        hostAddress = address;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("video/mp4");
        try {
            startActivityForResult(intent, PICK_HOST_VIDEO);
        } catch (ActivityNotFoundException exception) {
            showHomeMessage("فایل‌خوان اندروید در دسترس نیست.");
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
        } catch (java.net.SocketException ignored) { }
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
        showHomeMessage("در حال آماده‌سازی جلسه…");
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
                    openPlayer(URI.create(started.ownUrl()));
                });
            } catch (Exception exception) {
                if (server != null) server.stop();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || hostAttempt != attempt) return;
                    startingHost = false;
                    showHomeMessage(exception instanceof java.io.IOException ?
                            exception.getMessage() : "ساخت جلسه ممکن نشد. فایل را روی گوشی ذخیره و دوباره انتخاب کنید.");
                });
            }
        }, "SyncPlay host startup").start();
    }

    private void stopHost() {
        LanHost server = hosting;
        hosting = null;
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
        else if (session != null) showJoin("");
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        hostAttempt++;
        closePlayer();
        stopHost();
        super.onDestroy();
    }

    @Override protected void onStop() {
        if (scanner != null) scanner.dismiss();
        super.onStop();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_HOST_VIDEO) {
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
            files.setType(movie ? "video/*" : "*/*");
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
