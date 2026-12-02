package com.mdibrahim.measymessage;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    static final String VERSION = "1.0.0";
    static final int RED = Color.rgb(230, 57, 70);
    static final int RED_SOFT = Color.rgb(253, 236, 238);
    static final int INK = Color.rgb(17, 17, 17);
    static final int DIM = Color.rgb(120, 120, 120);
    static final int KEY = Color.rgb(244, 244, 246);
    static final String WA = "com.whatsapp", WB = "com.whatsapp.w4b";

    final Handler ui = new Handler(Looper.getMainLooper());
    SharedPreferences prefs;
    final StringBuilder num = new StringBuilder();
    TextView display, ccChip, hint;
    LinearLayout actions;
    Button btnWa, btnWb, btnAny;
    String cc = "20";

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    // ---------------- widgets ----------------

    /** Animated header icon: a message bubble sprinting with speed lines. */
    class RunIcon extends View {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float t;
        ValueAnimator va;
        RunIcon(Context c) {
            super(c);
            va = ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(1300);
            va.setRepeatCount(ValueAnimator.INFINITE);
            va.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); invalidate(); });
            va.start();
        }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); va.cancel(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), u = w / 100f;
            // red rounded tile
            p.setStyle(Paint.Style.FILL);
            p.setColor(RED);
            c.drawRoundRect(new RectF(0, 0, w, w), 22 * u, 22 * u, p);
            // bubble bobbing
            float bob = (float) Math.sin(t * 2 * Math.PI) * 2.2f * u;
            float lean = (float) Math.sin(t * 2 * Math.PI) * 2f;
            c.save();
            c.translate(0, bob);
            c.rotate(-4 + lean, w * 0.6f, w * 0.5f);
            p.setColor(Color.WHITE);
            c.drawRoundRect(new RectF(36 * u, 22 * u, 82 * u, 62 * u), 12 * u, 12 * u, p);
            Path tail = new Path();
            tail.moveTo(44 * u, 58 * u); tail.lineTo(40 * u, 74 * u); tail.lineTo(58 * u, 61 * u); tail.close();
            c.drawPath(tail, p);
            p.setColor(RED);
            for (int k = 0; k < 3; k++) {
                float s = 1f + 0.35f * (float) Math.sin((t * 2 - k * 0.25f) * Math.PI * 2 / 2);
                c.drawCircle((46 + k * 11) * u, 42 * u, 3.6f * u * Math.max(0.7f, s), p);
            }
            c.restore();
            // speed lines streaming left
            p.setColor(Color.WHITE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(4.5f * u);
            float[] ys = {34, 46, 58};
            for (int i = 0; i < 3; i++) {
                float ph = (t + i * 0.31f) % 1f;
                float x1 = 30 * u - ph * 20 * u;
                float len = 20 * u * (1f - ph * 0.7f);
                p.setAlpha((int) (255 * (1f - ph)));
                c.drawLine(x1 - len, ys[i] * u + bob, x1, ys[i] * u + bob, p);
            }
            p.setAlpha(255);
        }
    }

    /** Round modern keypad key. */
    class Key extends View {
        String label;
        int kind; // 0 digit/plus, 1 backspace
        float press; // 0..1
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ValueAnimator anim;
        Key(Context c, String label, int kind) {
            super(c);
            this.label = label;
            this.kind = kind;
            setHapticFeedbackEnabled(true);
        }
        void animatePress(float to) {
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(press, to);
            anim.setDuration(to > press ? 90 : 320);
            anim.addUpdateListener(a -> { press = (float) a.getAnimatedValue(); setScaleX(1f - 0.1f * press); setScaleY(1f - 0.1f * press); invalidate(); });
            if (to == 0) anim.setInterpolator(new OvershootInterpolator(2f));
            anim.start();
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f - dp(2);
            float cx = w / 2, cy = h / 2;
            p.setStyle(Paint.Style.FILL);
            p.setColor(blend(KEY, RED, press));
            c.drawCircle(cx, cy, r, p);
            int fg = blend(INK, Color.WHITE, press);
            p.setColor(fg);
            if (kind == 0) {
                p.setTextSize(r * 0.85f);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
                c.drawText(label, cx, cy + r * 0.3f, p);
            } else {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2.2f));
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                float s = r * 0.5f;
                Path pa = new Path();
                pa.moveTo(cx - s, cy); pa.lineTo(cx - s * 0.3f, cy - s * 0.65f); pa.lineTo(cx + s, cy - s * 0.65f);
                pa.lineTo(cx + s, cy + s * 0.65f); pa.lineTo(cx - s * 0.3f, cy + s * 0.65f); pa.close();
                c.drawPath(pa, p);
                c.drawLine(cx + s * 0.05f, cy - s * 0.25f, cx + s * 0.6f, cy + s * 0.25f, p);
                c.drawLine(cx + s * 0.6f, cy - s * 0.25f, cx + s * 0.05f, cy + s * 0.25f, p);
            }
        }
    }

    static int blend(int a, int b, float t) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    void pressify(final View v) {
        v.setOnTouchListener((x, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start(); break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    x.animate().scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(new OvershootInterpolator(3f)).start(); break;
            }
            return false;
        });
    }

    Button pill(String label, boolean filled) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(18), dp(11), dp(18), dp(11));
        b.setStateListAnimator(null);
        b.setTextColor(filled ? Color.WHITE : RED);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(30));
        if (filled) g.setColor(RED); else { g.setColor(Color.WHITE); g.setStroke(dp(1.5f), RED); }
        b.setBackground(g);
        pressify(b);
        return b;
    }

    // ---------------- UI ----------------

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("measy", MODE_PRIVATE);
        cc = prefs.getString("cc", "20");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setPadding(dp(20), dp(18), dp(20), dp(8));

        RunIcon icon = new RunIcon(this);
        root.addView(icon, new LinearLayout.LayoutParams(dp(76), dp(76)));
        TextView title = new TextView(this);
        title.setText("M Easy Message");
        title.setTextColor(INK);
        title.setTextSize(20);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(8), 0, 0);
        root.addView(title);
        TextView sub = new TextView(this);
        sub.setText("Chat on WhatsApp without saving the number");
        sub.setTextColor(DIM);
        sub.setTextSize(12);
        root.addView(sub);

        // number display
        FrameLayout dbox = new FrameLayout(this);
        display = new TextView(this);
        display.setTextColor(INK);
        display.setTextSize(30);
        display.setGravity(Gravity.CENTER);
        display.setSingleLine(true);
        dbox.addView(display, new FrameLayout.LayoutParams(-1, -1));
        hint = new TextView(this);
        hint.setText("Enter or paste a phone number");
        hint.setTextColor(Color.rgb(170, 170, 170));
        hint.setTextSize(16);
        hint.setGravity(Gravity.CENTER);
        dbox.addView(hint, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, dp(64));
        dl.setMargins(0, dp(10), 0, 0);
        root.addView(dbox, dl);

        // chips: country code + paste
        LinearLayout chips = new LinearLayout(this);
        chips.setGravity(Gravity.CENTER);
        ccChip = new TextView(this);
        styleChip(ccChip);
        ccChip.setOnClickListener(v -> askCountry());
        pressify(ccChip);
        Button paste = pill("Paste", false);
        paste.setTextSize(13);
        paste.setPadding(dp(18), dp(6), dp(18), dp(6));
        paste.setOnClickListener(v -> pasteNumber());
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
        cl.setMargins(0, 0, dp(10), 0);
        chips.addView(ccChip, cl);
        chips.addView(paste);
        root.addView(chips);
        updateChip();

        // action buttons
        actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        btnWa = pill("Open in WhatsApp", true);
        btnWb = pill("Open in WhatsApp Business", true);
        btnAny = pill("Choose app...", false);
        btnWa.setOnClickListener(v -> go(WA));
        btnWb.setOnClickListener(v -> go(WB));
        btnAny.setOnClickListener(v -> go(null));
        boolean hasWa = installed(WA), hasWb = installed(WB);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.setMargins(0, dp(5), 0, dp(5));
        if (hasWa) actions.addView(btnWa, bl);
        if (hasWb) actions.addView(btnWb, bl);
        actions.addView(btnAny, bl);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, -2);
        al.setMargins(0, dp(10), 0, dp(6));
        root.addView(actions, al);
        setActionsEnabled(false, false);

        // keypad
        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        String[][] rows = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"+", "0", "<"}};
        int idx = 0;
        for (String[] r : rows) {
            LinearLayout row = new LinearLayout(this);
            for (String k : r) {
                final Key key = new Key(this, k, k.equals("<") ? 1 : 0);
                key.setOnTouchListener((v, e) -> {
                    switch (e.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            key.animatePress(1f);
                            key.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                            if (key.kind == 1) { backspace(); ui.postDelayed(repeat, 450); }
                            else typed(key.label);
                            return true;
                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL:
                            ui.removeCallbacks(repeat);
                            key.animatePress(0f);
                            return true;
                    }
                    return true;
                });
                LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
                row.addView(key, kl);
                // entrance animation
                key.setAlpha(0f);
                key.setTranslationY(dp(30));
                key.animate().alpha(1f).translationY(0).setStartDelay(180 + idx * 35L).setDuration(380).setInterpolator(new DecelerateInterpolator()).start();
                idx++;
            }
            pad.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        root.addView(pad, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView credit = new TextView(this);
        credit.setText("Designed by Mohamed Ibrahim © 2027  ·  v" + VERSION);
        credit.setTextColor(DIM);
        credit.setTextSize(11);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(6), 0, dp(4));
        root.addView(credit);

        setContentView(root);
        refresh(false);
        // intro
        icon.setScaleX(0.4f); icon.setScaleY(0.4f); icon.setAlpha(0f);
        icon.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(600).setInterpolator(new OvershootInterpolator(2f)).start();
        ui.postDelayed(() -> doCheck(false), 3000);
    }

    final Runnable repeat = new Runnable() {
        @Override public void run() {
            if (num.length() > 0) { backspace(); ui.postDelayed(this, 60); }
        }
    };

    void styleChip(TextView t) {
        t.setTextColor(RED);
        t.setTextSize(13);
        t.setPadding(dp(14), dp(7), dp(14), dp(7));
        GradientDrawable g = new GradientDrawable();
        g.setColor(RED_SOFT);
        g.setCornerRadius(dp(30));
        t.setBackground(g);
    }

    void updateChip() { ccChip.setText("Country code +" + cc); }

    void askCountry() {
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(cc);
        e.setSelectAllOnFocus(true);
        e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(RED));
        e.setTextColor(INK);
        FrameLayout f = new FrameLayout(this);
        f.setPadding(dp(24), dp(12), dp(24), 0);
        f.addView(e);
        new AlertDialog.Builder(this)
                .setTitle("Country code")
                .setMessage("Used when a number starts with 0 (for example 01012345678 becomes +20 1012345678).")
                .setView(f)
                .setPositiveButton("Save", (x, y) -> {
                    String v = e.getText().toString().replaceAll("\\D", "");
                    if (!v.isEmpty()) { cc = v; prefs.edit().putString("cc", cc).apply(); updateChip(); refresh(false); }
                })
                .setNegativeButton("Cancel", null).show();
    }

    boolean installed(String pkg) {
        try { getPackageManager().getPackageInfo(pkg, 0); return true; } catch (Exception e) { return false; }
    }

    // ---------------- number logic ----------------

    void typed(String k) {
        if (num.length() >= 18) return;
        if (k.equals("+") && num.length() > 0) return;
        num.append(k);
        refresh(true);
    }

    void backspace() {
        if (num.length() > 0) { num.deleteCharAt(num.length() - 1); refresh(true); }
    }

    void pasteNumber() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        String s = "";
        if (cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence t = cm.getPrimaryClip().getItemAt(0).getText();
            if (t != null) s = t.toString();
        }
        boolean plus = s.trim().startsWith("+");
        String d = s.replaceAll("\\D", "");
        if (d.isEmpty()) { Toast.makeText(this, "No number in the clipboard", Toast.LENGTH_SHORT).show(); shake(); return; }
        if (d.length() > 18) d = d.substring(0, 18);
        num.setLength(0);
        num.append(plus ? "+" : "").append(d);
        refresh(true);
    }

    /** Full international digits for wa.me, or null if too short. */
    String international() {
        String s = num.toString();
        boolean plus = s.startsWith("+");
        String d = s.replaceAll("\\D", "");
        if (d.isEmpty()) return null;
        if (!plus) {
            if (d.startsWith("00")) d = d.substring(2);
            else if (d.startsWith("0")) d = cc + d.substring(1);
        }
        return d.length() >= 7 ? d : null;
    }

    void refresh(boolean animate) {
        String s = num.toString();
        hint.setVisibility(s.isEmpty() ? View.VISIBLE : View.GONE);
        display.setText(format(s));
        if (animate && !s.isEmpty()) {
            display.setScaleX(1.12f); display.setScaleY(1.12f);
            display.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(new OvershootInterpolator(2.5f)).start();
        }
        String full = international();
        setActionsEnabled(full != null, animate);
        if (full != null) display.setTextColor(INK); else display.setTextColor(INK);
    }

    String format(String s) {
        StringBuilder b = new StringBuilder();
        int cnt = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (Character.isDigit(ch)) { if (cnt > 0 && cnt % 4 == 0) b.append(' '); cnt++; }
            b.append(ch);
        }
        return b.toString();
    }

    boolean enabled;

    void setActionsEnabled(boolean on, boolean animate) {
        float a = on ? 1f : 0.35f;
        for (int i = 0; i < actions.getChildCount(); i++) {
            View v = actions.getChildAt(i);
            v.setEnabled(on);
            if (animate && on != enabled) {
                v.animate().alpha(a).translationY(0).setStartDelay(i * 60L).setDuration(280).start();
                if (on) { v.setTranslationY(dp(10)); v.animate().translationY(0).setStartDelay(i * 60L).setDuration(320).setInterpolator(new OvershootInterpolator(2f)).start(); }
            } else v.setAlpha(a);
        }
        enabled = on;
    }

    void shake() {
        display.animate().translationX(dp(10)).setDuration(60).withEndAction(() ->
                display.animate().translationX(-dp(10)).setDuration(90).withEndAction(() ->
                        display.animate().translationX(0).setDuration(90).start()).start()).start();
    }

    void go(String pkg) {
        String d = international();
        if (d == null) { shake(); return; }
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + d));
        try {
            if (pkg != null) { i.setPackage(pkg); startActivity(i); }
            else startActivity(Intent.createChooser(i, "Open with"));
        } catch (Exception e) {
            Toast.makeText(this, "Could not open that app", Toast.LENGTH_LONG).show();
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
                c.setRequestProperty("User-Agent", "measymessage");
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
                        if (!tag.startsWith("measy-v") || j.optBoolean("draft")) continue;
                        String ver = tag.substring("measy-v".length());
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
                c.setRequestProperty("User-Agent", "measymessage");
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
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.measymessage.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("Could not open the installer: " + e.getMessage()).setPositiveButton("OK", null).show();
                }
            });
        }, "download").start();
    }
}
