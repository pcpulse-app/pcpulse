package com.mdibrahim.ruqyah;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    static final String VERSION = "1.0.0";
    static final String PREFIX = "ruqyah-android-v";
    final Handler ui = new Handler(Looper.getMainLooper());
    Ui reader;
    ReaderView view;
    SharedPreferences prefs;
    Vibrator vib;
    MediaPlayer mp;
    final HashMap<String, Boolean> audioCache = new HashMap<String, Boolean>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("ruqyah", MODE_PRIVATE);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        reader = new Ui(new Ui.Store() {
            public int getInt(String k, int d) { return prefs.getInt(k, d); }
            public void putInt(String k, int v) { prefs.edit().putInt(k, v).apply(); }
        }, new Ui.Host() {
            public void vibrate(int ms) {
                try { if (vib != null) vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)); } catch (Exception ignored) {}
            }
            public void toast(String s) {
                ui.post(() -> Toast.makeText(MainActivity.this, s, Toast.LENGTH_SHORT).show());
            }
            public void openUrl(String u) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception e) { } }
            public boolean hasAudio() { return hasAsset("audio/ruqyah.m4a"); }
            public void toggle() { if (mp != null && mp.isPlaying()) pauseAudio(); else startAudio(); }
            public boolean playing() { try { return mp != null && mp.isPlaying(); } catch (Exception e) { return false; } }
            public int posMs() {
                try { return mp != null ? mp.getCurrentPosition() : resumeMs; } catch (Exception e) { return resumeMs; }
            }
            public int durMs() {
                try { if (mp != null) return mp.getDuration(); } catch (Exception e) { }
                return 4419449;
            }
            public void seekTo(int ms) {
                resumeMs = ms;
                if (mp != null) { try { mp.seekTo(ms); } catch (Exception e) { } }
            }
            public void setRepeat(boolean on) {
                repeatOn = on;
                if (mp != null) { try { mp.setLooping(on); } catch (Exception e) { } }
            }
        });
        Typeface body, bodyB, kufi, kufiR, display;
        try { body = Typeface.createFromAsset(getAssets(), "sans_ar.ttf"); } catch (Exception e) { body = Typeface.DEFAULT; }
        try { bodyB = Typeface.createFromAsset(getAssets(), "sans_ar_bold.ttf"); } catch (Exception e) { bodyB = Typeface.DEFAULT_BOLD; }
        try { kufi = Typeface.createFromAsset(getAssets(), "kufi.ttf"); } catch (Exception e) { kufi = Typeface.DEFAULT_BOLD; }
        try { kufiR = Typeface.createFromAsset(getAssets(), "kufi_reg.ttf"); } catch (Exception e) { kufiR = Typeface.DEFAULT; }
        try { display = Typeface.createFromAsset(getAssets(), "amiri_bold.ttf"); } catch (Exception e) { display = kufi; }
        reader.setFonts(body, bodyB, kufi, kufiR, display);
        resumeMs = prefs.getInt("resume", 0);
        try {
            InputStream ei = getAssets().open("audio/env.bin");
            ByteArrayOutputStream eb = new ByteArrayOutputStream();
            byte[] bb = new byte[8192]; int rr;
            while ((rr = ei.read(bb)) != -1) eb.write(bb, 0, rr);
            ei.close();
            reader.setEnv(eb.toByteArray());
        } catch (Exception ignored) {}
        reader.restore();

        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        view = new ReaderView(this, reader);
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        immersive();
        ui.postDelayed(this::doCheck, 4000);
    }

    boolean hasAsset(String path) {
        Boolean c = audioCache.get(path);
        if (c != null) return c;
        boolean ok;
        try { AssetFileDescriptor a = getAssets().openFd(path); a.close(); ok = true; }
        catch (Exception e) { ok = false; }
        audioCache.put(path, ok);
        return ok;
    }

    int resumeMs = 0;
    boolean repeatOn = false;

    void prepare() throws Exception {
        if (mp != null) return;
        AssetFileDescriptor afd = getAssets().openFd("audio/ruqyah.m4a");
        MediaPlayer p = new MediaPlayer();
        p.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
        afd.close();
        p.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
        p.setLooping(repeatOn);
        p.setOnCompletionListener(m -> ui.post(() -> {
            if (!repeatOn) { resumeMs = 0; stopService(new Intent(MainActivity.this, PlayService.class)); }
        }));
        p.prepare();
        if (resumeMs > 0) p.seekTo(resumeMs);
        mp = p;
    }

    void startAudio() {
        try {
            prepare();
            mp.start();
            try { startService(new Intent(this, PlayService.class)); } catch (Exception ignored) {}
        } catch (Exception e) {
            releasePlayer();
            Toast.makeText(this, "تعذر تشغيل الملف الصوتي", Toast.LENGTH_SHORT).show();
        }
    }

    void pauseAudio() {
        if (mp != null) {
            try { mp.pause(); resumeMs = mp.getCurrentPosition(); } catch (Exception ignored) {}
        }
        try { stopService(new Intent(this, PlayService.class)); } catch (Exception ignored) {}
    }

    void releasePlayer() {
        if (mp != null) {
            try { resumeMs = mp.getCurrentPosition(); } catch (Exception ignored) {}
            try { mp.stop(); } catch (Exception ignored) {}
            try { mp.release(); } catch (Exception ignored) {}
            mp = null;
        }
    }

    @Override
    protected void onDestroy() {
        prefs.edit().putInt("resume", resumeMs).apply();
        releasePlayer();
        try { stopService(new Intent(this, PlayService.class)); } catch (Exception ignored) {}
        super.onDestroy();
    }

    void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) immersive();
    }

    @Override
    protected void onPause() {
        super.onPause();
        synchronized (reader) { reader.save(); }
        try { if (mp != null) resumeMs = mp.getCurrentPosition(); } catch (Exception ignored) {}
        prefs.edit().putInt("resume", resumeMs).apply();
    }

    @Override
    public void onBackPressed() {
        boolean used;
        synchronized (reader) { used = reader.onBack(); }
        if (!used) super.onBackPressed();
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

    void doCheck() {
        new Thread(() -> {
            String latest = null, apk = null;
            try {
                HttpsURLConnection c = (HttpsURLConnection) new URL("https://api.github.com/repos/pcpulse-app/pcpulse/releases?per_page=50").openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "ruqyah");
                if (c.getResponseCode() == 200) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    InputStream in = c.getInputStream();
                    byte[] buf = new byte[8192];
                    int r;
                    while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
                    JSONArray arr = new JSONArray(bos.toString("UTF-8"));
                    latest = "";
                    for (int k = 0; k < arr.length(); k++) {
                        JSONObject j = arr.getJSONObject(k);
                        String tag = j.optString("tag_name");
                        if (!tag.startsWith(PREFIX) || j.optBoolean("draft")) continue;
                        String ver = tag.substring(PREFIX.length());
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
                    if (latest.isEmpty()) latest = VERSION;
                }
            } catch (Exception ignored) { latest = null; }
            final String fLatest = latest, fApk = apk;
            ui.post(() -> {
                if (fLatest != null && newer(fLatest, VERSION) && fApk != null) {
                    new AlertDialog.Builder(this)
                            .setTitle("تحديث جديد " + fLatest)
                            .setMessage("سيتم تنزيل النسخة الجديدة ثم فتح التثبيت.")
                            .setPositiveButton("تحديث الآن", (x, y) -> downloadAndInstall(fApk))
                            .setNegativeButton("لاحقًا", null).show();
                }
            });
        }, "update").start();
    }

    void downloadAndInstall(final String url) {
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("جارٍ التنزيل…").setView(new ProgressBar(this)).setCancelable(false).create();
        d.show();
        new Thread(() -> {
            boolean ok = false;
            try {
                java.io.File f = new java.io.File(getCacheDir(), "update.apk");
                HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(10000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "ruqyah");
                if (c.getResponseCode() == 200) {
                    InputStream in = c.getInputStream();
                    java.io.FileOutputStream out = new java.io.FileOutputStream(f);
                    byte[] buf = new byte[16384];
                    int r;
                    long total = 0;
                    while ((r = in.read(buf)) != -1) { out.write(buf, 0, r); total += r; }
                    out.close();
                    ok = total > 10000;
                }
            } catch (Exception ignored) {}
            final boolean fok = ok;
            ui.post(() -> {
                d.dismiss();
                if (!fok) {
                    new AlertDialog.Builder(this).setMessage("تعذر التنزيل. حاول مرة أخرى.").setPositiveButton("حسنًا", null).show();
                    return;
                }
                try {
                    if (!getPackageManager().canRequestPackageInstalls()) {
                        Toast.makeText(this, "اسمح بتثبيت التطبيقات من هذا التطبيق ثم عُد", Toast.LENGTH_LONG).show();
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                        return;
                    }
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.ruqyah.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("تعذر فتح المثبّت: " + e.getMessage()).setPositiveButton("حسنًا", null).show();
                }
            });
        }, "download").start();
    }
}
