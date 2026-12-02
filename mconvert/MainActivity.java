package com.mdibrahim.mconvertmp3;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

import de.sciss.jump3r.lowlevel.LameEncoder;

public class MainActivity extends Activity {
    static final String VERSION = "1.0.0";
    static final int MAX_JOBS = 3;
    static final int RC_PICK = 11;
    static final int RED = Color.rgb(230, 57, 70);
    static final int CARD = Color.rgb(22, 22, 22);
    static final int DIM = Color.rgb(154, 154, 154);
    static final int GREEN = Color.rgb(57, 211, 83);
    static final String OUT_DIR = "Music/M Convert MP3";

    final Handler ui = new Handler(Looper.getMainLooper());
    SharedPreferences prefs;
    LinearLayout jobsBox;
    TextView prompt;
    View pickBtn;
    FrameLayout stage;
    ScrollView jobsScroll;
    final List<Job> jobs = new ArrayList<>();
    int bitrate = 192;

    class Job {
        Uri uri;
        String name = "video";
        volatile int progress;
        volatile String status = "Waiting...";
        volatile boolean done, failed, running;
        Uri outUri;
        TextView nameV, statV;
        ProgressBar bar;
    }

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    // ---------------- UI ----------------

    class Icon extends View {
        int kind; // 0 gear, 1 video file
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Icon(Context c, int kind) { super(c); this.kind = kind; }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), u = w / 48f;
            p.setStyle(Paint.Style.FILL);
            if (kind == 0) {
                p.setColor(Color.WHITE);
                cv.drawCircle(24 * u, 24 * u, 11 * u, p);
                for (int i = 0; i < 8; i++) {
                    cv.save();
                    cv.rotate(i * 45, 24 * u, 24 * u);
                    cv.drawRoundRect(new RectF(20.5f * u, 6 * u, 27.5f * u, 15 * u), 2 * u, 2 * u, p);
                    cv.restore();
                }
                p.setColor(Color.BLACK);
                cv.drawCircle(24 * u, 24 * u, 5 * u, p);
            } else {
                p.setColor(Color.WHITE);
                Path pa = new Path();
                pa.moveTo(15 * u, 9 * u); pa.lineTo(28 * u, 9 * u); pa.lineTo(34 * u, 15 * u); pa.lineTo(34 * u, 39 * u); pa.lineTo(15 * u, 39 * u); pa.close();
                cv.drawPath(pa, p);
                p.setColor(RED);
                cv.drawRoundRect(new RectF(19 * u, 21 * u, 27 * u, 31 * u), 1.5f * u, 1.5f * u, p);
                Path tri = new Path();
                tri.moveTo(27 * u, 24.5f * u); tri.lineTo(31 * u, 22 * u); tri.lineTo(31 * u, 30 * u); tri.lineTo(27 * u, 27.5f * u); tri.close();
                cv.drawPath(tri, p);
            }
        }
    }

    Button pill(String label, boolean filled) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(14), dp(6), dp(14), dp(6));
        b.setTextColor(filled ? Color.WHITE : Color.rgb(200, 200, 200));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(20));
        if (filled) g.setColor(RED); else { g.setColor(Color.TRANSPARENT); g.setStroke(dp(1), Color.rgb(70, 70, 70)); }
        b.setBackground(g);
        return b;
    }

    GradientDrawable cardBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(12));
        return g;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("mconv", MODE_PRIVATE);
        bitrate = prefs.getInt("bitrate", 192);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.rgb(16, 16, 16));
        bar.setPadding(dp(16), dp(14), dp(16), dp(14));
        TextView title = new TextView(this);
        title.setText("M Convert MP3");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Icon gear = new Icon(this, 0);
        gear.setOnClickListener(v -> showSettings());
        bar.addView(gear, new LinearLayout.LayoutParams(dp(28), dp(28)));
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View line = new View(this);
        line.setBackgroundColor(RED);
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));

        prompt = new TextView(this);
        prompt.setText("Choose up to " + MAX_JOBS + " videos to convert to MP3.");
        prompt.setTextColor(DIM);
        prompt.setTextSize(14);
        prompt.setGravity(Gravity.CENTER);
        prompt.setPadding(dp(16), dp(16), dp(16), dp(8));
        root.addView(prompt);

        stage = new FrameLayout(this);
        jobsBox = new LinearLayout(this);
        jobsBox.setOrientation(LinearLayout.VERTICAL);
        jobsBox.setPadding(dp(16), dp(8), dp(16), dp(96));
        jobsScroll = new ScrollView(this);
        jobsScroll.addView(jobsBox);
        stage.addView(jobsScroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout fab = new FrameLayout(this);
        GradientDrawable fg = new GradientDrawable();
        fg.setShape(GradientDrawable.OVAL);
        fg.setColor(RED);
        fab.setBackground(fg);
        fab.setElevation(dp(6));
        Icon vi = new Icon(this, 1);
        fab.addView(vi, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
        fab.setOnClickListener(v -> pick());
        pickBtn = fab;
        stage.addView(fab, new FrameLayout.LayoutParams(dp(88), dp(88), Gravity.CENTER));
        root.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        TextView credit = new TextView(this);
        credit.setText("Designed by Mohamed Ibrahim © 2027\nVersion " + VERSION);
        credit.setTextColor(DIM);
        credit.setTextSize(11);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(8), 0, dp(12));
        root.addView(credit);

        setContentView(root);
        ui.postDelayed(() -> doCheck(false), 2500);
    }

    void placeFab() {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pickBtn.getLayoutParams();
        if (jobs.isEmpty()) { lp.gravity = Gravity.CENTER; lp.bottomMargin = 0; }
        else { lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; lp.bottomMargin = dp(8); }
        pickBtn.setLayoutParams(lp);
    }

    void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.BLACK);
        box.setPadding(dp(22), dp(20), dp(22), dp(10));
        box.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView h1 = label("Output folder");
        box.addView(h1);
        TextView folder = new TextView(this);
        folder.setText("Internal storage / " + OUT_DIR);
        folder.setTextColor(DIM);
        folder.setTextSize(13);
        folder.setPadding(0, dp(4), 0, dp(16));
        box.addView(folder);
        box.addView(label("Quality (bitrate)"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(8), 0, dp(16));
        final int[] opts = {128, 192, 256, 320};
        final List<Button> bs = new ArrayList<>();
        for (int o : opts) {
            Button bt = pill(o + " kbps", o == bitrate);
            bt.setTextSize(12);
            bt.setPadding(dp(10), dp(6), dp(10), dp(6));
            final int val = o;
            bt.setOnClickListener(v -> {
                bitrate = val;
                prefs.edit().putInt("bitrate", val).apply();
                for (int i = 0; i < bs.size(); i++) {
                    Button x = bs.get(i);
                    boolean on = opts[i] == val;
                    GradientDrawable g = new GradientDrawable();
                    g.setCornerRadius(dp(20));
                    if (on) g.setColor(RED); else { g.setColor(Color.TRANSPARENT); g.setStroke(dp(1), Color.rgb(70, 70, 70)); }
                    x.setBackground(g);
                    x.setTextColor(on ? Color.WHITE : Color.rgb(200, 200, 200));
                }
            });
            bs.add(bt);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(6), 0);
            row.addView(bt, lp);
        }
        box.addView(row);
        box.addView(label("Updates"));
        Button upd = pill("Check for updates", false);
        LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ul.setMargins(0, dp(8), 0, dp(12));
        final AlertDialog[] dref = new AlertDialog[1];
        upd.setOnClickListener(v -> { dref[0].dismiss(); doCheck(true); });
        box.addView(upd, ul);
        TextView about = new TextView(this);
        about.setText("Works offline. No ads. Your videos never leave the phone.");
        about.setTextColor(DIM);
        about.setTextSize(12);
        about.setPadding(0, 0, 0, dp(8));
        box.addView(about);
        dref[0] = new AlertDialog.Builder(this).setView(box).setPositiveButton("OK", null).create();
        dref[0].show();
    }

    TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setTextSize(16);
        return t;
    }

    // ---------------- picking ----------------

    void pick() {
        int active = 0;
        for (Job j : jobs) if (!j.done && !j.failed) active++;
        if (active >= MAX_JOBS) {
            Toast.makeText(this, "Wait for the current conversions to finish (max " + MAX_JOBS + " at once).", Toast.LENGTH_LONG).show();
            return;
        }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("video/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, RC_PICK);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != RC_PICK || res != RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
        } else if (data.getData() != null) uris.add(data.getData());
        int active = 0;
        for (Job j : jobs) if (!j.done && !j.failed) active++;
        int room = MAX_JOBS - active;
        if (uris.size() > room) {
            Toast.makeText(this, "Only " + MAX_JOBS + " at once. Converting the first " + room + ".", Toast.LENGTH_LONG).show();
            uris = uris.subList(0, room);
        }
        for (Uri u : uris) addJob(u);
    }

    String displayName(Uri u) {
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {}
        return "video";
    }

    void addJob(Uri u) {
        final Job j = new Job();
        j.uri = u;
        j.name = displayName(u);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(cardBg());
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        j.nameV = new TextView(this);
        j.nameV.setText(j.name);
        j.nameV.setTextColor(Color.WHITE);
        j.nameV.setTextSize(14);
        j.nameV.setSingleLine(true);
        j.nameV.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        card.addView(j.nameV);
        j.bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        j.bar.setMax(100);
        j.bar.getProgressDrawable().setColorFilter(RED, android.graphics.PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        bl.setMargins(0, dp(10), 0, dp(6));
        card.addView(j.bar, bl);
        j.statV = new TextView(this);
        j.statV.setText(j.status);
        j.statV.setTextColor(DIM);
        j.statV.setTextSize(12);
        card.addView(j.statV);
        card.setOnClickListener(v -> {
            if (j.done && j.outUri != null) {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(j.outUri, "audio/mpeg");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(i);
                } catch (Exception e) { Toast.makeText(this, "No app found to play it. It is in " + OUT_DIR, Toast.LENGTH_LONG).show(); }
            }
        });
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.setMargins(0, 0, 0, dp(10));
        jobsBox.addView(card, 0, cl);
        jobs.add(j);
        placeFab();
        prompt.setText("Converting... tap a finished file to play it.");
        final int br = bitrate;
        new Thread(() -> runJob(j, br), "conv").start();
    }

    void update(final Job j) {
        ui.post(() -> {
            j.bar.setProgress(j.progress);
            j.statV.setText(j.status);
            j.statV.setTextColor(j.failed ? RED : (j.done ? GREEN : DIM));
        });
    }

    // ---------------- conversion ----------------

    void runJob(Job j, int kbps) {
        j.running = true;
        MediaExtractor ex = null;
        MediaCodec dec = null;
        OutputStream os = null;
        Uri out = null;
        ContentResolver cr = getContentResolver();
        try {
            j.status = "Reading video...";
            update(j);
            ex = new MediaExtractor();
            ex.setDataSource(this, j.uri, null);
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String m = f.getString(MediaFormat.KEY_MIME);
                if (m != null && m.startsWith("audio/")) { track = i; fmt = f; break; }
            }
            if (track < 0) throw new Exception("This video has no audio track.");
            ex.selectTrack(track);
            long durUs = fmt.containsKey(MediaFormat.KEY_DURATION) ? fmt.getLong(MediaFormat.KEY_DURATION) : 0;
            dec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            dec.configure(fmt, null, null, 0);
            dec.start();

            String base = j.name;
            int dot = base.lastIndexOf('.');
            if (dot > 0) base = base.substring(0, dot);
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Audio.Media.DISPLAY_NAME, base + ".mp3");
            cv.put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg");
            cv.put(MediaStore.Audio.Media.RELATIVE_PATH, OUT_DIR);
            cv.put(MediaStore.Audio.Media.IS_PENDING, 1);
            out = cr.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv);
            if (out == null) throw new Exception("Could not create the output file.");
            os = cr.openOutputStream(out);

            j.status = "Converting...";
            update(j);

            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inDone = false, outDone = false;
            LameEncoder enc = null;
            byte[] mp3 = null;
            byte[] pcmChunk = null;
            int rate = 0, ch = 0, pcmEnc = 2;
            int lastPct = -1;
            while (!outDone) {
                if (!inDone) {
                    int ii = dec.dequeueInputBuffer(10000);
                    if (ii >= 0) {
                        ByteBuffer ib = dec.getInputBuffer(ii);
                        int n = ex.readSampleData(ib, 0);
                        if (n < 0) {
                            dec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inDone = true;
                        } else {
                            dec.queueInputBuffer(ii, 0, n, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int oi = dec.dequeueOutputBuffer(info, 10000);
                if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = dec.getOutputFormat();
                    rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    pcmEnc = of.containsKey(MediaFormat.KEY_PCM_ENCODING) ? of.getInteger(MediaFormat.KEY_PCM_ENCODING) : 2;
                } else if (oi >= 0) {
                    if (info.size > 0) {
                        if (enc == null) {
                            if (rate == 0) {
                                MediaFormat of = dec.getOutputFormat();
                                rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                                ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                                pcmEnc = of.containsKey(MediaFormat.KEY_PCM_ENCODING) ? of.getInteger(MediaFormat.KEY_PCM_ENCODING) : 2;
                            }
                            if (ch < 1 || ch > 2) throw new Exception("Only mono or stereo audio is supported.");
                            if (rate > 48000) throw new Exception("Audio sample rate is too high.");
                            javax.sound.sampled.AudioFormat af = new javax.sound.sampled.AudioFormat(
                                    javax.sound.sampled.AudioFormat.Encoding.PCM_SIGNED, rate, 16, ch, ch * 2, rate, false);
                            enc = new LameEncoder(af, kbps, ch == 1 ? LameEncoder.CHANNEL_MODE_MONO : LameEncoder.CHANNEL_MODE_JOINT_STEREO,
                                    LameEncoder.QUALITY_MIDDLE, false);
                            mp3 = new byte[enc.getMP3BufferSize()];
                            pcmChunk = new byte[enc.getPCMBufferSize()];
                        }
                        ByteBuffer ob = dec.getOutputBuffer(oi);
                        ob.position(info.offset);
                        ob.limit(info.offset + info.size);
                        byte[] raw;
                        if (pcmEnc == 4) { // float -> 16-bit
                            ob.order(ByteOrder.nativeOrder());
                            int cnt = info.size / 4;
                            raw = new byte[cnt * 2];
                            for (int k = 0; k < cnt; k++) {
                                float f = ob.getFloat();
                                int s = Math.round(Math.max(-1f, Math.min(1f, f)) * 32767f);
                                raw[2 * k] = (byte) (s & 0xff);
                                raw[2 * k + 1] = (byte) ((s >> 8) & 0xff);
                            }
                        } else {
                            raw = new byte[info.size];
                            ob.get(raw);
                        }
                        int pos = 0;
                        while (pos < raw.length) {
                            int n = Math.min(pcmChunk.length, raw.length - pos);
                            n -= n % (ch * 2);
                            if (n <= 0) break;
                            System.arraycopy(raw, pos, pcmChunk, 0, n);
                            int w = enc.encodeBuffer(pcmChunk, 0, n, mp3);
                            if (w > 0) os.write(mp3, 0, w);
                            pos += n;
                        }
                    }
                    if (durUs > 0) {
                        int pct = (int) Math.min(99, info.presentationTimeUs * 100 / durUs);
                        if (pct != lastPct) { lastPct = pct; j.progress = pct; j.status = "Converting... " + pct + "%"; update(j); }
                    }
                    dec.releaseOutputBuffer(oi, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                }
            }
            if (enc == null) throw new Exception("No audio could be decoded.");
            int w = enc.encodeFinish(mp3);
            if (w > 0) os.write(mp3, 0, w);
            enc.close();
            os.flush();
            os.close();
            os = null;
            ContentValues done = new ContentValues();
            done.put(MediaStore.Audio.Media.IS_PENDING, 0);
            cr.update(out, done, null, null);
            j.outUri = out;
            j.progress = 100;
            j.done = true;
            j.status = "Done. Saved to " + OUT_DIR;
            update(j);
        } catch (Throwable t) {
            try { if (os != null) os.close(); } catch (Exception ignored) {}
            if (out != null) { try { cr.delete(out, null, null); } catch (Exception ignored) {} }
            j.failed = true;
            String msg = t.getMessage();
            j.status = "Failed: " + (msg == null ? t.getClass().getSimpleName() : msg);
            update(j);
        } finally {
            try { if (dec != null) { dec.stop(); dec.release(); } } catch (Exception ignored) {}
            try { if (ex != null) ex.release(); } catch (Exception ignored) {}
            j.running = false;
        }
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

    void doCheck(final boolean manual) {
        final AlertDialog d;
        if (manual) {
            d = new AlertDialog.Builder(this).setView(new ProgressBar(this)).setCancelable(true).create();
            d.show();
        } else d = null;
        new Thread(() -> {
            String latest = null, apk = null;
            try {
                HttpsURLConnection c = (HttpsURLConnection) new URL("https://api.github.com/repos/pcpulse-app/pcpulse/releases?per_page=30").openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "mconvertmp3");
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
                        if (!tag.startsWith("mconvert-v") || j.optBoolean("draft")) continue;
                        String ver = tag.substring("mconvert-v".length());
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
                if (d != null) d.dismiss();
                if (fLatest == null) {
                    if (manual) new AlertDialog.Builder(this).setMessage("Could not reach GitHub. Converting works without internet.").setPositiveButton("OK", null).show();
                } else if (newer(fLatest, VERSION) && fApk != null) {
                    new AlertDialog.Builder(this)
                            .setTitle("New version v" + fLatest)
                            .setMessage("It will download and open the installer.")
                            .setPositiveButton("Update Now", (x, y) -> downloadAndInstall(fApk))
                            .setNegativeButton("Later", null).show();
                } else if (manual) {
                    new AlertDialog.Builder(this).setMessage("You are up to date ✓").setPositiveButton("OK", null).show();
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
                c.setRequestProperty("User-Agent", "mconvertmp3");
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
                        startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                        return;
                    }
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.mconvertmp3.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("Could not open the installer: " + e.getMessage()).setPositiveButton("OK", null).show();
                }
            });
        }, "download").start();
    }
}
