package com.mdibrahim.mblocker;

import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** The ON/OFF pill: fill colour animates, a ripple spreads from the touch point. */
public class PowerButton extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float fill = 0f;          // 0 = off, 1 = on
    private float ripple = -1f;       // -1 = idle, else 0..1
    private float rx = 0f, ry = 0f;
    private String label = "TURN ON";
    private boolean busy = false;

    public PowerButton(Context c) {
        super(c);
        setClickable(true);
        setFocusable(true);
    }

    public PowerButton(Context c, AttributeSet attrs) {
        super(c, attrs);
        setClickable(true);
        setFocusable(true);
    }

    public PowerButton(Context c, AttributeSet attrs, int defStyle) {
        super(c, attrs, defStyle);
        setClickable(true);
        setFocusable(true);
    }

    public void setLabel(String s) {
        label = s;
        invalidate();
    }

    public String label() {
        return label;
    }

    public void setFill(float f) {
        fill = Math.max(0f, Math.min(1f, f));
        invalidate();
    }

    public float fill() {
        return fill;
    }

    /** Smoothly moves the pill between the off and on look. */
    public void animateTo(final boolean on) {
        ValueAnimator a = ValueAnimator.ofFloat(fill, on ? 1f : 0f);
        a.setDuration(320);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator an) {
                Object v = an.getAnimatedValue();
                setFill(v instanceof Float ? (Float) v : (on ? 1f : 0f));
            }
        });
        a.start();
    }

    public void rippleAt(float x, float y) {
        rx = x;
        ry = y;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(520);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator an) {
                Object v = an.getAnimatedValue();
                ripple = v instanceof Float ? (Float) v : -1f;
                invalidate();
            }
        });
        a.start();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            rippleAt(e.getX(), e.getY());
        }
        return super.onTouchEvent(e);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float r = h / 2f;
        rect.set(0, 0, w, h);

        int baseR = 18, baseG = 0, baseB = 0;
        int onR = 148, onG = 0, onB = 0;
        int cr = (int) (baseR + (onR - baseR) * fill);
        int cg = (int) (baseG + (onG - baseG) * fill);
        int cb = (int) (baseB + (onB - baseB) * fill);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(cr, cg, cb));
        c.drawRoundRect(rect, r, r, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.6f));
        paint.setColor(Color.rgb(148, 0, 0));
        c.drawRoundRect(rect, r, r, paint);

        if (ripple >= 0f) {
            float maxR = (float) Math.hypot(w, h) * 0.6f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb((int) (70 * (1f - ripple)), 255, 255, 255));
            c.save();
            c.clipRect(rect);
            c.drawCircle(rx, ry, maxR * ripple, paint);
            c.restore();
        }

        text.setColor(Color.WHITE);
        text.setTextSize(dp(15));
        text.setFakeBoldText(true);
        text.setTextAlign(Paint.Align.CENTER);
        float ty = h / 2f - (text.descent() + text.ascent()) / 2f;
        c.drawText(label, w / 2f, ty, text);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
