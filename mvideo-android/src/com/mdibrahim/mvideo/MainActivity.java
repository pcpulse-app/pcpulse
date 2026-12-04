package com.mdibrahim.mvideo;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.schabi.newpipe.extractor.NewPipe;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    static final String VERSION = "1.0.12";
    static final int RED = Color.rgb(230, 57, 70);
    static final int BG = Color.BLACK;
    static final int CARD = Color.rgb(20, 20, 20);
    static final int DIM = Color.rgb(154, 154, 154);
    static final int GREEN = Color.rgb(57, 211, 83);
    static final String FOLDER = "M Tube";

    final Handler ui = new Handler(Looper.getMainLooper());
    EditText linkBox;
    LinearLayout resultCard, optionsBox;
    TextView titleView, metaView, statusView;
    ProgressBar bar;
    Button checkBtn, downloadBtn, stopBtn;
    Media media;
    int selected = 0;
    volatile boolean cancelFlag = false;
    volatile boolean busy = false;
    Button updBtn;
    volatile boolean updateBusy = false;
    volatile boolean updateReady = false;
    boolean updatePromptShown = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Sites.APP = getApplicationContext();
        try { NewPipe.init(new NpDownloader()); } catch (Exception ignored) {}
        buildUI();
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handleIntent(i);
    }

    void handleIntent(Intent i) {
        if (i == null) return;
        if (Intent.ACTION_SEND.equals(i.getAction())) {
            String t = i.getStringExtra(Intent.EXTRA_TEXT);
            String url = firstUrl(t);
            if (url != null) {
                linkBox.setText(url);
                check();
            }
        }
    }

    static String firstUrl(String s) {
        if (s == null) return null;
        int i = s.indexOf("http");
        if (i < 0) return null;
        int j = i;
        while (j < s.length() && !Character.isWhitespace(s.charAt(j))) j++;
        return s.substring(i, j);
    }

    // ---------------- look ----------------

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    GradientDrawable cardBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), Color.rgb(38, 38, 38));
        return g;
    }

    Button actionButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setColor(RED);
        g.setCornerRadius(dp(20));
        b.setBackground(g);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(14), dp(6), dp(14), dp(6));
        return b;
    }

    Button ghostButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(DIM);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.TRANSPARENT);
        g.setCornerRadius(dp(20));
        g.setStroke(dp(1), Color.rgb(60, 60, 60));
        b.setBackground(g);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(14), dp(6), dp(14), dp(6));
        return b;
    }

    void buildUI() {
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(14));
        android.widget.ImageView logo = new android.widget.ImageView(this);
        logo.setImageResource(R.drawable.logo);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(34), dp(34));
        llp.setMargins(0, 0, dp(10), 0);
        header.addView(logo, llp);

        TextView title = new TextView(this);
        title.setText("M Tube");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        updBtn = ghostButton("Updates");
        updBtn.setOnClickListener(v -> onUpdatesTapped());
        header.addView(updBtn);
        root.addView(header);

        View sep = new View(this);
        sep.setBackgroundColor(Color.rgb(38, 38, 38));
        root.addView(sep, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(12), dp(16), dp(24));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // link card
        LinearLayout linkCard = new LinearLayout(this);
        linkCard.setOrientation(LinearLayout.VERTICAL);
        linkCard.setBackground(cardBg());
        linkCard.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, dp(12));
        body.addView(linkCard, clp);

        linkBox = new EditText(this);
        linkBox.setHint("Paste a video link...");
        linkBox.setHintTextColor(DIM);
        linkBox.setTextColor(Color.WHITE);
        linkBox.setBackgroundColor(Color.TRANSPARENT);
        linkBox.setMinLines(2);
        linkBox.setTextSize(14);
        linkBox.setGravity(Gravity.TOP | Gravity.START);
        linkCard.addView(linkBox);

        LinearLayout linkRow = new LinearLayout(this);
        linkRow.setOrientation(LinearLayout.HORIZONTAL);
        linkRow.setGravity(Gravity.END);
        Button paste = ghostButton("Paste");
        paste.setOnClickListener(v -> pasteLink());
        Button clear = ghostButton("Clear");
        clear.setOnClickListener(v -> clearLink());
        checkBtn = actionButton("Check link");
        checkBtn.setOnClickListener(v -> check());
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp1.setMargins(dp(8), dp(8), 0, 0);
        linkRow.addView(paste, lp1);
        linkRow.addView(clear, lp1);
        linkRow.addView(checkBtn, lp1);
        linkCard.addView(linkRow);

        // result card
        resultCard = new LinearLayout(this);
        resultCard.setOrientation(LinearLayout.VERTICAL);
        resultCard.setBackground(cardBg());
        resultCard.setPadding(dp(12), dp(12), dp(12), dp(12));
        resultCard.setVisibility(View.GONE);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, 0, 0, dp(12));
        body.addView(resultCard, rlp);

        titleView = new TextView(this);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(15);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        resultCard.addView(titleView);

        metaView = new TextView(this);
        metaView.setTextColor(DIM);
        metaView.setTextSize(12);
        metaView.setPadding(0, dp(4), 0, dp(10));
        resultCard.addView(metaView);

        optionsBox = new LinearLayout(this);
        optionsBox.setOrientation(LinearLayout.VERTICAL);
        resultCard.addView(optionsBox);

        downloadBtn = actionButton("Download");
        downloadBtn.setOnClickListener(v -> download());
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMargins(0, dp(10), 0, 0);
        resultCard.addView(downloadBtn, dlp);

        stopBtn = ghostButton("Stop");
        stopBtn.setOnClickListener(v -> {
            cancelFlag = true;
            status("Stopping…");
        });
        stopBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(dp(8), dp(10), 0, 0);
        resultCard.addView(stopBtn, slp);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setVisibility(View.GONE);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        blp.setMargins(0, dp(10), 0, 0);
        resultCard.addView(bar, blp);

        statusView = new TextView(this);
        statusView.setTextColor(DIM);
        statusView.setTextSize(12);
        statusView.setPadding(0, dp(8), 0, 0);
        resultCard.addView(statusView);

        TextView hint = new TextView(this);
        hint.setText("Saves to Movies/" + FOLDER + ". YouTube, TikTok, Facebook and X.");
        hint.setTextColor(DIM);
        hint.setTextSize(12);
        hint.setPadding(0, 0, 0, 0);
        body.addView(hint);

        TextView credit = new TextView(this);
        credit.setText("Designed by Mohamed Ibrahim © 2027");
        credit.setTextColor(DIM);
        credit.setTextSize(11);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(28), 0, 0);
        body.addView(credit);

        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        setContentView(root);

        // every launch: look for a newer version, fetch it in the background, then offer one tap
        ui.postDelayed(this::autoCheckUpdate, 900);
    }

    // ---------------- actions ----------------

    void pasteLink() {
        android.content.ClipboardManager cm =
                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null
                && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence t = cm.getPrimaryClip().getItemAt(0).getText();
            if (t != null) linkBox.setText(t.toString().trim());
        }
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    void status(String s) { statusView.setText(s); }

    /** Wipes the link and everything shown for it, so the next link can be pasted straight away. */
    void clearLink() {
        if (busy) return;
        linkBox.setText("");
        media = null;
        selected = 0;
        resultCard.setVisibility(View.GONE);
        optionsBox.removeAllViews();
        titleView.setText("");
        metaView.setText("");
        bar.setVisibility(View.GONE);
        stopBtn.setVisibility(View.GONE);
        downloadBtn.setVisibility(View.GONE);
        status("");
        linkBox.requestFocus();
    }

    void check() {
        if (busy) return;
        final String url = linkBox.getText().toString().trim();
        if (url.isEmpty()) { toast("Paste a link first"); return; }
        busy = true;
        resultCard.setVisibility(View.VISIBLE);
        titleView.setText("Checking…");
        metaView.setText("");
        optionsBox.removeAllViews();
        bar.setVisibility(View.GONE);
        status("");
        stopBtn.setVisibility(View.GONE);
        new Thread(() -> {
            try {
                final Media m = Sites.resolve(url);
                m.link = url;
                ui.post(() -> {
                    busy = false;
                    media = m;
                    selected = 0;
                    showResult();
                });
            } catch (final Exception e) {
                ui.post(() -> {
                    busy = false;
                    media = null;
                    titleView.setText("Could not read that link");
                    metaView.setText(msg(e));
                    optionsBox.removeAllViews();
                    downloadBtn.setVisibility(View.GONE);
                });
            }
        }, "check").start();
    }

    static String msg(Exception e) {
        String s = e.getMessage();
        if (s == null || s.isEmpty()) s = e.getClass().getSimpleName();
        if (s.length() > 500) s = s.substring(0, 500) + "…";
        return s;
    }

    void showResult() {
        downloadBtn.setVisibility(View.VISIBLE);
        titleView.setText(media.title);
        StringBuilder sb = new StringBuilder();
        if (!media.site.isEmpty()) sb.append(media.site);
        if (!media.author.isEmpty()) sb.append(" · ").append(media.author);
        if (media.durationSec > 0) sb.append(" · ").append(Net.dur(media.durationSec));
        metaView.setText(sb.toString());
        optionsBox.removeAllViews();
        for (int i = 0; i < media.options.size(); i++) {
            final int idx = i;
            Media.Option o = media.options.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(optionBg(i == selected));
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setTag("opt" + i);

            TextView label = new TextView(this);
            label.setText(o.label);
            label.setTextColor(Color.WHITE);
            label.setTextSize(14);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

            TextView note = new TextView(this);
            note.setText(o.note);
            note.setTextColor(DIM);
            note.setTextSize(12);
            row.addView(note);

            row.setOnClickListener(v -> {
                selected = idx;
                for (int k = 0; k < optionsBox.getChildCount(); k++) {
                    View child = optionsBox.getChildAt(k);
                    child.setBackground(optionBg(k == selected));
                }
            });
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            olp.setMargins(0, 0, 0, dp(6));
            optionsBox.addView(row, olp);
        }
    }

    GradientDrawable optionBg(boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? Color.rgb(38, 20, 22) : Color.rgb(14, 14, 14));
        g.setCornerRadius(dp(10));
        g.setStroke(dp(on ? 2 : 1), on ? RED : Color.rgb(44, 44, 44));
        return g;
    }

    long lastUiAt = 0, lastMoveAt = 0, lastDone = -1;
    final Runnable watchdog = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            long now = System.currentTimeMillis();
            if (lastMoveAt > 0 && now - lastMoveAt > 5000 && !cancelFlag) {
                status(Net.human(Math.max(lastDone, 0)) + " - no data for " + ((now - lastMoveAt) / 1000)
                        + " s\nStuck: " + Fetcher.phase + " (" + ((now - Fetcher.phaseAt) / 1000) + " s)\n"
                        + Fetcher.route);
            }
            ui.postDelayed(this, 2000);
        }
    };

    void progress(long done, long total) {
        long now = System.currentTimeMillis();
        if (done != lastDone) { lastDone = done; lastMoveAt = now; }
        if (now - lastUiAt < 200 && done < total) return;   // at most five screen updates a second
        lastUiAt = now;
        if (total > 0) {
            bar.setIndeterminate(false);
            bar.setProgress((int) (1000L * done / total));
            status(Net.human(done) + " of " + Net.human(total));
        } else {
            bar.setIndeterminate(true);
            status(Net.human(done));
        }
    }

    void download() {
        if (busy || media == null || media.options.isEmpty()) return;
        if (Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 7);
            return;
        }
        final Media.Option o = media.options.get(Math.min(selected, media.options.size() - 1));
        final String base = safeName(media.title);
        busy = true;
        cancelFlag = false;
        lastDone = -1; lastMoveAt = System.currentTimeMillis(); lastUiAt = 0;
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ui.postDelayed(watchdog, 2000);
        downloadBtn.setVisibility(View.GONE);
        stopBtn.setVisibility(View.VISIBLE);
        bar.setVisibility(View.VISIBLE);
        bar.setIndeterminate(false);
        bar.setProgress(0);
        status("Starting…");

        new Thread(() -> {
            File dir = new File(getCacheDir(), "dl");
            dir.mkdirs();
            File tmpV = new File(dir, base + ".v");
            File tmpA = new File(dir, base + ".a");
            File tmpOut = new File(dir, base + ".mp4");
            try {
                ui.post(() -> status("Downloading the video…"));
                fetchLeg(tmpV, o, true);
                File ready = tmpV;
                if (o.audioUrl != null) {
                    ui.post(() -> { bar.setProgress(0); status("Downloading the sound…"); });
                    fetchLeg(tmpA, o, false);
                    ui.post(() -> { bar.setIndeterminate(true); status("Merging sound and video…"); });
                    Muxer.merge(tmpV, tmpA, tmpOut);
                    ready = tmpOut;
                }
                ui.post(() -> status("Saving…"));
                saveToGallery(ready, base);
                ui.post(() -> {
                    busy = false;
                    stopBtn.setVisibility(View.GONE);
                    downloadBtn.setVisibility(View.VISIBLE);
                    bar.setIndeterminate(false);
                    bar.setProgress(1000);
                    status("Saved to Movies/" + FOLDER);
                    toast("Saved ✓");
                });
            } catch (Fetcher.Cancelled c) {
                ui.post(() -> {
                    busy = false;
                    stopBtn.setVisibility(View.GONE);
                    downloadBtn.setVisibility(View.VISIBLE);
                    bar.setVisibility(View.GONE);
                    status("Cancelled");
                });
            } catch (final Exception e) {
                ui.post(() -> {
                    busy = false;
                    stopBtn.setVisibility(View.GONE);
                    downloadBtn.setVisibility(View.VISIBLE);
                    bar.setVisibility(View.GONE);
                    status("Failed: " + msg(e));
                });
            } finally {
                ui.post(() -> getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
                //noinspection ResultOfMethodCallIgnored
                tmpV.delete();
                tmpA.delete();
                tmpOut.delete();
            }
        }, "download").start();
    }

    /** One stream of a download. A dropped transfer resumes inside Fetcher; if the link itself has
     *  gone stale, ask the site for a fresh one and try that once before giving up. */
    void fetchLeg(File dest, Media.Option o, boolean video) throws IOException {
        String stage = video ? "video track" : "sound track";
        Fetcher.say = msg -> ui.post(() -> status(msg));
        try {
            fetchLegOnce(dest, o, video);
        } catch (Fetcher.Cancelled c) {
            throw c;
        } catch (IOException e) {
            throw new IOException(stage + " - " + e.getMessage(), e);
        }
    }

    void fetchLegOnce(File dest, Media.Option o, boolean video) throws IOException {
        String url = video ? o.videoUrl : o.audioUrl;
        try {
            Fetcher.download(dest, url, Net.downloadHeaders(o, url),
                    (d, t) -> ui.post(() -> progress(d, t)), () -> cancelFlag);
        } catch (Fetcher.Cancelled c) {
            throw c;
        } catch (IOException first) {
            Media fresh = null;
            if (media != null && media.link != null && !media.link.isEmpty()) {
                ui.post(() -> status("Connection dropped. Asking the site again…"));
                try { fresh = Sites.resolve(media.link); } catch (Exception ignored) {}
            }
            Media.Option match = null;
            for (int i = 0; fresh != null && i < fresh.options.size(); i++) {
                Media.Option x = fresh.options.get(i);
                if (x.label.equals(o.label) && (x.audioUrl != null) == (o.audioUrl != null)) match = x;
            }
            if (match == null) throw first;
            if (video) { o.videoUrl = match.videoUrl; } else { o.audioUrl = match.audioUrl; }
            o.agent = match.agent;
            o.referer = match.referer;
            String fresh2 = video ? o.videoUrl : o.audioUrl;
            ui.post(() -> status("Trying again with a fresh link…"));
            Fetcher.download(dest, fresh2, Net.downloadHeaders(o, fresh2),
                    (d, t) -> ui.post(() -> progress(d, t)), () -> cancelFlag);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code == 7) {
            if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) download();
            else toast("Storage permission is needed to save the video");
        }
    }

    static String safeName(String title) {
        if (title == null || title.trim().isEmpty()) return "video";
        String s = title.replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]", " ").replaceAll("\\s+", " ").trim();
        if (s.length() > 60) s = s.substring(0, 60).trim();
        return s.isEmpty() ? "video" : s;
    }

    void saveToGallery(File src, String base) throws Exception {
        String name = base + ".mp4";
        ContentResolver cr = getContentResolver();
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Video.Media.DISPLAY_NAME, name);
            v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            v.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/" + FOLDER);
            v.put(MediaStore.Video.Media.IS_PENDING, 1);
            Uri uri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new Exception("Could not create the file in Movies.");
            try {
                OutputStream out = cr.openOutputStream(uri);
                copy(src, out);
                ContentValues done = new ContentValues();
                done.put(MediaStore.Video.Media.IS_PENDING, 0);
                cr.update(uri, done, null, null);
            } catch (Exception e) {
                cr.delete(uri, null, null);
                throw e;
            }
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), FOLDER);
            if (!dir.exists() && !dir.mkdirs()) throw new Exception("Could not create the Movies folder.");
            File out = new File(dir, name);
            FileOutputStream fos = new FileOutputStream(out);
            copy(src, fos);
            MediaScannerConnection.scanFile(this, new String[]{out.getAbsolutePath()}, new String[]{"video/mp4"}, null);
        }
    }

    static void copy(File src, OutputStream out) throws Exception {
        InputStream in = new java.io.FileInputStream(src);
        try {
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) != -1) out.write(buf, 0, r);
        } finally {
            try { in.close(); } catch (Exception ignored) {}
            try { out.close(); } catch (Exception ignored) {}
        }
    }

    // ---------------- update ----------------

    // ---------------- updates ----------------

    File updateFile() { return new File(getCacheDir(), "update.apk"); }

    int apkVersionCode(File f) {
        try {
            android.content.pm.PackageInfo pi =
                    getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), 0);
            if (pi == null || !getPackageName().equals(pi.packageName)) return -1;
            return Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) {
            return -1;
        }
    }

    String apkVersionName(File f) {
        try {
            android.content.pm.PackageInfo pi =
                    getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), 0);
            return pi == null || pi.versionName == null ? "" : pi.versionName;
        } catch (Exception e) {
            return "";
        }
    }

    int myVersionCode() {
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    /** The header pill doubles as the update button: it shows progress, then says what to tap. */
    void setPill(String text, boolean accent) {
        if (updBtn == null) return;
        updBtn.setText(text);
        updBtn.setTextColor(accent ? Color.WHITE : DIM);
        GradientDrawable g = new GradientDrawable();
        g.setColor(accent ? RED : Color.TRANSPARENT);
        g.setCornerRadius(dp(20));
        g.setStroke(dp(1), accent ? RED : Color.rgb(60, 60, 60));
        updBtn.setBackground(g);
    }

    /** Runs on every launch: look for a newer release, download it, then offer one tap to install. */
    void autoCheckUpdate() {
        if (updateBusy) return;
        File f = updateFile();
        if (f.exists() && f.length() > 10000 && apkVersionCode(f) > myVersionCode()) {
            showInstallReady(apkVersionName(f).isEmpty() ? "a new version" : apkVersionName(f));
            return;
        }
        if (f.exists()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
        updateBusy = true;
        new Thread(() -> {
            Updater.Rel rel = null;
            try {
                rel = Updater.latest();
            } catch (Exception ignored) {}
            final Updater.Rel r = rel;
            ui.post(() -> {
                updateBusy = false;
                if (r != null && Updater.newer(r.version, VERSION)) startAutoDownload(r);
            });
        }, "update-check").start();
    }

    void startAutoDownload(final Updater.Rel rel) {
        if (updateBusy) return;
        updateBusy = true;
        updateReady = false;
        setPill("Update 0%", false);
        new Thread(() -> {
            boolean ok = false;
            try {
                File f = updateFile();
                Fetcher.download(f, rel.apkUrl, null, (done, total) -> {
                    if (total <= 0) return;
                    final int pct = (int) (done * 100 / total);
                    ui.post(() -> setPill("Update " + pct + "%", false));
                }, null);
                ok = f.length() > 10000 && apkVersionCode(f) > myVersionCode();
            } catch (Exception ignored) {}
            final boolean fok = ok;
            ui.post(() -> {
                updateBusy = false;
                if (fok) showInstallReady(rel.version);
                else setPill("Updates", false);
            });
        }, "update-download").start();
    }

    void showInstallReady(String version) {
        updateReady = true;
        setPill("Install update", true);
        if (updatePromptShown) return;
        updatePromptShown = true;
        new AlertDialog.Builder(this)
                .setTitle("Update ready")
                .setMessage("M Tube " + version + " is downloaded. Tap Install, then tap Update on the "
                        + "screen Android shows.")
                .setPositiveButton("Install update", (d, w) -> installUpdate())
                .setNegativeButton("Later", null)
                .show();
    }

    void onUpdatesTapped() {
        if (updateReady) {
            installUpdate();
            return;
        }
        if (updateBusy) {
            toast("The update is still downloading");
            return;
        }
        updateBusy = true;
        setPill("Checking…", false);
        new Thread(() -> {
            Updater.Rel rel = null;
            String err = null;
            try {
                rel = Updater.latest();
            } catch (Exception e) {
                err = msg(e);
            }
            final Updater.Rel r = rel;
            final String fe = err;
            ui.post(() -> {
                updateBusy = false;
                setPill("Updates", false);
                if (fe != null) {
                    toast("Could not reach GitHub. " + fe);
                    return;
                }
                if (r == null) {
                    toast("No release found yet");
                    return;
                }
                if (Updater.newer(r.version, VERSION)) startAutoDownload(r);
                else toast("You are on the newest version (" + VERSION + ")");
            });
        }, "update-check").start();
    }

    void installUpdate() {
        final File f = updateFile();
        if (!f.exists() || f.length() < 10000) {
            toast("The update file is gone, checking again");
            updateReady = false;
            setPill("Updates", false);
            autoCheckUpdate();
            return;
        }
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            toast("Allow \"Install unknown apps\" for M Tube, then come back");
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        try {
            installWithSession(f);
        } catch (Throwable t) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(Uri.parse("content://com.mdibrahim.mvideo.apk/update.apk"),
                        "application/vnd.android.package-archive");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception e) {
                new AlertDialog.Builder(this).setMessage("Could not open the installer: " + msg(e))
                        .setPositiveButton("OK", null).show();
            }
        }
    }

    /**
     * PackageInstaller session. Android 12+ can be asked to skip its own confirmation, but that
     * request needs the INSTALL_PACKAGES permission a normal app does not have, so the session is
     * created again without it when the platform refuses, and the user confirms on the system screen.
     */
    void installWithSession(File apk) throws Exception {
        android.content.pm.PackageInstaller pi = getPackageManager().getPackageInstaller();
        android.content.pm.PackageInstaller.SessionParams p = sessionParams();
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                p.setRequireUserAction(
                        android.content.pm.PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            } catch (Throwable ignored) {}
        }
        int id;
        try {
            id = pi.createSession(p);
        } catch (SecurityException se) {
            id = pi.createSession(sessionParams());
        }
        android.content.pm.PackageInstaller.Session s = pi.openSession(id);
        try {
            try (OutputStream out = s.openWrite("base.apk", 0, apk.length());
                 InputStream in = new java.io.FileInputStream(apk)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
            }
            Intent done = new Intent(this, InstallReceiver.class)
                    .setAction(getPackageName() + ".INSTALL_RESULT");
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent target = PendingIntent.getBroadcast(this, id, done, flags);
            s.commit(target.getIntentSender());
        } finally {
            try { s.close(); } catch (Exception ignored) {}
        }
    }

    android.content.pm.PackageInstaller.SessionParams sessionParams() {
        android.content.pm.PackageInstaller.SessionParams p =
                new android.content.pm.PackageInstaller.SessionParams(
                        android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(getPackageName());
        return p;
    }
}
