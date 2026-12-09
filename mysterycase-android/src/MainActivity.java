package com.mdibrahim.mysterycase;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    static final String VERSION = "1.0.1";
    static final String PREFIX = "mysterycase-android-v";
    static final String REPO = "pcpulse-app/pcpulse";
    static final String BG = "#0E1420";

    final Handler ui = new Handler(Looper.getMainLooper());
    WebView web;
    Vibrator vib;
    SharedPreferences prefs;
    boolean checking = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        prefs = getSharedPreferences("case", MODE_PRIVATE);

        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        w.setStatusBarColor(Color.parseColor(BG));
        w.setNavigationBarColor(Color.parseColor(BG));
        if (Build.VERSION.SDK_INT >= 29) {
            w.setNavigationBarContrastEnforced(false);
            w.setStatusBarContrastEnforced(false);
        }
        if (Build.VERSION.SDK_INT >= 28) {
            w.getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        if (Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false);
        applyFullscreen();

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor(BG));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setLoadWithOverviewMode(false);
        s.setUseWideViewPort(false);
        s.setTextZoom(100);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");

        ui.postDelayed(new Runnable() { public void run() { doCheck(false); } }, 7000);
    }

    void applyFullscreen() {
        View d = getWindow().getDecorView();
        int f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        d.setSystemUiVisibility(f);
    }

    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        if (has) applyFullscreen();
    }

    @Override protected void onResume() { super.onResume(); applyFullscreen(); if (web != null) web.onResume(); }
    @Override protected void onPause() { if (web != null) web.onPause(); super.onPause(); }

    @Override
    public void onBackPressed() {
        if (web == null) { super.onBackPressed(); return; }
        web.evaluateJavascript("(window.onAndroidBack?window.onAndroidBack():'menu')", value -> {
            String v = value == null ? "menu" : value.replace("\"", "").trim();
            if (v.equals("handled")) return;
            if (v.equals("playing")) { moveTaskToBack(true); return; }
            finish();
        });
    }

    void jsState(final String txt) {
        ui.post(() -> {
            if (web == null) return;
            String q = JSONObject.quote(txt);
            web.evaluateJavascript("window.updateState&&window.updateState(" + q + ")", null);
        });
    }

    class Bridge {
        @JavascriptInterface public String version() { return VERSION; }

        @JavascriptInterface public void saveData(String json) {
            try { prefs.edit().putString("save", json).apply(); } catch (Exception ignored) {}
        }
        @JavascriptInterface public String loadData() {
            try { return prefs.getString("save", ""); } catch (Exception e) { return ""; }
        }
        @JavascriptInterface public void vibrate(int ms) {
            try {
                if (vib != null) vib.vibrate(VibrationEffect.createOneShot(Math.max(1, Math.min(400, ms)), VibrationEffect.DEFAULT_AMPLITUDE));
            } catch (Exception ignored) {}
        }
        @JavascriptInterface public void checkUpdate() { ui.post(() -> doCheck(true)); }
    }

    static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int p = 0, q = 0;
            try { if (i < x.length) p = Integer.parseInt(x[i].trim()); } catch (Exception ignored) {}
            try { if (i < y.length) q = Integer.parseInt(y[i].trim()); } catch (Exception ignored) {}
            if (p != q) return p > q;
        }
        return false;
    }

    void doCheck(final boolean visible) {
        if (checking) return;
        checking = true;
        if (visible) jsState("بيدور على تحديث…");
        new Thread(() -> {
            String latest = null, apk = null;
            boolean ok = false;
            try {
                HttpsURLConnection c = (HttpsURLConnection) new URL("https://api.github.com/repos/" + REPO + "/releases?per_page=50").openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "mysterycase");
                if (c.getResponseCode() == 200) {
                    ok = true;
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    InputStream in = c.getInputStream();
                    byte[] buf = new byte[8192];
                    int r;
                    while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
                    in.close();
                    JSONArray arr = new JSONArray(bos.toString("UTF-8"));
                    latest = "";
                    for (int k = 0; k < arr.length(); k++) {
                        JSONObject j = arr.getJSONObject(k);
                        String tag = j.optString("tag_name");
                        if (!tag.startsWith(PREFIX) || j.optBoolean("draft")) continue;
                        String ver = tag.substring(PREFIX.length());
                        if (ver.startsWith("v")) ver = ver.substring(1);
                        if (latest.isEmpty() || newer(ver, latest)) {
                            JSONArray as = j.optJSONArray("assets");
                            String found = null;
                            if (as != null) for (int i = 0; i < as.length(); i++) {
                                JSONObject o = as.getJSONObject(i);
                                if (o.optString("name").toLowerCase(Locale.US).endsWith(".apk")) found = o.optString("browser_download_url");
                            }
                            if (found != null) { latest = ver; apk = found; }
                        }
                    }
                }
            } catch (Exception ignored) { ok = false; }
            final String fLatest = latest, fApk = apk;
            final boolean fOk = ok;
            checking = false;
            ui.post(() -> {
                if (!fOk || fLatest == null) {
                    if (visible) jsState("مش عارف أوصل بالنت. التطبيق شغال عادي من غير تحديث.");
                    return;
                }
                if (!fLatest.isEmpty() && newer(fLatest, VERSION) && fApk != null) {
                    if (visible) jsState("فيه إصدار جديد: v" + fLatest);
                    askUpdate(fLatest, fApk);
                } else {
                    if (visible) jsState("إنت على آخر إصدار — v" + VERSION);
                }
            });
        }, "update").start();
    }

    void askUpdate(final String ver, final String url) {
        if (isFinishing()) return;
        new AlertDialog.Builder(this)
                .setTitle("تحديث جديد — v" + ver)
                .setMessage("هيتنزّل التحديث، وبعدها هيفتح مُثبِّت الأندرويد عشان تكمّل.")
                .setPositiveButton("حدّث دلوقتي", (x, y) -> downloadAndInstall(url))
                .setNegativeButton("بعدين", null).show();
    }

    void downloadAndInstall(final String url) {
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("بينزّل…").setView(new ProgressBar(this)).setCancelable(false).create();
        d.show();
        new Thread(() -> {
            boolean ok = false;
            try {
                File f = new File(getCacheDir(), "update.apk");
                HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(10000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "mysterycase");
                if (c.getResponseCode() == 200) {
                    InputStream in = c.getInputStream();
                    FileOutputStream out = new FileOutputStream(f);
                    byte[] buf = new byte[16384];
                    int r;
                    long total = 0;
                    while ((r = in.read(buf)) != -1) { out.write(buf, 0, r); total += r; }
                    out.close();
                    in.close();
                    ok = total > 10000;
                }
            } catch (Exception ignored) {}
            final boolean fok = ok;
            ui.post(() -> {
                d.dismiss();
                if (!fok) {
                    new AlertDialog.Builder(this).setMessage("التنزيل فشل. جرّب تاني بعد شوية.").setPositiveButton("تمام", null).show();
                    return;
                }
                try {
                    if (!getPackageManager().canRequestPackageInstalls()) {
                        Toast.makeText(this, "اسمح بتثبيت التطبيقات من «ملف القضية» وجرّب تاني", Toast.LENGTH_LONG).show();
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                        return;
                    }
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.mysterycase.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("مش عارف أفتح المُثبِّت: " + e.getMessage()).setPositiveButton("تمام", null).show();
                }
            });
        }, "download").start();
    }
}
