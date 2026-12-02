package com.mdibrahim.mimagegrabber;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.URL;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    static final String VERSION = "1.0.0";
    static final String TAG_PREFIX = "mimagegrabber-android-v";
    static final int RED = Color.rgb(230, 57, 70);
    static final int BG = Color.BLACK;
    static final int FIELD = Color.rgb(28, 28, 28);
    static final int DIM = Color.rgb(160, 160, 160);

    final Handler ui = new Handler(Looper.getMainLooper());
    EditText linkBox, fromBox, toBox, langBox;
    TextView statusTv, seriesTv, listTv, logTv;
    LinearLayout chapterBox;
    CheckBox pdfCb, looseCb, skipCb;
    ProgressBar bar;
    Button findBtn, dlBtn, stopBtn;
    ScrollView mainScroll;
    Engine.Series series;
    volatile boolean stop, busy;
    SharedPreferences prefs;
    StringBuilder logText = new StringBuilder();

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    void pressify(final View v) {
        v.setOnTouchListener((x, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start(); break;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    x.animate().scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(new OvershootInterpolator(3f)).start(); break;
            }
            return false;
        });
    }

    Button pill(String label, boolean filled) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14.5f);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(18), dp(11), dp(18), dp(11));
        b.setStateListAnimator(null);
        b.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(30));
        if (filled) g.setColor(RED); else { g.setColor(Color.TRANSPARENT); g.setStroke(dp(1.5f), RED); }
        b.setBackground(g);
        pressify(b);
        return b;
    }

    TextView text(String s, int color, float size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(size);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Color.rgb(110, 110, 110));
        e.setTextColor(Color.WHITE);
        e.setTextSize(14.5f);
        e.setSingleLine(true);
        e.setPadding(dp(16), dp(12), dp(16), dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(FIELD);
        g.setCornerRadius(dp(24));
        e.setBackground(g);
        return e;
    }

    CheckBox check(String s, boolean on) {
        CheckBox c = new CheckBox(this);
        c.setText(s);
        c.setTextColor(Color.WHITE);
        c.setTextSize(14f);
        c.setChecked(on);
        c.setButtonTintList(ColorStateList.valueOf(RED));
        return c;
    }

    LinearLayout.LayoutParams lp(int w, int h, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(top);
        return p;
    }

    // ---------------- UI ----------------

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        CookieHandler.setDefault(new CookieManager());
        prefs = getSharedPreferences("mig", MODE_PRIVATE);
        mainScroll = new ScrollView(this);
        mainScroll.setBackgroundColor(BG);
        mainScroll.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        mainScroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(20));
        mainScroll.addView(root, new ScrollView.LayoutParams(-1, -2));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = text("M Image Grabber", Color.WHITE, 26, true);
        TextView t2 = text("Save the page images of a link, in order", RED, 13.5f, false);
        head.addView(t1);
        head.addView(t2);
        root.addView(head);

        linkBox = field("Paste a link, or share one from your browser");
        linkBox.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        root.addView(linkBox, lp(-1, -2, 20));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button paste = pill("Paste", false);
        Button open = pill("Open saved page", false);
        findBtn = pill("Find chapters", true);
        row.addView(paste, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lo = new LinearLayout.LayoutParams(0, -2, 1.6f);
        lo.leftMargin = dp(8);
        row.addView(open, lo);
        root.addView(row, lp(-1, -2, 10));
        root.addView(findBtn, lp(-1, -2, 10));

        statusTv = text("", DIM, 13, false);
        root.addView(statusTv, lp(-1, -2, 12));

        chapterBox = new LinearLayout(this);
        chapterBox.setOrientation(LinearLayout.VERTICAL);
        chapterBox.setVisibility(View.GONE);
        seriesTv = text("", Color.WHITE, 17, true);
        chapterBox.addView(seriesTv);
        ScrollView ls = new ScrollView(this);
        GradientDrawable lg = new GradientDrawable();
        lg.setColor(FIELD);
        lg.setCornerRadius(dp(18));
        ls.setBackground(lg);
        ls.setNestedScrollingEnabled(true);
        listTv = text("", Color.rgb(220, 220, 220), 12.5f, false);
        listTv.setPadding(dp(14), dp(10), dp(14), dp(10));
        ls.addView(listTv);
        ls.setOnTouchListener((v, e) -> { v.getParent().requestDisallowInterceptTouchEvent(true); return false; });
        chapterBox.addView(ls, lp(-1, dp(190), 8));

        LinearLayout rg = new LinearLayout(this);
        rg.setOrientation(LinearLayout.HORIZONTAL);
        rg.setGravity(Gravity.CENTER_VERTICAL);
        rg.addView(text("From", DIM, 13, false));
        fromBox = field("1");
        fromBox.setInputType(InputType.TYPE_CLASS_NUMBER);
        fromBox.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, -2, 1);
        fp.leftMargin = dp(8); fp.rightMargin = dp(14);
        rg.addView(fromBox, fp);
        rg.addView(text("To", DIM, 13, false));
        toBox = field("1");
        toBox.setInputType(InputType.TYPE_CLASS_NUMBER);
        toBox.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
        tp.leftMargin = dp(8);
        rg.addView(toBox, tp);
        chapterBox.addView(rg, lp(-1, -2, 12));
        chapterBox.addView(text("Numbers are positions in the list above", DIM, 11.5f, false), lp(-2, -2, 4));

        pdfCb = check("Also make a PDF per chapter", false);
        skipCb = check("Skip chapters already downloaded", true);
        looseCb = check("Keep images from all folders (if pages are missing)", false);
        chapterBox.addView(pdfCb, lp(-2, -2, 8));
        chapterBox.addView(skipCb, lp(-2, -2, 0));
        chapterBox.addView(looseCb, lp(-2, -2, 0));

        LinearLayout row2 = new LinearLayout(this);
        dlBtn = pill("Download", true);
        stopBtn = pill("Stop", false);
        row2.addView(dlBtn, new LinearLayout.LayoutParams(0, -2, 2));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -2, 1);
        sp.leftMargin = dp(8);
        row2.addView(stopBtn, sp);
        chapterBox.addView(row2, lp(-1, -2, 12));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(ColorStateList.valueOf(RED));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(Color.rgb(50, 50, 50)));
        bar.setMax(1000);
        chapterBox.addView(bar, lp(-1, dp(8), 14));
        logTv = text("", Color.rgb(200, 200, 200), 12, false);
        chapterBox.addView(logTv, lp(-1, -2, 8));
        root.addView(chapterBox, lp(-1, -2, 16));

        LinearLayout opt = new LinearLayout(this);
        opt.setOrientation(LinearLayout.HORIZONTAL);
        opt.setGravity(Gravity.CENTER_VERTICAL);
        opt.addView(text("MangaDex language", DIM, 12, false));
        langBox = field("en");
        langBox.setText("en");
        langBox.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(80), -2);
        gp.leftMargin = dp(10);
        opt.addView(langBox, gp);
        root.addView(opt, lp(-1, -2, 20));
        TextView note = text("Saved to Pictures/M Image Grabber/<name>/<chapter>. Locked or paid content and sites with bot checks are skipped. Keep this screen open while it downloads.", DIM, 11.5f, false);
        root.addView(note, lp(-1, -2, 10));

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView credit = text("Designed by Mohamed Ibrahim © 2027", DIM, 12, false);
        credit.setGravity(Gravity.CENTER);
        root.addView(credit, lp(-1, -2, 24));

        setContentView(mainScroll);

        paste.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence s = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (s != null) linkBox.setText(extractUrl(s.toString()));
            }
        });
        open.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/html", "application/xhtml+xml", "text/plain"});
            startActivityForResult(i, 7);
        });
        findBtn.setOnClickListener(v -> find(linkBox.getText().toString(), null));
        dlBtn.setOnClickListener(v -> startDownload());
        stopBtn.setOnClickListener(v -> { stop = true; status("Stopping..."); });

        handleIntent(getIntent());
        ui.postDelayed(this::doCheck, 1500);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handleIntent(i);
    }

    static String extractUrl(String s) {
        Matcher m = Pattern.compile("https?://[^\\s\"'<>]+").matcher(s);
        return m.find() ? m.group() : s.trim();
    }

    void handleIntent(Intent i) {
        if (i != null && Intent.ACTION_SEND.equals(i.getAction())) {
            String s = i.getStringExtra(Intent.EXTRA_TEXT);
            if (s != null && !busy) {
                String u = extractUrl(s);
                linkBox.setText(u);
                find(u, null);
            }
            i.setAction(Intent.ACTION_MAIN);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 7 && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                File f = new File(getCacheDir(), "saved.html");
                InputStream in = getContentResolver().openInputStream(data.getData());
                FileOutputStream o = new FileOutputStream(f);
                byte[] buf = new byte[16384];
                int r;
                while ((r = in.read(buf)) != -1) o.write(buf, 0, r);
                o.close();
                in.close();
                find(null, f);
            } catch (Exception e) { status("Could not open that file: " + e.getMessage()); }
        }
    }

    void status(String s) { ui.post(() -> statusTv.setText(s)); }

    void log(String s) {
        logText.append(s).append("\n");
        if (logText.length() > 6000) logText.delete(0, logText.length() - 5000);
        final String t = logText.toString();
        ui.post(() -> logTv.setText(t));
    }

    // ---------------- find chapters ----------------

    void find(final String link, final File local) {
        if (busy) return;
        if (local == null && (link == null || link.trim().isEmpty())) { status("Paste a link first."); return; }
        busy = true;
        status("Looking for chapters...");
        final String lang = langBox.getText().toString();
        new Thread(() -> {
            try {
                Engine.Series s = local != null ? Engine.loadLocal(local) : Engine.loadSeries(extractUrl(link), lang);
                series = s;
                final StringBuilder sb = new StringBuilder();
                for (int i = 0; i < s.chapters.size(); i++) {
                    Engine.Chapter c = s.chapters.get(i);
                    String name = c.title == null || c.title.isEmpty() ? Engine.chapterFolderName(c, i + 1) : c.title;
                    sb.append(i + 1).append(".  ").append(name).append("\n");
                }
                final int n = s.chapters.size();
                ui.post(() -> {
                    seriesTv.setText(s.name + "  (" + n + (n == 1 ? " page set" : " chapters") + ")");
                    listTv.setText(sb.toString());
                    fromBox.setText("1");
                    toBox.setText(String.valueOf(n));
                    chapterBox.setVisibility(View.VISIBLE);
                    statusTv.setText(n == 1 ? "Found one page set. Press Download." : "Pick the range and press Download.");
                    bar.setProgress(0);
                    logText.setLength(0);
                    logTv.setText("");
                });
            } catch (Engine.Protected e) {
                status("This site shows a bot check, so the app cannot open it directly. Open the page in your browser, save it (Download page / Save as HTML), then use \"Open saved page\".");
            } catch (Exception e) {
                status("Could not load: " + e.getMessage());
            } finally { busy = false; }
        }, "find").start();
    }

    // ---------------- download ----------------

    void startDownload() {
        if (busy) return;
        if (series == null) { status("Find chapters first."); return; }
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 3);
            status("Allow storage access, then press Download again.");
            return;
        }
        int n = series.chapters.size(), from = 1, to = n;
        try { from = Integer.parseInt(fromBox.getText().toString().trim()); } catch (Exception ignored) {}
        try { to = Integer.parseInt(toBox.getText().toString().trim()); } catch (Exception ignored) {}
        from = Math.max(1, Math.min(from, n));
        to = Math.max(from, Math.min(to, n));
        final int f = from, t = to;
        final boolean pdf = pdfCb.isChecked(), skip = skipCb.isChecked();
        Engine.loose = looseCb.isChecked();
        busy = true;
        stop = false;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        logText.setLength(0);
        final Engine.Series s = series;
        new Thread(() -> {
            int ok = 0, skipped = 0, locked = 0, failedCh = 0;
            String folder = Engine.sanitize(s.name);
            if (folder.isEmpty()) folder = "Gallery";
            try {
                for (int i = f - 1; i < t; i++) {
                    if (stop) break;
                    final Engine.Chapter c = s.chapters.get(i);
                    final String cf = Engine.chapterFolderName(c, i + 1);
                    final String key = s.url + "|" + (c.id != null ? c.id : c.url);
                    final int step = i - (f - 1), total = t - f + 1;
                    if (skip && prefs.getStringSet("done", new HashSet<>()).contains(key)) { skipped++; log(cf + ": already downloaded, skipped"); continue; }
                    status("Chapter " + (step + 1) + " of " + total + ": " + cf);
                    File work = new File(getCacheDir(), "work");
                    deleteDir(work);
                    try {
                        List<String> urls = Engine.chapterImages(s, c);
                        List<Engine.Page> pages = Engine.downloadChapter(urls, s.url, work, () -> stop, (d, tot) -> {
                            final int pr = (int) (1000.0 * (step + (double) d / tot) / total);
                            ui.post(() -> bar.setProgress(pr));
                        });
                        int k = 0;
                        boolean saved = true;
                        for (Engine.Page p : pages) {
                            k++;
                            if (!saveImage(folder, cf, String.format(Locale.US, "%03d", k) + "." + p.ext, p)) saved = false;
                        }
                        if (pdf) {
                            File pf = new File(work, "out.pdf");
                            if (Engine.makePdf(pages, pf)) savePdf(folder, cf + ".pdf", pf);
                        }
                        if (saved) {
                            Set<String> d = new HashSet<>(prefs.getStringSet("done", new HashSet<>()));
                            d.add(key);
                            prefs.edit().putStringSet("done", d).apply();
                            ok++;
                            log(cf + ": " + pages.size() + " pages saved" + (pages.size() < urls.size() ? " (" + (urls.size() - pages.size()) + " filtered or failed)" : ""));
                        } else { failedCh++; log(cf + ": could not save some files"); }
                    } catch (Engine.Locked e) {
                        locked++; log(cf + ": locked, skipped");
                    } catch (Engine.Protected e) {
                        log(cf + ": blocked by the site's bot check. Stopped.");
                        failedCh++;
                        break;
                    } catch (Exception e) {
                        if (stop) break;
                        failedCh++; log(cf + ": failed (" + e.getMessage() + ")");
                    }
                    try { Thread.sleep(400); } catch (Exception ignored) {}
                }
            } finally {
                deleteDir(new File(getCacheDir(), "work"));
                final String sum = (stop ? "Stopped. " : "Done. ") + ok + " saved, " + skipped + " already had, " + locked + " locked, " + failedCh + " failed.\nFolder: Pictures/M Image Grabber/" + folder;
                busy = false;
                ui.post(() -> {
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    statusTv.setText(sum);
                    bar.setProgress(stop ? bar.getProgress() : 1000);
                });
                log(sum);
            }
        }, "download").start();
    }

    static void deleteDir(File d) {
        File[] fs = d.listFiles();
        if (fs != null) for (File x : fs) x.delete();
        d.delete();
    }

    boolean saveImage(String series, String chapter, String name, Engine.Page p) {
        try {
            String mime = "image/" + (p.ext.equals("jpg") ? "jpeg" : p.ext);
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/M Image Grabber/" + series + "/" + chapter);
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (u == null) return false;
                copyTo(p.file, getContentResolver().openOutputStream(u));
                ContentValues v2 = new ContentValues();
                v2.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(u, v2, null, null);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "M Image Grabber/" + series + "/" + chapter);
                dir.mkdirs();
                File out = new File(dir, name);
                copyTo(p.file, new FileOutputStream(out));
                android.media.MediaScannerConnection.scanFile(this, new String[]{out.getAbsolutePath()}, null, null);
            }
            return true;
        } catch (Exception e) { return false; }
    }

    boolean savePdf(String series, String name, File pf) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Documents/M Image Grabber/" + series);
                Uri u = getContentResolver().insert(MediaStore.Files.getContentUri("external"), v);
                if (u == null) return false;
                copyTo(pf, getContentResolver().openOutputStream(u));
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "M Image Grabber/" + series);
                dir.mkdirs();
                copyTo(pf, new FileOutputStream(new File(dir, name)));
            }
            return true;
        } catch (Exception e) { return false; }
    }

    static void copyTo(File src, OutputStream out) throws Exception {
        FileInputStream in = new FileInputStream(src);
        byte[] buf = new byte[32768];
        int r;
        while ((r = in.read(buf)) != -1) out.write(buf, 0, r);
        in.close();
        out.close();
    }

    // ---------------- update check ----------------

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
                c.setRequestProperty("User-Agent", "mimagegrabber");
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
                        if (!tag.startsWith(TAG_PREFIX) || j.optBoolean("draft")) continue;
                        String ver = tag.substring(TAG_PREFIX.length());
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
                if (fLatest != null && newer(fLatest, VERSION) && fApk != null && !isFinishing()) {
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
                File f = new File(getCacheDir(), "update.apk");
                HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(10000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "mimagegrabber");
                if (c.getResponseCode() == 200) {
                    InputStream in = c.getInputStream();
                    FileOutputStream out = new FileOutputStream(f);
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
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.mimagegrabber.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("Could not open the installer: " + e.getMessage()).setPositiveButton("OK", null).show();
                }
            });
        }, "download-update").start();
    }
}
