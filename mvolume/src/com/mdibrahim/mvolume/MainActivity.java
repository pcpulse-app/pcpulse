package com.mdibrahim.mvolume;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    static final String VERSION = "1.1.0";
    static final int RED = Color.rgb(230, 57, 70);
    static final int CARD = Color.rgb(20, 20, 20);
    static final int DIM = Color.rgb(150, 150, 150);
    static final int TRACK = Color.rgb(58, 58, 58);
    static final float RANGE = 15f;
    static final int RC_PICK = 31;

    static final String[] PRESET_NAMES = {"Flat", "Bass Booster", "Bass Reducer", "Treble Booster", "Vocal", "Rock", "Pop", "Jazz", "Classical", "Dance", "Hip Hop", "Electronic", "Loudness", "Custom"};
    static final float[][] PRESETS = {
            {0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
            {7, 6.5f, 5.5f, 3.5f, 1.5f, 0, 0, 0, 0, 0},
            {-7, -6, -4.5f, -2.5f, -1, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 1.5f, 3.5f, 5.5f, 6.5f, 7},
            {-3, -3, -2, 0, 3, 4.5f, 4.5f, 3, 1, 0},
            {5, 4, 3, 1.5f, -1, -1.5f, 1, 3, 4, 5},
            {-1.5f, 1, 3, 4, 3, 0, -1, -1.5f, -1.5f, -1.5f},
            {3.5f, 3, 1.5f, 2.5f, -1.5f, -1.5f, 0, 1.5f, 3, 3.5f},
            {4, 3.5f, 3, 2.5f, -1, -1, 0, 2, 3, 3.5f},
            {6, 4.5f, 2, 0, 0, -3.5f, -4.5f, -4.5f, 0, 0},
            {5, 4.5f, 1.5f, 3, -1, -1, 1.5f, -0.5f, 2, 3},
            {4.5f, 3.5f, 1, -1, -3.5f, 2, 1, 1.5f, 4, 5},
            {6, 4, 0, 0, -2, 0, -1, -5, 5, 1},
            null};

    final Handler ui = new Handler(Looper.getMainLooper());
    Toggle masterSwitch;
    EqView eqView;
    Dial dBass, dBoost, dVirt;
    Slider volSlider;
    TextView presetBtn, statusTv, testName;
    Button testBtn;
    AudioManager am;
    MediaPlayer mp;
    int testSession = -1;
    ValueAnimator presetAnim;

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    static int mix(int a, int b, float t) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t), (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t), (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    // ---------------- custom views ----------------

    class Toggle extends View {
        boolean on;
        float k; // 0..1
        Runnable change;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Toggle(Context c) {
            super(c);
            setOnClickListener(v -> { set(!on, true); if (change != null) change.run(); });
        }
        void set(boolean v, boolean animate) {
            on = v;
            ValueAnimator a = ValueAnimator.ofFloat(k, v ? 1f : 0f);
            a.setDuration(animate ? 240 : 0);
            a.setInterpolator(new OvershootInterpolator(1.2f));
            a.addUpdateListener(x -> { k = (float) x.getAnimatedValue(); invalidate(); });
            a.start();
        }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(dp(54), dp(32)); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            p.setStyle(Paint.Style.FILL);
            p.setColor(mix(Color.rgb(70, 70, 70), RED, Math.max(0, Math.min(1, k))));
            c.drawRoundRect(new RectF(0, 0, w, h), h / 2, h / 2, p);
            p.setColor(Color.WHITE);
            float r = h / 2 - dp(4);
            float cx = h / 2 + (w - h) * k;
            c.drawCircle(cx, h / 2, r, p);
        }
    }

    class Slider extends View {
        float v; // 0..1
        float shown;
        boolean down;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        java.util.function.Consumer<Float> cb;
        Slider(Context c) { super(c); }
        void setValue(float x) { v = Math.max(0, Math.min(1, x)); shown = v; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), pad = dp(14), y = h / 2;
            p.setStyle(Paint.Style.FILL);
            p.setColor(TRACK);
            c.drawRoundRect(new RectF(pad, y - dp(2), w - pad, y + dp(2)), dp(2), dp(2), p);
            float x = pad + (w - 2 * pad) * shown;
            p.setColor(RED);
            c.drawRoundRect(new RectF(pad, y - dp(2), x, y + dp(2)), dp(2), dp(2), p);
            p.setColor(Color.argb(down ? 70 : 0, 230, 57, 70));
            c.drawCircle(x, y, dp(18), p);
            p.setColor(RED);
            c.drawCircle(x, y, dp(down ? 10 : 8), p);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: case MotionEvent.ACTION_MOVE:
                    down = true;
                    float pad = dp(14);
                    v = Math.max(0, Math.min(1, (e.getX() - pad) / (getWidth() - 2 * pad)));
                    shown = v;
                    if (cb != null) cb.accept(v);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    down = false; invalidate(); return true;
            }
            return true;
        }
    }

    class Dial extends View {
        int val; // 0..100
        float shown;
        String label;
        boolean down;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ValueAnimator anim;
        Runnable change;
        Dial(Context c, String label) { super(c); this.label = label; }
        void setVal(int x, boolean animate) {
            val = Math.max(0, Math.min(100, x));
            if (anim != null) anim.cancel();
            if (!animate) { shown = val; invalidate(); return; }
            anim = ValueAnimator.ofFloat(shown, val);
            anim.setDuration(350);
            anim.setInterpolator(new DecelerateInterpolator());
            anim.addUpdateListener(a -> { shown = (float) a.getAnimatedValue(); invalidate(); });
            anim.start();
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float r = Math.min(w / 2f - dp(14), h - dp(40));
            float cx = w / 2, cy = h - dp(34);
            RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(dp(5));
            p.setColor(TRACK);
            c.drawArc(oval, 180, 180, false, p);
            float sweep = 180f * shown / 100f;
            p.setColor(RED);
            if (sweep > 0.5f) c.drawArc(oval, 180, sweep, false, p);
            double ang = Math.toRadians(180 + sweep);
            float kx = (float) (cx + r * Math.cos(ang)), ky = (float) (cy + r * Math.sin(ang));
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(down ? 80 : 0, 230, 57, 70));
            c.drawCircle(kx, ky, dp(16), p);
            p.setColor(Color.WHITE);
            c.drawCircle(kx, ky, dp(down ? 8 : 6.5f), p);
            p.setColor(RED);
            c.drawCircle(kx, ky, dp(3.5f), p);
            p.setColor(Color.WHITE);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(dp(15));
            p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            c.drawText(Math.round(shown) + "%", cx, cy - r * 0.25f, p);
            p.setTypeface(android.graphics.Typeface.DEFAULT);
            p.setColor(DIM);
            p.setTextSize(dp(12.5f));
            c.drawText(label, cx, h - dp(6), p);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: case MotionEvent.ACTION_MOVE: {
                    down = true;
                    float w = getWidth(), h = getHeight();
                    float cx = w / 2, cy = h - dp(34);
                    double a = Math.toDegrees(Math.atan2(e.getY() - cy, e.getX() - cx)); // -180..180, upper half is negative
                    double deg;
                    if (a < 0) deg = a + 360; else deg = (a < 90) ? 360 : 180; // below the arc: snap to nearest end
                    int nv = (int) Math.round((deg - 180) / 180.0 * 100);
                    val = Math.max(0, Math.min(100, nv));
                    shown = val;
                    invalidate();
                    if (change != null) change.run();
                    return true;
                }
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    down = false; invalidate(); return true;
            }
            return true;
        }
    }

    class EqView extends View {
        float[] target = new float[10];
        float[] shown = new float[10];
        int active = -1;
        float enable = 1f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Runnable change;
        EqView(Context c) { super(c); }
        float top() { return dp(26); }
        float bot() { return getHeight() - dp(26); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), colW = w / 10f;
            float y0 = top() + dp(8), y1 = bot() - dp(8), mid = (y0 + y1) / 2;
            p.setTextAlign(Paint.Align.CENTER);
            // zero line
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.rgb(40, 40, 40));
            c.drawRect(dp(4), mid - 0.5f, w - dp(4), mid + 0.5f, p);
            for (int i = 0; i < 10; i++) {
                float cx = colW * i + colW / 2;
                boolean act = i == active;
                float db = shown[i];
                float y = mid - (db / RANGE) * (y1 - y0) / 2;
                p.setStyle(Paint.Style.FILL);
                p.setColor(TRACK);
                c.drawRoundRect(new RectF(cx - dp(1.5f), y0, cx + dp(1.5f), y1), dp(2), dp(2), p);
                p.setColor(mix(Color.rgb(110, 50, 55), RED, enable));
                float a = Math.min(mid, y), b = Math.max(mid, y);
                c.drawRoundRect(new RectF(cx - dp(2f), a, cx + dp(2f), b), dp(2), dp(2), p);
                p.setColor(Color.argb(act ? 90 : 0, 230, 57, 70));
                c.drawCircle(cx, y, dp(15), p);
                p.setColor(Color.WHITE);
                c.drawCircle(cx, y, dp(act ? 8 : 6.5f), p);
                p.setColor(mix(Color.rgb(120, 60, 65), RED, enable));
                c.drawCircle(cx, y, dp(3.2f), p);
                p.setTextSize(dp(9.5f));
                p.setColor(act ? Color.WHITE : DIM);
                String t = (db > 0 ? "+" : "") + String.format(Locale.US, "%.1f", db);
                c.drawText(t, cx, top() - dp(8), p);
                String fl = Engine.FREQ[i] >= 1000 ? ((int) (Engine.FREQ[i] / 1000)) + "k" : String.valueOf((int) Engine.FREQ[i]);
                p.setTextSize(dp(11));
                p.setColor(DIM);
                c.drawText(fl, cx, getHeight() - dp(6), p);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (presetAnim != null) presetAnim.cancel();
                    active = Math.max(0, Math.min(9, (int) (e.getX() / (getWidth() / 10f))));
                    // fall through
                case MotionEvent.ACTION_MOVE: {
                    if (active < 0) return true;
                    float y0 = top() + dp(8), y1 = bot() - dp(8), mid = (y0 + y1) / 2;
                    float db = (mid - e.getY()) / ((y1 - y0) / 2) * RANGE;
                    db = Math.max(-RANGE, Math.min(RANGE, Math.round(db * 2) / 2f));
                    shown[active] = db;
                    target[active] = db;
                    Engine.bands[active] = db;
                    Engine.preset = "Custom";
                    invalidate();
                    if (change != null) change.run();
                    return true;
                }
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    active = -1; invalidate(); return true;
            }
            return true;
        }
    }

    // ---------------- UI ----------------

    GradientDrawable cardBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(20));
        return g;
    }

    LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(cardBg());
        l.setPadding(dp(14), dp(14), dp(14), dp(14));
        return l;
    }

    void pressify(final View v) {
        v.setOnTouchListener((x, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start(); break;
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
        b.setTextSize(13);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(16), dp(8), dp(16), dp(8));
        b.setStateListAnimator(null);
        b.setTextColor(filled ? Color.WHITE : Color.rgb(215, 215, 215));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(24));
        if (filled) g.setColor(RED); else { g.setColor(Color.TRANSPARENT); g.setStroke(dp(1), Color.rgb(85, 85, 85)); }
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

    final java.util.List<View> cards = new java.util.ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        Engine.load(this);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.BLACK);
        sv.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(18), dp(14), dp(14));
        sv.addView(root);

        // header
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(6), 0, dp(6), dp(12));
        TextView title = text("M Volume", Color.WHITE, 26, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(head);

        // EQ card
        LinearLayout eq = card();
        LinearLayout eqHead = new LinearLayout(this);
        eqHead.setGravity(Gravity.CENTER_VERTICAL);
        eqHead.addView(text("Equalizer", Color.WHITE, 16, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        masterSwitch = new Toggle(this);
        masterSwitch.change = this::masterChanged;
        eqHead.addView(masterSwitch);
        eq.addView(eqHead);
        eqView = new EqView(this);
        eqView.change = this::paramsChanged;
        eq.addView(eqView, new LinearLayout.LayoutParams(-1, dp(250)));
        LinearLayout prow = new LinearLayout(this);
        prow.setGravity(Gravity.CENTER);
        prow.setPadding(0, dp(8), 0, 0);
        presetBtn = new TextView(this);
        stylePresetBtn();
        presetBtn.setOnClickListener(v -> choosePreset());
        pressify(presetBtn);
        prow.addView(presetBtn);
        eq.addView(prow);
        add(root, eq, dp(0));

        // dials
        LinearLayout dials = new LinearLayout(this);
        dBass = new Dial(this, "Bass boost");
        dBoost = new Dial(this, "Volume boost");
        dVirt = new Dial(this, "Surround");
        for (Dial d : new Dial[]{dBass, dBoost, dVirt}) {
            d.change = this::paramsChanged;
            LinearLayout c = card();
            c.setPadding(dp(4), dp(6), dp(4), dp(2));
            c.addView(d, new LinearLayout.LayoutParams(-1, dp(120)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(dp(3), 0, dp(3), 0);
            dials.addView(c, lp);
            cards.add(c);
        }
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.setMargins(-dp(3), dp(10), -dp(3), 0);
        root.addView(dials, dlp);

        // volume
        LinearLayout vol = card();
        vol.addView(text("Volume", Color.WHITE, 16, false));
        volSlider = new Slider(this);
        volSlider.cb = f -> { int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC); am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(f * max), 0); };
        vol.addView(volSlider, new LinearLayout.LayoutParams(-1, dp(46)));
        add(root, vol, dp(10));

        // test player
        LinearLayout test = card();
        test.addView(text("Test with a song", Color.WHITE, 16, false));
        testName = text("Pick a song from your phone to hear the equalizer working.", DIM, 12, false);
        testName.setPadding(0, dp(4), 0, dp(10));
        test.addView(testName);
        LinearLayout trow = new LinearLayout(this);
        Button pick = pill("Choose song", false);
        pick.setOnClickListener(v -> pickSong());
        testBtn = pill("Play", true);
        testBtn.setOnClickListener(v -> toggleTest());
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.setMargins(0, 0, dp(8), 0);
        trow.addView(pick, tl);
        trow.addView(testBtn);
        test.addView(trow);
        add(root, test, dp(10));

        // status + note
        statusTv = text("", DIM, 11.5f, false);
        statusTv.setPadding(dp(6), dp(12), dp(6), dp(4));
        root.addView(statusTv);

        TextView credit = text("Designed by Mohamed Ibrahim © 2027\nVersion " + VERSION, DIM, 11, false);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(10), 0, dp(10));
        root.addView(credit);

        setContentView(sv);
        sv.setOnApplyWindowInsetsListener((v, ins) -> { v.setPadding(0, ins.getSystemWindowInsetTop(), 0, ins.getSystemWindowInsetBottom()); return ins; });
        syncUi(false);

        // staggered entrance
        for (int i = 0; i < cards.size(); i++) {
            View c = cards.get(i);
            c.setAlpha(0f);
            c.setTranslationY(dp(36));
            c.animate().alpha(1f).translationY(0).setStartDelay(80L + i * 70L).setDuration(420).setInterpolator(new DecelerateInterpolator()).start();
        }
        if (Engine.on) startEq();
        ui.postDelayed(() -> doCheck(false), 3000);
    }

    void add(LinearLayout root, View card, int topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, topMargin, 0, 0);
        root.addView(card, lp);
        cards.add(card);
    }

    void stylePresetBtn() {
        presetBtn.setText("Preset: " + Engine.preset + "  ▾");
        presetBtn.setTextColor(Color.WHITE);
        presetBtn.setTextSize(14);
        presetBtn.setPadding(dp(20), dp(9), dp(20), dp(9));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.rgb(38, 38, 38));
        g.setCornerRadius(dp(24));
        presetBtn.setBackground(g);
    }

    void syncUi(boolean animate) {
        masterSwitch.set(Engine.on, animate);
        for (int i = 0; i < 10; i++) { eqView.target[i] = Engine.bands[i]; if (!animate) eqView.shown[i] = Engine.bands[i]; }
        dBass.setVal(Engine.bass, animate);
        dBoost.setVal(Engine.boost, animate);
        dVirt.setVal(Engine.virt, animate);
        eqView.enable = Engine.on ? 1f : 0.35f;
        stylePresetBtn();
        updateVolume();
        updateStatus();
        eqView.invalidate();
    }

    void updateVolume() {
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        volSlider.setValue(am.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) max);
    }

    @Override protected void onResume() { super.onResume(); if (volSlider != null) updateVolume(); }

    void updateStatus() {
        if (!Engine.on) { statusTv.setText("Equalizer is off."); return; }
        String s = "Equalizer is on. ";
        s += EqService.globalOk ? "System-wide effect attached." : "This phone did not accept a system-wide effect, so it only works for apps that share their audio session, and in the test player.";
        s += " Apps connected: " + Math.max(0, Engine.fxs.size() - (Engine.fxs.containsKey(0) ? 1 : 0)) + ".";
        statusTv.setText(s);
    }

    void masterChanged() {
        Engine.on = masterSwitch.on;
        eqView.enable = Engine.on ? 1f : 0.35f;
        eqView.invalidate();
        Engine.save(this);
        if (Engine.on) startEq();
        else { Engine.apply(); stopService(new Intent(this, EqService.class)); }
        ui.postDelayed(this::updateStatus, 400);
    }

    void startEq() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 5);
        try { startForegroundService(new Intent(this, EqService.class)); } catch (Throwable t) { Toast.makeText(this, "Could not start the service", Toast.LENGTH_LONG).show(); }
        ui.postDelayed(this::updateStatus, 600);
    }


    void paramsChanged() {
        Engine.bass = dBass.val;
        Engine.boost = dBoost.val;
        Engine.virt = dVirt.val;
        stylePresetBtn();
        Engine.save(this);
        Engine.apply();
    }

    void choosePreset() {
        final String[] names = PRESET_NAMES;
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Preset").setItems(names, (x, i) -> {
            if (PRESETS[i] == null) return;
            applyPreset(i);
        }).create();
        d.show();
    }

    void applyPreset(int idx) {
        final float[] from = eqView.shown.clone();
        final float[] to = PRESETS[idx];
        Engine.preset = PRESET_NAMES[idx];
        if (presetAnim != null) presetAnim.cancel();
        presetAnim = ValueAnimator.ofFloat(0f, 1f);
        presetAnim.setDuration(520);
        presetAnim.setInterpolator(new OvershootInterpolator(0.9f));
        presetAnim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            for (int i = 0; i < 10; i++) { eqView.shown[i] = from[i] + (to[i] - from[i]) * t; }
            eqView.invalidate();
        });
        presetAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                for (int i = 0; i < 10; i++) { eqView.shown[i] = to[i]; Engine.bands[i] = to[i]; }
                eqView.invalidate();
            }
        });
        for (int i = 0; i < 10; i++) Engine.bands[i] = to[i];
        presetAnim.start();
        stylePresetBtn();
        if (!Engine.on) { masterSwitch.set(true, true); masterChanged(); }
        Engine.save(this);
        Engine.apply();
    }

    // ---------------- test player ----------------

    String readPerm() { return android.os.Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE; }

    void pickSong() {
        if (checkSelfPermission(readPerm()) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{readPerm()}, 9);
            return;
        }
        new Thread(() -> {
            final java.util.List<long[]> ids = new java.util.ArrayList<>();
            final java.util.List<String> names = new java.util.ArrayList<>();
            try (android.database.Cursor c = getContentResolver().query(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    new String[]{android.provider.MediaStore.Audio.Media._ID, android.provider.MediaStore.Audio.Media.TITLE, android.provider.MediaStore.Audio.Media.ARTIST},
                    android.provider.MediaStore.Audio.Media.DURATION + ">1000", null, "title COLLATE NOCASE ASC")) {
                while (c != null && c.moveToNext()) {
                    String ar = c.getString(2);
                    String t = c.getString(1) == null ? "Unknown" : c.getString(1);
                    ids.add(new long[]{c.getLong(0)});
                    names.add((ar == null || ar.equals("<unknown>")) ? t : t + " - " + ar);
                }
            } catch (Exception ignored) {}
            ui.post(() -> showSongDialog(ids, names));
        }, "songs").start();
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] p, int[] g) {
        super.onRequestPermissionsResult(rc, p, g);
        if (rc == 9 && g.length > 0 && g[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) pickSong();
    }

    void showSongDialog(final java.util.List<long[]> ids, final java.util.List<String> names) {
        if (names.isEmpty()) { Toast.makeText(this, "No songs found on this phone", Toast.LENGTH_LONG).show(); return; }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);
        final android.widget.EditText q = new android.widget.EditText(this);
        q.setHint("Search");
        q.setSingleLine(true);
        box.addView(q);
        final android.widget.ListView lv = new android.widget.ListView(this);
        box.addView(lv, new LinearLayout.LayoutParams(-1, dp(380)));
        final java.util.List<Integer> idx = new java.util.ArrayList<>();
        final java.util.List<String> shown = new java.util.ArrayList<>();
        final android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(this, android.R.layout.simple_list_item_1, shown);
        lv.setAdapter(ad);
        final Runnable fill = () -> {
            String k = q.getText().toString().trim().toLowerCase(Locale.getDefault());
            idx.clear(); shown.clear();
            for (int i = 0; i < names.size(); i++) if (k.isEmpty() || names.get(i).toLowerCase(Locale.getDefault()).contains(k)) { idx.add(i); shown.add(names.get(i)); }
            ad.notifyDataSetChanged();
        };
        fill.run();
        q.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) { fill.run(); }
        });
        final AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Choose a song").setView(box).setNegativeButton("Cancel", null).create();
        lv.setOnItemClickListener((pa, v, pos, id) -> {
            dlg.dismiss();
            int i = idx.get(pos);
            startTest(android.content.ContentUris.withAppendedId(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, ids.get(i)[0]), names.get(i));
        });
        dlg.show();
    }

    void startTest(Uri u, String name) {
        stopTest();
        try {
            mp = new MediaPlayer();
            mp.setDataSource(this, u);
            mp.prepare();
            mp.setLooping(true);
            testSession = mp.getAudioSessionId();
            boolean ok = Engine.attach(testSession);
            testName.setText((ok ? "Playing: " : "Effect refused on the player: ") + name);
            mp.start();
            testBtn.setText("Pause");
        } catch (Exception e) {
            testName.setText("Could not play that song.");
            mp = null;
        }
    }

    void toggleTest() {
        if (mp == null) { Toast.makeText(this, "Choose a song first", Toast.LENGTH_SHORT).show(); return; }
        try {
            if (mp.isPlaying()) { mp.pause(); testBtn.setText("Play"); } else { mp.start(); testBtn.setText("Pause"); }
        } catch (Exception ignored) {}
    }

    void stopTest() {
        if (mp != null) { try { mp.release(); } catch (Exception ignored) {} mp = null; }
        if (testSession > 0) { Engine.release(testSession); testSession = -1; }
        testBtn.setText("Play");
    }

    @Override protected void onDestroy() { stopTest(); super.onDestroy(); }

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
                c.setRequestProperty("User-Agent", "mvolume");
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
                        if (!tag.startsWith("mvolume-v") || j.optBoolean("draft")) continue;
                        String ver = tag.substring("mvolume-v".length());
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
                c.setRequestProperty("User-Agent", "mvolume");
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
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.mvolume.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("Could not open the installer: " + e.getMessage()).setPositiveButton("OK", null).show();
                }
            });
        }, "download").start();
    }
}
