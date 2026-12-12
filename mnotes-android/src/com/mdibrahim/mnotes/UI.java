package com.mdibrahim.mnotes;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class UI {
    /** Animations on. Tests turn this off so a screen renders in its finished state. */
    public static boolean anim = true;

    public static Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);
    public static Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    public static float dp(Context c, float v) { return v * c.getResources().getDisplayMetrics().density; }
    public static int ip(Context c, float v) { return Math.round(dp(c, v)); }

    public static GradientDrawable round(int fill, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(radius);
        return g;
    }

    public static GradientDrawable roundStroke(int fill, float radius, int stroke, float w) {
        GradientDrawable g = round(fill, radius);
        g.setStroke(Math.max(1, (int) w), stroke);
        return g;
    }

    /** A ripple that stays inside the view's own rounded shape. Without a mask the ripple is
     *  unbounded and paints a big circle across its neighbours, which is glaring on small keys. */
    public static Drawable ripple(int fill, float radius, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), round(fill, radius),
                round(0xFFFFFFFF, radius));
    }

    public static TextView text(Context c, CharSequence s, float sp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(ip(c, 3), 1f);
        return t;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static void pad(View v, float l, float t, float r, float b) {
        v.setPadding(ip(v.getContext(), l), ip(v.getContext(), t), ip(v.getContext(), r), ip(v.getContext(), b));
    }

    public static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    public static LinearLayout.LayoutParams lpm(Context c, int wDp, int hDp) {
        return new LinearLayout.LayoutParams(wDp < 0 ? wDp : ip(c, wDp), hDp < 0 ? hDp : ip(c, hDp));
    }

    public static View spacer(Context c, float h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, ip(c, h)));
        return v;
    }

    /** Press feedback: a soft scale plus the ripple already on the background. */
    public static void press(final View v) {
        if (!anim) return;
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    view.animate().scaleX(0.972f).scaleY(0.972f).setDuration(90).start();
                } else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                        || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                }
                return false;
            }
        });
    }

    public static void fadeUp(final View v, int delay, float fromDp) {
        if (!anim) { v.setAlpha(1f); v.setTranslationY(0f); return; }
        final float from = dp(v.getContext(), fromDp);
        v.setAlpha(0f);
        v.setTranslationY(from);
        v.animate().alpha(1f).translationY(0f).setStartDelay(delay)
                .setDuration(320).setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    public static void shake(final View v) {
        v.animate().cancel();
        float d = dp(v.getContext(), 9);
        v.animate().translationX(-d).setDuration(50)
                .withEndAction(new Runnable() { public void run() {
                    v.animate().translationX(d).setDuration(70).withEndAction(new Runnable() { public void run() {
                        v.animate().translationX(-d * 0.6f).setDuration(70).withEndAction(new Runnable() { public void run() {
                            v.animate().translationX(d * 0.4f).setDuration(70).withEndAction(new Runnable() { public void run() {
                                v.animate().translationX(0).setDuration(70).start();
                            }}).start();
                        }}).start();
                    }}).start();
                }}).start();
    }

    public static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    public static EditText input(Context c, String hint, boolean multi, boolean password) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(Palette.sub());
        e.setTextColor(Palette.ink());
        e.setTypeface(REG);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        e.setBackground(roundStroke(Palette.field(), ip(c, 14), Palette.line(), dp(c, 1)));
        pad(e, 14, 12, 14, 12);
        if (multi) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setGravity(Gravity.TOP | Gravity.START);
            e.setMinLines(4);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setSingleLine(true);
        }
        if (password) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            e.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        }
        return e;
    }

    /** A filled button whose whole row is tappable; returns the row. */
    public static LinearLayout buttonRow(Context c, String label, int fill, int textColor, int iconKind) {
        LinearLayout l = row(c);
        l.setGravity(Gravity.CENTER);
        l.setBackground(ripple(fill, ip(c, 16), Palette.alpha(0xFFFFFFFF, 0.22f)));
        pad(l, 18, 14, 18, 14);
        if (iconKind >= 0) {
            l.addView(new Icon(c, iconKind, textColor, 18));
            View s = new View(c);
            s.setLayoutParams(new LinearLayout.LayoutParams(ip(c, 8), 1));
            l.addView(s);
        }
        l.addView(text(c, label, 15, textColor, MED));
        press(l);
        return l;
    }

    public static Dialog sheet(Activity a, View body) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout wrap = new FrameLayout(a);
        GradientDrawable g = round(Palette.surf(), ip(a, 26));
        wrap.setBackground(g);
        wrap.addView(body, new FrameLayout.LayoutParams(-1, -2));
        d.setContentView(wrap);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.55f;
            w.setAttributes(lp);
        }
        return d;
    }

    public static Dialog center(Activity a, View body) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout wrap = new FrameLayout(a);
        wrap.setBackground(round(Palette.surf(), ip(a, 24)));
        int m = ip(a, 24);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(-1, -2);
        wrap.addView(body, flp);
        d.setContentView(wrap, new ViewGroup.LayoutParams(-1, -2));
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.55f;
            w.setAttributes(lp);
            w.getDecorView().setPadding(m, 0, m, 0);
        }
        return d;
    }

    public static LinearLayout dialogBody(Context c) {
        LinearLayout l = col(c);
        pad(l, 22, 22, 22, 18);
        l.setBackground(round(Palette.surf(), ip(c, 24)));
        return l;
    }

    /** A line that holds a title in any language: direction comes from the text itself,
     *  so Arabic and English both read correctly and nothing reorders around it. */
    public static TextView titleLine(Context c, String text) {
        TextView t = text(c, text, 16, Palette.ink(), MED);
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        t.setGravity(Gravity.START);
        t.setMaxLines(3);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    /** A URL or other left-to-right value: always laid out left to right. */
    public static TextView ltrLine(Context c, String text, float sp, int color) {
        TextView t = text(c, text, sp, color, REG);
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        t.setGravity(Gravity.START);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        return t;
    }

    public static TextView dialogTitle(Context c, String s) {
        TextView t = text(c, s, 18, Palette.ink(), MED);
        return t;
    }

    public static TextView dialogText(Context c, String s) {
        TextView t = text(c, s, 14, Palette.sub(), REG);
        t.setLineSpacing(ip(c, 4), 1f);
        return t;
    }

    public static LinearLayout dialogButtons(Context c) {
        LinearLayout r = row(c);
        r.setGravity(Gravity.END);
        r.setPadding(0, ip(c, 16), 0, 0);
        return r;
    }

    public static TextView flatButton(Context c, String label, int color) {
        TextView t = text(c, label, 14, color, MED);
        pad(t, 14, 10, 14, 10);
        t.setBackground(ripple(Color.TRANSPARENT, ip(c, 12), Palette.alpha(color, 0.14f)));
        press(t);
        return t;
    }

    public static int dividerColor() { return Palette.line(); }
}
