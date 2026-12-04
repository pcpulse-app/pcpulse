package com.mdibrahim.pharaoh;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    static final String VERSION = "1.0.11";
    final Handler ui = new Handler(Looper.getMainLooper());
    Game game;
    GameView view;
    SharedPreferences prefs;
    Vibrator vib;
    AudioTrack musTrack;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("pharaoh", MODE_PRIVATE);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        game = new Game(new Game.Store() {
            public int getInt(String k, int d) { return prefs.getInt(k, d); }
            public void putInt(String k, int v) { prefs.edit().putInt(k, v).apply(); }
        }, new Game.Host() {
            public void vibrate(int ms) {
                try { if (vib != null) vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)); } catch (Exception ignored) {}
            }
            public void sfx(int id) {
                try {
                    Sound.build();
                    final short[] d = Sound.fx[id];
                    if (d == null) return;
                    AudioTrack t = new AudioTrack.Builder()
                            .setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_GAME)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                            .setAudioFormat(new AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(Sound.SR)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .setBufferSizeInBytes(d.length * 2).build();
                    t.write(d, 0, d.length);
                    t.setVolume(0.9f);
                    t.play();
                    final AudioTrack tt = t;
                    ui.postDelayed(new Runnable() {
                        public void run() {
                            try { tt.stop(); tt.release(); } catch (Exception ignored) {}
                        }
                    }, (long) (d.length * 1000L / Sound.SR) + 150);
                } catch (Exception ignored) {}
            }

            public void music(boolean on) {
                try {
                    if (on && Sound.loop.length > 0) {
                        Sound.build();
                        if (musTrack == null) {
                            musTrack = new AudioTrack.Builder()
                                    .setAudioAttributes(new AudioAttributes.Builder()
                                            .setUsage(AudioAttributes.USAGE_GAME)
                                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                                    .setAudioFormat(new AudioFormat.Builder()
                                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                            .setSampleRate(Sound.SR)
                                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                                    .setTransferMode(AudioTrack.MODE_STATIC)
                                    .setBufferSizeInBytes(Sound.loop.length * 2).build();
                            musTrack.write(Sound.loop, 0, Sound.loop.length);
                            musTrack.setLoopPoints(0, Sound.loop.length, -1);
                            musTrack.setVolume(0.45f);
                        }
                        musTrack.play();
                    } else if (musTrack != null) {
                        musTrack.pause();
                    }
                } catch (Exception ignored) {}
            }
        });
        Typeface ar;
        try { ar = Typeface.createFromAsset(getAssets(), "pixel.ttf"); } catch (Exception e) { ar = Typeface.DEFAULT_BOLD; }
        game.setFonts(ar, Typeface.DEFAULT_BOLD);
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            Art.setHero(
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("hero_idle.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("hero_run0.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("hero_run1.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("hero_run2.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("hero_run3.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("hero_atk.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("hero_jump.png"), null, o));
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            String[][] files = new String[15][];
            files[0] = new String[]{"mon_scarab_fly.png", "mon_scarab_fly.png", "mon_scarab_fly.png", "mon_scarab_dead.png"};
            files[1] = new String[]{"mon_mummy_idle.png", "mon_mummy_walk.png", "mon_mummy_attack.png", "mon_mummy_dead.png"};
            files[4] = new String[]{"mon_cat_idle.png", "mon_cat_walk.png", "mon_cat_attack.png", "mon_cat_dead.png"};
            files[13] = new String[]{"mon_croc_idle.png", "mon_croc_walk.png", "mon_croc_attack.png", "mon_croc_dead.png"};
            files[14] = new String[]{"mon_priest_idle.png", "mon_priest_walk.png", "mon_priest_attack.png", "mon_priest_dead.png"};
            files[7] = new String[]{"mon_snake_idle.png", "mon_snake_walk.png", "mon_snake_strike.png", "mon_snake_dead.png"};
            android.graphics.Bitmap[][] mon = new android.graphics.Bitmap[15][];
            for (int i = 0; i < files.length; i++) {
                if (files[i] == null) continue;
                android.graphics.Bitmap[] poses = new android.graphics.Bitmap[4];
                for (int k = 0; k < 4; k++)
                    poses[k] = android.graphics.BitmapFactory.decodeStream(getAssets().open(files[i][k]), null, o);
                mon[i] = poses;
            }
            Art.setMonsters(mon);
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            android.graphics.Bitmap[] jars = new android.graphics.Bitmap[4];
            for (int i = 0; i < 4; i++)
                jars[i] = android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_jar" + (i + 1) + ".png"), null, o);
            Art.setJars(jars);
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            android.graphics.Bitmap[] bg = new android.graphics.Bitmap[10];
            for (int i = 0; i < 10; i++) {
                try { bg[i] = android.graphics.BitmapFactory.decodeStream(getAssets().open("bg_level" + (i + 1) + ".jpg"), null, o); }
                catch (Exception ignored) {}
            }
            Art.setBackgrounds(bg);
            try { Art.setMenuBg(android.graphics.BitmapFactory.decodeStream(getAssets().open("menu_bg.png"), null, o)); }
            catch (Exception e) { Art.setMenuBg(null); }
            try { Art.setGate(android.graphics.BitmapFactory.decodeStream(getAssets().open("gate.png"), null, o)); }
            catch (Exception e) { Art.setGate(null); }
            try { Art.setEndingArt(android.graphics.BitmapFactory.decodeStream(getAssets().open("ending_scene.png"), null, o)); }
            catch (Exception e) { Art.setEndingArt(null); }
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            Art.setProps(
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_coin.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_diamond.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_scroll.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_chest.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_sarc.png"), null, o),
                    android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_papyrus.png"), null, o));
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            android.graphics.Bitmap[] intro = new android.graphics.Bitmap[6];
            for (int i = 0; i < 6; i++) {
                try { intro[i] = android.graphics.BitmapFactory.decodeStream(getAssets().open("intro_" + (i + 1) + ".jpg"), null, o); }
                catch (Exception ignored) {}
            }
            Art.setIntro(intro);
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            android.graphics.Bitmap[] bs = new android.graphics.Bitmap[7];
            for (int i = 0; i < 7; i++) bs[i] = android.graphics.BitmapFactory.decodeStream(getAssets().open("boss_" + (i + 1) + ".png"), null, o);
            Art.setBoss(bs);
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            Art.setSword(android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_sword.png"), null, o));
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            Art.setTorch(android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_torch.png"), null, o));
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            Art.setPillar(android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_pillar.png"), null, o));
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            Art.setTreasure(android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_treasure_s.png"), null, o),
                            android.graphics.BitmapFactory.decodeStream(getAssets().open("prop_treasure_b.png"), null, o));
        } catch (Exception ignored) {}
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inScaled = false;
            o.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            String[] bn = {"atk", "jump", "left", "right"};
            android.graphics.Bitmap[] bb = new android.graphics.Bitmap[4];
            for (int i = 0; i < 4; i++) bb[i] = android.graphics.BitmapFactory.decodeStream(getAssets().open("btn_" + bn[i] + ".png"), null, o);
            Art.setButtons(bb);
        } catch (Exception ignored) {}
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        view = new GameView(this, game);
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        immersive();
        ui.postDelayed(this::doCheck, 4000);
        game.startMusic();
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
        synchronized (game) { game.pause(); }
        prefs.edit().putInt("coins", game.coins).apply();
    }

    @Override
    public void onBackPressed() {
        synchronized (game) { game.back(); }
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
                c.setRequestProperty("User-Agent", "pharaoh");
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
                        if (!tag.startsWith("pharaoh-android-v") || j.optBoolean("draft")) continue;
                        String ver = tag.substring("pharaoh-android-v".length());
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
                            .setTitle("New version v" + fLatest)
                            .setMessage("It will download and open the installer.")
                            .setPositiveButton("Update Now", (x, y) -> downloadAndInstall(fApk))
                            .setNegativeButton("Later", null).show();
                }
            });
        }, "update").start();
    }

    void downloadAndInstall(final String url) {
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Downloading update...").setView(new ProgressBar(this)).setCancelable(false).create();
        d.show();
        new Thread(() -> {
            boolean ok = false;
            try {
                java.io.File f = new java.io.File(getCacheDir(), "update.apk");
                HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(10000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "pharaoh");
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
                    new AlertDialog.Builder(this).setMessage("Download failed. Try again.").setPositiveButton("OK", null).show();
                    return;
                }
                try {
                    if (!getPackageManager().canRequestPackageInstalls()) {
                        Toast.makeText(this, "Allow \"Install unknown apps\" for this app, then come back", Toast.LENGTH_LONG).show();
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                        return;
                    }
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.pharaoh.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("Could not open the installer: " + e.getMessage()).setPositiveButton("OK", null).show();
                }
            });
        }, "download").start();
    }
}
