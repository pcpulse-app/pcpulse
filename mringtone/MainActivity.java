package com.mdibrahim.mringtonemaker;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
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
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.net.ssl.HttpsURLConnection;

import de.sciss.jump3r.lowlevel.LameEncoder;

public class MainActivity extends Activity {
    static final String VERSION = "1.0.0";
    static final int RED = Color.rgb(230, 57, 70);
    static final int CARD = Color.rgb(22, 22, 22);
    static final int DIM = Color.rgb(154, 154, 154);
    static final int GREEN = Color.rgb(57, 211, 83);
    static final int RC_PERM = 21, RC_PICK = 22, RC_WRITE = 23;
    static final int PPS = 20; // waveform buckets per second

    final Handler ui = new Handler(Looper.getMainLooper());
    FrameLayout host;
    LinearLayout listScreen, editor;
    ListView listView;
    EditText search;
    TextView emptyMsg;
    final List<Song> all = new ArrayList<>();
    final List<Song> shown = new ArrayList<>();
    final Set<Integer> animated = new HashSet<>();
    SongAdapter adapter;

    // editor state
    Song cur;
    WaveView wave;
    TextView startTv, endTv, lenTv, edTitle, statusTv;
    PlayBtn playBtn;
    MediaPlayer mp;
    AtomicBoolean cancelWave;
    boolean inEditor;
    final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (mp != null) {
                try {
                    if (mp.isPlaying()) {
                        double pos = mp.getCurrentPosition() / 1000.0;
                        wave.playSec = pos;
                        wave.followPlayhead();
                        wave.invalidate();
                        if (pos >= wave.selEnd) { mp.pause(); mp.seekTo((int) (wave.selStart * 1000)); wave.playSec = wave.selStart; playBtn.setPlaying(false); wave.invalidate(); }
                    }
                } catch (Exception ignored) {}
                ui.postDelayed(this, 40);
            }
        }
    };

    static class Song {
        Uri uri; String title, artist; long durMs;
    }

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    static String fmt(double s) {
        if (s < 0) s = 0;
        int m = (int) (s / 60);
        double r = s - m * 60;
        return String.format(Locale.US, "%d:%04.1f", m, r);
    }

    // ---------------- small widgets ----------------

    /** Press animation: shrink on touch, spring back on release. */
    void pressify(final View v) {
        v.setOnTouchListener((x, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x.animate().scaleX(0.93f).scaleY(0.93f).setDuration(90).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    x.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(new OvershootInterpolator(3f)).start();
                    break;
            }
            return false;
        });
    }

    Button pill(String label, boolean filled) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(14), dp(7), dp(14), dp(7));
        stylePill(b, filled);
        b.setStateListAnimator(null);
        pressify(b);
        return b;
    }

    void stylePill(Button b, boolean filled) {
        b.setTextColor(filled ? Color.WHITE : Color.rgb(210, 210, 210));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(22));
        if (filled) g.setColor(RED); else { g.setColor(Color.TRANSPARENT); g.setStroke(dp(1), Color.rgb(80, 80, 80)); }
        b.setBackground(g);
    }

    GradientDrawable cardBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(14));
        return g;
    }

    class Ico extends View {
        int kind; // 0 note, 1 back, 2 search, 3 plus, 4 minus
        int color = Color.WHITE;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Ico(Context c, int kind) { super(c); this.kind = kind; }
        @Override protected void onDraw(Canvas cv) {
            float u = getWidth() / 48f;
            p.setColor(color);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            if (kind == 0) {
                p.setStyle(Paint.Style.FILL);
                cv.drawOval(new RectF(11 * u, 29 * u, 22 * u, 38 * u), p);
                cv.drawRect(20 * u, 10 * u, 23 * u, 34 * u, p);
                Path f = new Path();
                f.moveTo(23 * u, 10 * u); f.lineTo(34 * u, 14 * u); f.lineTo(34 * u, 20 * u); f.lineTo(23 * u, 16 * u); f.close();
                cv.drawPath(f, p);
            } else if (kind == 1) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4 * u);
                Path f = new Path();
                f.moveTo(30 * u, 10 * u); f.lineTo(16 * u, 24 * u); f.lineTo(30 * u, 38 * u);
                cv.drawPath(f, p);
            } else if (kind == 2) {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4 * u);
                cv.drawCircle(21 * u, 21 * u, 10 * u, p);
                cv.drawLine(29 * u, 29 * u, 38 * u, 38 * u, p);
            } else {
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4.5f * u);
                cv.drawLine(12 * u, 24 * u, 36 * u, 24 * u, p);
                if (kind == 3) cv.drawLine(24 * u, 12 * u, 24 * u, 36 * u, p);
            }
        }
    }

    class PlayBtn extends View {
        boolean playing;
        float pulse; // 0..1
        float pop = 1f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ValueAnimator pulser;
        PlayBtn(Context c) {
            super(c);
            pulser = ValueAnimator.ofFloat(0f, 1f);
            pulser.setDuration(1100);
            pulser.setRepeatCount(ValueAnimator.INFINITE);
            pulser.addUpdateListener(a -> { pulse = (float) a.getAnimatedValue(); invalidate(); });
        }
        void setPlaying(boolean v) {
            playing = v;
            if (v) { if (!pulser.isStarted()) pulser.start(); } else { pulser.cancel(); pulse = 0; }
            animate().cancel();
            setScaleX(0.8f); setScaleY(0.8f);
            animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(new OvershootInterpolator(3f)).start();
            invalidate();
        }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); pulser.cancel(); }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), cx = w / 2, cy = getHeight() / 2, r = w * 0.36f;
            if (playing) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(3));
                p.setColor(Color.argb((int) (170 * (1 - pulse)), 230, 57, 70));
                cv.drawCircle(cx, cy, r + (w / 2 - r) * pulse, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(RED);
            cv.drawCircle(cx, cy, r, p);
            p.setColor(Color.WHITE);
            float u = r / 24f;
            if (playing) {
                cv.drawRoundRect(new RectF(cx - 11 * u, cy - 12 * u, cx - 3 * u, cy + 12 * u), 2 * u, 2 * u, p);
                cv.drawRoundRect(new RectF(cx + 3 * u, cy - 12 * u, cx + 11 * u, cy + 12 * u), 2 * u, 2 * u, p);
            } else {
                Path t = new Path();
                t.moveTo(cx - 8 * u, cy - 13 * u); t.lineTo(cx - 8 * u, cy + 13 * u); t.lineTo(cx + 14 * u, cy); t.close();
                cv.drawPath(t, p);
            }
        }
    }

    // ---------------- waveform ----------------

    class WaveView extends View {
        float[] peaks = new float[1024];
        volatile int n;
        float maxPeak = 1e-3f;
        float pps = 40;          // pixels per second
        float offsetSec = 0;
        double durSec = 1;
        double selStart = 0, selEnd = 30, playSec = -1;
        int drag = 0;
        float lastX;
        float grow = 0f;         // intro animation 0..1
        float pulse = 0f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Runnable onSel;
        ValueAnimator pulseAnim;
        boolean fitted;

        WaveView(Context c) {
            super(c);
            pulseAnim = ValueAnimator.ofFloat(0f, 1f);
            pulseAnim.setDuration(1400);
            pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
            pulseAnim.addUpdateListener(a -> { pulse = (float) a.getAnimatedValue(); invalidate(); });
            pulseAnim.start();
        }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); pulseAnim.cancel(); }

        void playIntro() {
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(900);
            a.setInterpolator(new DecelerateInterpolator());
            a.addUpdateListener(x -> { grow = (float) x.getAnimatedValue(); invalidate(); });
            a.start();
        }

        void addPeak(float v) {
            if (n >= peaks.length) peaks = java.util.Arrays.copyOf(peaks, peaks.length * 2);
            peaks[n++] = v;
            if (v > maxPeak) maxPeak = v;
        }

        void setDuration(double d) {
            durSec = Math.max(1, d);
            selStart = 0;
            selEnd = Math.min(durSec, 30);
            fitted = false;
        }

        void fit() {
            if (getWidth() == 0) return;
            float minPps = getWidth() / (float) durSec;
            pps = Math.max(minPps, getWidth() / (float) Math.min(durSec, 45));
            offsetSec = 0;
            fitted = true;
        }

        void zoom(float f) {
            float cx = getWidth() / 2f;
            double centerSec = offsetSec + cx / pps;
            float minPps = getWidth() / (float) durSec;
            float np = Math.max(minPps, Math.min(700f, pps * f));
            ValueAnimator a = ValueAnimator.ofFloat(pps, np);
            a.setDuration(260);
            a.setInterpolator(new DecelerateInterpolator());
            final double cs = centerSec;
            a.addUpdateListener(x -> {
                pps = (float) x.getAnimatedValue();
                offsetSec = (float) (cs - cx / pps);
                clampOffset();
                invalidate();
            });
            a.start();
        }

        void clampOffset() {
            float maxOff = (float) Math.max(0, durSec - getWidth() / pps);
            offsetSec = Math.max(0, Math.min(maxOff, offsetSec));
        }

        void followPlayhead() {
            if (playSec < 0 || drag != 0) return;
            float x = (float) ((playSec - offsetSec) * pps);
            if (x > getWidth() * 0.9f || x < 0) { offsetSec = (float) Math.max(0, playSec - getWidth() * 0.1 / pps); clampOffset(); }
        }

        float xOf(double sec) { return (float) ((sec - offsetSec) * pps); }
        double secOf(float x) { return offsetSec + x / pps; }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (!fitted) fit();
            int top = dp(22);
            float mid = top + (h - top) / 2f;
            float half = (h - top) / 2f - dp(6);
            // time ruler
            p.setStyle(Paint.Style.FILL);
            p.setTextSize(dp(10));
            p.setColor(DIM);
            double[] steps = {0.5, 1, 2, 5, 10, 15, 30, 60, 120, 300, 600, 1800};
            double step = steps[steps.length - 1];
            for (double s : steps) if (s * pps >= dp(70)) { step = s; break; }
            for (double t = Math.ceil(offsetSec / step) * step; t < offsetSec + w / pps; t += step) {
                float x = xOf(t);
                c.drawRect(x, top - dp(5), x + 1, top, p);
                c.drawText(fmtShort(t), x + dp(3), top - dp(8), p);
            }
            // bars
            int nn = n;
            float bw = Math.max(1, dp(2));
            for (int x = 0; x < w; x += (int) bw + 1) {
                double t0 = secOf(x), t1 = secOf(x + bw + 1);
                if (t0 > durSec) break;
                int i0 = (int) (t0 * PPS), i1 = (int) (t1 * PPS) + 1;
                float v = 0;
                for (int i = Math.max(0, i0); i < Math.min(nn, i1); i++) if (peaks[i] > v) v = peaks[i];
                float rel = (float) Math.sqrt(v / maxPeak);
                // wave-style intro: columns rise from left to right
                float delay = (float) x / w * 0.5f;
                float g = Math.max(0f, Math.min(1f, (grow - delay) / 0.5f));
                float hh = Math.max(dp(1.5f), rel * half * g);
                boolean sel = t0 >= selStart && t0 <= selEnd;
                p.setColor(sel ? RED : Color.rgb(78, 78, 78));
                c.drawRoundRect(new RectF(x, mid - hh, x + bw, mid + hh), bw / 2, bw / 2, p);
            }
            // playhead
            if (playSec >= 0) {
                float x = xOf(playSec);
                if (x >= 0 && x <= w) { p.setColor(Color.WHITE); c.drawRect(x - 1, top, x + 1, h, p); }
            }
            // handles
            drawHandle(c, xOf(selStart), top, h, true);
            drawHandle(c, xOf(selEnd), top, h, false);
        }

        void drawHandle(Canvas c, float x, int top, int h, boolean start) {
            p.setColor(Color.WHITE);
            c.drawRect(x - 1.5f, top, x + 1.5f, h, p);
            float ky = start ? top + dp(14) : h - dp(14);
            float r = dp(11) + dp(2) * (float) Math.sin(pulse * 2 * Math.PI);
            p.setColor(Color.argb(60, 230, 57, 70));
            c.drawCircle(x, ky, r + dp(5), p);
            p.setColor(RED);
            c.drawCircle(x, ky, dp(11), p);
            p.setColor(Color.WHITE);
            Path t = new Path();
            float s = dp(4);
            if (start) { t.moveTo(x - s * 0.6f, ky - s); t.lineTo(x - s * 0.6f, ky + s); t.lineTo(x + s, ky); }
            else { t.moveTo(x + s * 0.6f, ky - s); t.lineTo(x + s * 0.6f, ky + s); t.lineTo(x - s, ky); }
            t.close();
            c.drawPath(t, p);
        }

        String fmtShort(double t) {
            int m = (int) (t / 60);
            int s = (int) (t - m * 60);
            if (t != Math.floor(t)) return String.format(Locale.US, "%d:%04.1f", m, t - m * 60);
            return String.format(Locale.US, "%d:%02d", m, s);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    getParent().requestDisallowInterceptTouchEvent(true);
                    float xs = xOf(selStart), xe = xOf(selEnd);
                    float ds = Math.abs(x - xs), de = Math.abs(x - xe);
                    float hit = dp(34);
                    if (ds <= hit && ds <= de) drag = 1;
                    else if (de <= hit) drag = 2;
                    else drag = 3;
                    lastX = x;
                    return true;
                }
                case MotionEvent.ACTION_MOVE: {
                    double t = secOf(x);
                    if (drag == 1) { selStart = Math.max(0, Math.min(selEnd - 0.5, t)); sel(); }
                    else if (drag == 2) { selEnd = Math.min(durSec, Math.max(selStart + 0.5, t)); sel(); }
                    else if (drag == 3) { offsetSec -= (x - lastX) / pps; clampOffset(); }
                    lastX = x;
                    invalidate();
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    drag = 0;
                    return true;
            }
            return true;
        }

        void sel() { if (onSel != null) onSel.run(); }
    }

    // ---------------- list ----------------

    class SongAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View cv, ViewGroup parent) {
            LinearLayout row;
            TextView t, a, d;
            if (cv == null) {
                LinearLayout wrap = new LinearLayout(MainActivity.this);
                wrap.setPadding(0, 0, 0, dp(8));
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(cardBg());
                row.setPadding(dp(12), dp(10), dp(14), dp(10));
                FrameLayout badge = new FrameLayout(MainActivity.this);
                GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.OVAL);
                bg.setColor(RED);
                badge.setBackground(bg);
                Ico ic = new Ico(MainActivity.this, 0);
                badge.addView(ic, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
                row.addView(badge, new LinearLayout.LayoutParams(dp(40), dp(40)));
                LinearLayout mid = new LinearLayout(MainActivity.this);
                mid.setOrientation(LinearLayout.VERTICAL);
                mid.setPadding(dp(12), 0, dp(8), 0);
                t = new TextView(MainActivity.this); t.setTextColor(Color.WHITE); t.setTextSize(15); t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END);
                a = new TextView(MainActivity.this); a.setTextColor(DIM); a.setTextSize(12); a.setSingleLine(true); a.setEllipsize(TextUtils.TruncateAt.END);
                mid.addView(t); mid.addView(a);
                row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                d = new TextView(MainActivity.this); d.setTextColor(RED); d.setTextSize(13);
                row.addView(d);
                wrap.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                row.setTag(new TextView[]{t, a, d});
                pressify(row);
                cv = wrap;
                cv.setTag(row);
            }
            row = (LinearLayout) cv.getTag();
            TextView[] tv = (TextView[]) row.getTag();
            Song s = shown.get(i);
            tv[0].setText(s.title);
            tv[1].setText(s.artist == null || s.artist.equals("<unknown>") ? "Unknown artist" : s.artist);
            tv[2].setText(fmt(s.durMs / 1000.0).replaceAll("\\.\\d$", ""));
            if (!animated.contains(i)) {
                animated.add(i);
                cv.setAlpha(0f);
                cv.setTranslationY(dp(28));
                cv.animate().alpha(1f).translationY(0).setStartDelay(Math.min(i, 8) * 45L).setDuration(380).setInterpolator(new DecelerateInterpolator()).start();
            } else {
                cv.animate().cancel();
                cv.setAlpha(1f); cv.setTranslationY(0);
            }
            return cv;
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        host = new FrameLayout(this);
        host.setBackgroundColor(Color.BLACK);
        host.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        buildList();
        buildEditor();
        host.addView(listScreen, new FrameLayout.LayoutParams(-1, -1));
        host.addView(editor, new FrameLayout.LayoutParams(-1, -1));
        editor.setVisibility(View.GONE);
        setContentView(host);
        listScreen.setAlpha(0f);
        listScreen.setTranslationY(dp(24));
        listScreen.animate().alpha(1f).translationY(0).setDuration(450).setInterpolator(new DecelerateInterpolator()).start();
        requestAudioAccess();
        ui.postDelayed(() -> doCheck(false), 3000);
    }

    View header(String text, boolean big) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTextSize(big ? 21 : 17);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    void buildList() {
        listScreen = new LinearLayout(this);
        ((LinearLayout) listScreen).setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.rgb(16, 16, 16));
        bar.setPadding(dp(16), dp(14), dp(12), dp(14));
        bar.addView(header("M Ringtone Maker", true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button browse = pill("Browse files", false);
        browse.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("audio/*");
            startActivityForResult(i, RC_PICK);
        });
        bar.addView(browse);
        listScreen.addView(bar);
        View line = new View(this);
        line.setBackgroundColor(RED);
        listScreen.addView(line, new LinearLayout.LayoutParams(-1, dp(2)));

        LinearLayout sbox = new LinearLayout(this);
        sbox.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable sg = new GradientDrawable();
        sg.setColor(CARD);
        sg.setCornerRadius(dp(24));
        sbox.setBackground(sg);
        sbox.setPadding(dp(14), dp(2), dp(14), dp(2));
        sbox.addView(new Ico(this, 2), new LinearLayout.LayoutParams(dp(20), dp(20)));
        search = new EditText(this);
        search.setHint("Search");
        search.setHintTextColor(Color.rgb(110, 110, 110));
        search.setTextColor(Color.WHITE);
        search.setTextSize(15);
        search.setSingleLine(true);
        search.setBackground(null);
        search.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
        search.setPadding(dp(10), dp(10), 0, dp(10));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { filter(s.toString()); }
            public void afterTextChanged(Editable s) {}
        });
        sbox.addView(search, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.setMargins(dp(16), dp(14), dp(16), dp(10));
        listScreen.addView(sbox, sl);

        FrameLayout mid = new FrameLayout(this);
        listView = new ListView(this);
        listView.setDivider(null);
        listView.setSelector(android.R.color.transparent);
        listView.setPadding(dp(16), dp(4), dp(16), dp(8));
        listView.setClipToPadding(false);
        adapter = new SongAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((p, v, pos, id) -> openEditor(shown.get(pos)));
        mid.addView(listView, new FrameLayout.LayoutParams(-1, -1));
        emptyMsg = new TextView(this);
        emptyMsg.setTextColor(DIM);
        emptyMsg.setTextSize(14);
        emptyMsg.setGravity(Gravity.CENTER);
        emptyMsg.setPadding(dp(30), 0, dp(30), 0);
        mid.addView(emptyMsg, new FrameLayout.LayoutParams(-1, -1));
        ((LinearLayout) listScreen).addView(mid, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView credit = new TextView(this);
        credit.setText("Designed by Mohamed Ibrahim © 2027\nVersion " + VERSION);
        credit.setTextColor(DIM);
        credit.setTextSize(11);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(6), 0, dp(10));
        listScreen.addView(credit);
    }

    void requestAudioAccess() {
        String perm = android.os.Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) loadSongs();
        else {
            emptyMsg.setText("Allow access to your music to see it here.\nOr tap Browse files.");
            requestPermissions(new String[]{perm}, RC_PERM);
        }
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] p, int[] g) {
        super.onRequestPermissionsResult(rc, p, g);
        if (rc == RC_PERM) {
            if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) loadSongs();
            else emptyMsg.setText("No access to your music.\nYou can still tap Browse files to pick a song.");
        }
    }

    void loadSongs() {
        emptyMsg.setText("Loading your music...");
        new Thread(() -> {
            List<Song> out = new ArrayList<>();
            try (Cursor c = getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    new String[]{MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.DURATION},
                    MediaStore.Audio.Media.DURATION + ">1000", null, "title COLLATE NOCASE ASC")) {
                while (c != null && c.moveToNext()) {
                    Song s = new Song();
                    s.uri = android.content.ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(0));
                    s.title = c.getString(1);
                    s.artist = c.getString(2);
                    s.durMs = c.getLong(3);
                    out.add(s);
                }
            } catch (Exception ignored) {}
            ui.post(() -> {
                all.clear(); all.addAll(out);
                animated.clear();
                filter(search.getText().toString());
            });
        }, "load").start();
    }

    void filter(String q) {
        q = q.trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Song s : all) {
            if (q.isEmpty() || (s.title != null && s.title.toLowerCase(Locale.ROOT).contains(q)) || (s.artist != null && s.artist.toLowerCase(Locale.ROOT).contains(q))) shown.add(s);
        }
        animated.clear();
        adapter.notifyDataSetChanged();
        emptyMsg.setText(shown.isEmpty() ? (all.isEmpty() ? "No music found.\nTap Browse files to pick a song." : "Nothing matches your search.") : "");
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == RC_PICK && res == RESULT_OK && data != null && data.getData() != null) {
            Uri u = data.getData();
            Song s = new Song();
            s.uri = u;
            s.title = "Audio";
            try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (c != null && c.moveToFirst()) {
                    s.title = c.getString(0);
                    int d = s.title.lastIndexOf('.');
                    if (d > 0) s.title = s.title.substring(0, d);
                }
            } catch (Exception ignored) {}
            try {
                MediaMetadataRetriever r = new MediaMetadataRetriever();
                r.setDataSource(this, u);
                s.durMs = Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
                r.release();
            } catch (Exception e) { s.durMs = 0; }
            openEditor(s);
        }
    }

    // ---------------- editor ----------------

    void buildEditor() {
        editor = new LinearLayout(this);
        LinearLayout ed = editor;
        ed.setOrientation(LinearLayout.VERTICAL);
        ed.setBackgroundColor(Color.BLACK);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.rgb(16, 16, 16));
        bar.setPadding(dp(8), dp(10), dp(12), dp(10));
        FrameLayout back = new FrameLayout(this);
        back.addView(new Ico(this, 1), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        back.setOnClickListener(v -> closeEditor());
        pressify(back);
        bar.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        edTitle = (TextView) header("", false);
        edTitle.setSingleLine(true);
        edTitle.setEllipsize(TextUtils.TruncateAt.END);
        bar.addView(edTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button save = pill("Save", true);
        save.setOnClickListener(v -> showSave());
        bar.addView(save);
        ed.addView(bar);
        View line = new View(this);
        line.setBackgroundColor(RED);
        ed.addView(line, new LinearLayout.LayoutParams(-1, dp(2)));

        FrameLayout wf = new FrameLayout(this);
        GradientDrawable wb = new GradientDrawable();
        wb.setColor(Color.rgb(10, 10, 10));
        wb.setCornerRadius(dp(14));
        wf.setBackground(wb);
        wave = new WaveView(this);
        wf.addView(wave, new FrameLayout.LayoutParams(-1, -1));
        statusTv = new TextView(this);
        statusTv.setTextColor(DIM);
        statusTv.setTextSize(12);
        statusTv.setGravity(Gravity.CENTER);
        wf.addView(statusTv, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-1, 0, 1);
        wl.setMargins(dp(12), dp(12), dp(12), dp(8));
        ed.addView(wf, wl);
        wave.onSel = this::updateLabels;

        // start / end rows
        startTv = new TextView(this);
        endTv = new TextView(this);
        lenTv = new TextView(this);
        ed.addView(timeRow("Start", startTv, true));
        ed.addView(timeRow("End", endTv, false));
        lenTv.setTextColor(DIM);
        lenTv.setTextSize(13);
        lenTv.setGravity(Gravity.CENTER);
        lenTv.setPadding(0, dp(4), 0, dp(4));
        ed.addView(lenTv);

        LinearLayout ctl = new LinearLayout(this);
        ctl.setGravity(Gravity.CENTER);
        FrameLayout zout = zoomBtn(4, 1 / 1.6f);
        playBtn = new PlayBtn(this);
        playBtn.setOnClickListener(v -> togglePlay());
        pressify(playBtn);
        FrameLayout zin = zoomBtn(3, 1.6f);
        ctl.addView(zout, new LinearLayout.LayoutParams(dp(46), dp(46)));
        ctl.addView(playBtn, new LinearLayout.LayoutParams(dp(96), dp(96)));
        ctl.addView(zin, new LinearLayout.LayoutParams(dp(46), dp(46)));
        ed.addView(ctl, new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView credit = new TextView(this);
        credit.setText("Designed by Mohamed Ibrahim © 2027");
        credit.setTextColor(DIM);
        credit.setTextSize(11);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(4), 0, dp(10));
        ed.addView(credit);
    }

    FrameLayout zoomBtn(int kind, float factor) {
        FrameLayout f = new FrameLayout(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(Color.TRANSPARENT);
        g.setStroke(dp(1), Color.rgb(90, 90, 90));
        f.setBackground(g);
        f.addView(new Ico(this, kind), new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        f.setOnClickListener(v -> wave.zoom(factor));
        pressify(f);
        return f;
    }

    View timeRow(String label, TextView value, boolean start) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(20), dp(3), dp(16), dp(3));
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(DIM);
        l.setTextSize(14);
        r.addView(l, new LinearLayout.LayoutParams(dp(60), ViewGroup.LayoutParams.WRAP_CONTENT));
        value.setTextColor(Color.WHITE);
        value.setTextSize(20);
        value.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        r.addView(value, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button m = pill("−0.1", false);
        Button p = pill("+0.1", false);
        m.setOnClickListener(v -> nudge(start, -0.1));
        p.setOnClickListener(v -> nudge(start, 0.1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(8), 0);
        r.addView(m, lp);
        r.addView(p);
        return r;
    }

    void nudge(boolean start, double d) {
        if (start) wave.selStart = Math.max(0, Math.min(wave.selEnd - 0.5, wave.selStart + d));
        else wave.selEnd = Math.min(wave.durSec, Math.max(wave.selStart + 0.5, wave.selEnd + d));
        updateLabels();
        wave.invalidate();
        if (mp != null) { try { mp.seekTo((int) (wave.selStart * 1000)); } catch (Exception ignored) {} }
    }

    void updateLabels() {
        startTv.setText(fmt(wave.selStart));
        endTv.setText(fmt(wave.selEnd));
        lenTv.setText("Length " + fmt(wave.selEnd - wave.selStart));
    }

    void openEditor(Song s) {
        cur = s;
        inEditor = true;
        edTitle.setText(s.title);
        wave.n = 0;
        wave.maxPeak = 1e-3f;
        wave.grow = 0;
        wave.playSec = -1;
        wave.setDuration(s.durMs > 0 ? s.durMs / 1000.0 : 1);
        wave.offsetSec = 0;
        updateLabels();
        statusTv.setText("Analyzing...");
        playBtn.setPlaying(false);
        editor.setVisibility(View.VISIBLE);
        editor.setAlpha(0f);
        editor.setTranslationX(dp(60));
        editor.animate().alpha(1f).translationX(0).setDuration(320).setInterpolator(new DecelerateInterpolator()).start();
        listScreen.animate().alpha(0f).translationX(-dp(40)).setDuration(320).withEndAction(() -> listScreen.setVisibility(View.GONE)).start();
        try {
            mp = new MediaPlayer();
            mp.setDataSource(this, s.uri);
            mp.prepare();
            if (s.durMs <= 0) { wave.setDuration(mp.getDuration() / 1000.0); updateLabels(); }
            ui.post(ticker);
        } catch (Exception e) {
            mp = null;
            statusTv.setText("Could not open this audio file.");
            return;
        }
        cancelWave = new AtomicBoolean(false);
        final AtomicBoolean cancel = cancelWave;
        final Song song = s;
        new Thread(() -> analyze(song, cancel), "wave").start();
    }

    void analyze(Song s, AtomicBoolean cancel) {
        final long[] lastInv = {0};
        final int[] bf = {0};
        final long[] frameIdx = {0};
        final float[] cur = {0};
        final int[] curBucket = {0};
        try {
            Decoder.decode(this, s.uri, 0, -1, new Decoder.Sink() {
                int ch, rate;
                public void onFormat(int r, int c) { rate = r; ch = c; bf[0] = Math.max(1, r / PPS); }
                public void onFrames(short[] sm, int off, int frames, long firstUs) {
                    for (int i = 0; i < frames; i++) {
                        long fi = frameIdx[0]++;
                        int bucket = (int) (fi / bf[0]);
                        int v = 0;
                        for (int k = 0; k < ch; k++) v += Math.abs(sm[(off + i) * ch + k]);
                        float f = v / (float) ch / 32768f;
                        if (bucket != curBucket[0]) {
                            wave.addPeak(cur[0]);
                            for (int z = curBucket[0] + 1; z < bucket; z++) wave.addPeak(0);
                            curBucket[0] = bucket;
                            cur[0] = 0;
                        }
                        if (f > cur[0]) cur[0] = f;
                    }
                    long now = System.currentTimeMillis();
                    if (now - lastInv[0] > 200) { lastInv[0] = now; wave.postInvalidate(); }
                }
            }, cancel);
            wave.addPeak(cur[0]);
            ui.post(() -> {
                if (cancel.get()) return;
                statusTv.setText("");
                wave.playIntro();
            });
        } catch (Throwable t) {
            ui.post(() -> { if (!cancel.get()) statusTv.setText("Could not read this audio: " + t.getMessage()); });
        }
    }

    void togglePlay() {
        if (mp == null) return;
        try {
            if (mp.isPlaying()) { mp.pause(); playBtn.setPlaying(false); }
            else {
                int pos = mp.getCurrentPosition();
                if (pos < wave.selStart * 1000 || pos >= wave.selEnd * 1000 - 100) mp.seekTo((int) (wave.selStart * 1000));
                mp.start();
                playBtn.setPlaying(true);
            }
        } catch (Exception ignored) {}
    }

    void closeEditor() {
        inEditor = false;
        if (cancelWave != null) cancelWave.set(true);
        if (mp != null) { try { mp.release(); } catch (Exception ignored) {} mp = null; }
        playBtn.setPlaying(false);
        listScreen.setVisibility(View.VISIBLE);
        listScreen.setAlpha(0f);
        listScreen.setTranslationX(-dp(40));
        listScreen.animate().alpha(1f).translationX(0).setDuration(300).setInterpolator(new DecelerateInterpolator()).start();
        editor.animate().alpha(0f).translationX(dp(60)).setDuration(300).withEndAction(() -> editor.setVisibility(View.GONE)).start();
    }

    @Override
    public void onBackPressed() {
        if (inEditor) closeEditor(); else super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mp != null) { try { if (mp.isPlaying()) { mp.pause(); playBtn.setPlaying(false); } } catch (Exception ignored) {} }
    }

    // ---------------- save ----------------

    int kind = 0; // 0 ringtone, 1 notification, 2 alarm

    void showSave() {
        if (cur == null) return;
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.BLACK);
        box.setPadding(dp(22), dp(20), dp(22), dp(14));
        box.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView h = new TextView(this);
        h.setText("Save as");
        h.setTextColor(Color.WHITE);
        h.setTextSize(18);
        h.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        box.addView(h);
        final EditText name = new EditText(this);
        name.setText(cur.title + " (cut)");
        name.setTextColor(Color.WHITE);
        name.setHintTextColor(DIM);
        name.setSingleLine(true);
        name.setBackgroundTintList(ColorStateList.valueOf(RED));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
        nl.setMargins(0, dp(10), 0, dp(14));
        box.addView(name, nl);
        LinearLayout row = new LinearLayout(this);
        final String[] labels = {"Ringtone", "Notification", "Alarm"};
        final List<Button> bs = new ArrayList<>();
        kind = 0;
        for (int i = 0; i < 3; i++) {
            Button b = pill(labels[i], i == 0);
            final int idx = i;
            b.setOnClickListener(v -> { kind = idx; for (int k = 0; k < bs.size(); k++) stylePill(bs.get(k), k == idx); });
            bs.add(b);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMargins(0, 0, dp(8), 0);
            row.addView(b, lp);
        }
        box.addView(row);
        LinearLayout btns = new LinearLayout(this);
        btns.setGravity(Gravity.END);
        btns.setPadding(0, dp(20), 0, 0);
        final AlertDialog[] dref = new AlertDialog[1];
        Button only = pill("Save", false);
        Button set = pill("Save & set as default", true);
        only.setOnClickListener(v -> { dref[0].dismiss(); doSave(name.getText().toString().trim(), kind, false); });
        set.setOnClickListener(v -> { dref[0].dismiss(); doSave(name.getText().toString().trim(), kind, true); });
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-2, -2);
        ol.setMargins(0, 0, dp(8), 0);
        btns.addView(only, ol);
        btns.addView(set);
        box.addView(btns);
        dref[0] = new AlertDialog.Builder(this).setView(box).create();
        dref[0].show();
        box.setScaleX(0.9f); box.setScaleY(0.9f); box.setAlpha(0f);
        box.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260).setInterpolator(new OvershootInterpolator(1.5f)).start();
    }

    void doSave(String nm, final int kind, final boolean setDefault) {
        if (nm.isEmpty()) nm = "Ringtone";
        final String name = nm.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (mp != null) { try { if (mp.isPlaying()) { mp.pause(); playBtn.setPlaying(false); } } catch (Exception ignored) {} }
        final double st = wave.selStart, en = wave.selEnd;
        final ProgressBar pb = new ProgressBar(this);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Saving...").setView(pb).setCancelable(false).create();
        d.show();
        final Song song = cur;
        new Thread(() -> {
            ContentResolver cr = getContentResolver();
            Uri out = null;
            OutputStream os = null;
            String err = null;
            boolean setOk = false, needPerm = false;
            try {
                String dir = kind == 0 ? "Ringtones" : kind == 1 ? "Notifications" : "Alarms";
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Audio.Media.DISPLAY_NAME, name + ".mp3");
                cv.put(MediaStore.Audio.Media.TITLE, name);
                cv.put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg");
                cv.put(MediaStore.Audio.Media.RELATIVE_PATH, dir);
                cv.put(MediaStore.Audio.Media.IS_PENDING, 1);
                cv.put(MediaStore.Audio.Media.IS_MUSIC, 0);
                cv.put(MediaStore.Audio.Media.IS_RINGTONE, kind == 0 ? 1 : 0);
                cv.put(MediaStore.Audio.Media.IS_NOTIFICATION, kind == 1 ? 1 : 0);
                cv.put(MediaStore.Audio.Media.IS_ALARM, kind == 2 ? 1 : 0);
                out = cr.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv);
                if (out == null) throw new Exception("Could not create the file.");
                os = cr.openOutputStream(out);
                final OutputStream fos = os;
                final LameEncoder[] enc = {null};
                final byte[][] bufs = new byte[2][];
                Decoder.decode(this, song.uri, (long) (st * 1e6), (long) (en * 1e6), new Decoder.Sink() {
                    int ch, rate;
                    public void onFormat(int r, int c) throws Exception {
                        rate = r; ch = c;
                        if (c < 1 || c > 2) throw new Exception("Only mono or stereo audio is supported.");
                        if (r > 48000) throw new Exception("Sample rate too high.");
                        javax.sound.sampled.AudioFormat af = new javax.sound.sampled.AudioFormat(
                                javax.sound.sampled.AudioFormat.Encoding.PCM_SIGNED, r, 16, c, c * 2, r, false);
                        enc[0] = new LameEncoder(af, 192, c == 1 ? LameEncoder.CHANNEL_MODE_MONO : LameEncoder.CHANNEL_MODE_JOINT_STEREO, LameEncoder.QUALITY_MIDDLE, false);
                        bufs[0] = new byte[enc[0].getMP3BufferSize()];
                        bufs[1] = new byte[enc[0].getPCMBufferSize()];
                    }
                    public void onFrames(short[] sm, int off, int frames, long firstUs) throws Exception {
                        int total = frames * ch;
                        int pos = off * ch;
                        byte[] pcm = bufs[1];
                        int per = pcm.length / 2;
                        per -= per % ch;
                        while (total > 0) {
                            int n = Math.min(per, total);
                            for (int i = 0; i < n; i++) { short v = sm[pos + i]; pcm[2 * i] = (byte) (v & 0xff); pcm[2 * i + 1] = (byte) ((v >> 8) & 0xff); }
                            int w = enc[0].encodeBuffer(pcm, 0, n * 2, bufs[0]);
                            if (w > 0) fos.write(bufs[0], 0, w);
                            pos += n; total -= n;
                        }
                    }
                }, new AtomicBoolean(false));
                if (enc[0] == null) throw new Exception("Nothing to save in that range.");
                int w = enc[0].encodeFinish(bufs[0]);
                if (w > 0) os.write(bufs[0], 0, w);
                enc[0].close();
                os.flush(); os.close(); os = null;
                ContentValues done = new ContentValues();
                done.put(MediaStore.Audio.Media.IS_PENDING, 0);
                cr.update(out, done, null, null);
                if (setDefault) {
                    if (Settings.System.canWrite(this)) {
                        int type = kind == 0 ? RingtoneManager.TYPE_RINGTONE : kind == 1 ? RingtoneManager.TYPE_NOTIFICATION : RingtoneManager.TYPE_ALARM;
                        RingtoneManager.setActualDefaultRingtoneUri(this, type, out);
                        setOk = true;
                    } else needPerm = true;
                }
            } catch (Throwable t) {
                try { if (os != null) os.close(); } catch (Exception ignored) {}
                if (out != null) { try { cr.delete(out, null, null); } catch (Exception ignored) {} }
                err = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            }
            final String fErr = err;
            final boolean fSet = setOk, fNeed = needPerm;
            final String dirName = kind == 0 ? "Ringtones" : kind == 1 ? "Notifications" : "Alarms";
            ui.post(() -> {
                d.dismiss();
                if (fErr != null) {
                    new AlertDialog.Builder(this).setTitle("Failed").setMessage(fErr).setPositiveButton("OK", null).show();
                } else if (fNeed) {
                    new AlertDialog.Builder(this).setTitle("Saved")
                            .setMessage("Saved to " + dirName + ". To set it as default, allow \"Modify system settings\" for this app, then save again.")
                            .setPositiveButton("Open settings", (x, y) -> startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName()))))
                            .setNegativeButton("Later", null).show();
                } else {
                    Toast.makeText(this, fSet ? "Saved and set as default ✓" : "Saved to " + dirName + " ✓", Toast.LENGTH_LONG).show();
                }
            });
        }, "save").start();
    }

    // ---------------- decoder ----------------

    static class Decoder {
        interface Sink {
            void onFormat(int rate, int ch) throws Exception;
            void onFrames(short[] s, int offFrames, int frames, long firstUs) throws Exception;
        }

        static void decode(Context ctx, Uri uri, long startUs, long endUs, Sink sink, AtomicBoolean cancel) throws Exception {
            MediaExtractor ex = new MediaExtractor();
            MediaCodec dec = null;
            try {
                ex.setDataSource(ctx, uri, null);
                int track = -1;
                MediaFormat fmt = null;
                for (int i = 0; i < ex.getTrackCount(); i++) {
                    MediaFormat f = ex.getTrackFormat(i);
                    String m = f.getString(MediaFormat.KEY_MIME);
                    if (m != null && m.startsWith("audio/")) { track = i; fmt = f; break; }
                }
                if (track < 0) throw new Exception("No audio track found.");
                ex.selectTrack(track);
                if (startUs > 0) ex.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                dec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
                dec.configure(fmt, null, null, 0);
                dec.start();
                MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
                boolean inDone = false, outDone = false;
                int rate = 0, ch = 0, pcmEnc = 2;
                boolean started = false;
                while (!outDone) {
                    if (cancel.get()) return;
                    if (!inDone) {
                        int ii = dec.dequeueInputBuffer(10000);
                        if (ii >= 0) {
                            ByteBuffer ib = dec.getInputBuffer(ii);
                            int n = ex.readSampleData(ib, 0);
                            if (n < 0) { dec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true; }
                            else { dec.queueInputBuffer(ii, 0, n, ex.getSampleTime(), 0); ex.advance(); }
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
                            if (!started) {
                                if (rate == 0) {
                                    MediaFormat of = dec.getOutputFormat();
                                    rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                                    ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                                    pcmEnc = of.containsKey(MediaFormat.KEY_PCM_ENCODING) ? of.getInteger(MediaFormat.KEY_PCM_ENCODING) : 2;
                                }
                                sink.onFormat(rate, ch);
                                started = true;
                            }
                            ByteBuffer ob = dec.getOutputBuffer(oi);
                            ob.position(info.offset);
                            ob.limit(info.offset + info.size);
                            ob.order(ByteOrder.nativeOrder());
                            short[] sm;
                            if (pcmEnc == 4) {
                                int cnt = info.size / 4;
                                sm = new short[cnt];
                                for (int k = 0; k < cnt; k++) sm[k] = (short) Math.round(Math.max(-1f, Math.min(1f, ob.getFloat())) * 32767f);
                            } else {
                                int cnt = info.size / 2;
                                sm = new short[cnt];
                                ob.asShortBuffer().get(sm);
                            }
                            int frames = sm.length / ch;
                            long bufUs = info.presentationTimeUs;
                            int first = 0, last = frames;
                            if (startUs > bufUs) first = (int) Math.min(frames, (startUs - bufUs) * rate / 1000000L);
                            if (endUs >= 0) {
                                long li = (endUs - bufUs) * rate / 1000000L;
                                if (li <= 0) { last = 0; outDone = true; }
                                else if (li < frames) { last = (int) li; outDone = true; }
                            }
                            if (last > first) sink.onFrames(sm, first, last - first, bufUs + first * 1000000L / rate);
                        }
                        dec.releaseOutputBuffer(oi, false);
                        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                    }
                }
            } finally {
                try { if (dec != null) { dec.stop(); dec.release(); } } catch (Exception ignored) {}
                try { ex.release(); } catch (Exception ignored) {}
            }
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
        new Thread(() -> {
            String latest = null, apk = null;
            try {
                HttpsURLConnection c = (HttpsURLConnection) new URL("https://api.github.com/repos/pcpulse-app/pcpulse/releases?per_page=30").openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "mringtonemaker");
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
                        if (!tag.startsWith("mringtone-v") || j.optBoolean("draft")) continue;
                        String ver = tag.substring("mringtone-v".length());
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
                c.setRequestProperty("User-Agent", "mringtonemaker");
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
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.mringtonemaker.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("Could not open the installer: " + e.getMessage()).setPositiveButton("OK", null).show();
                }
            });
        }, "download").start();
    }
}
