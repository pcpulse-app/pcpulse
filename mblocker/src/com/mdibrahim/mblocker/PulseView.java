package com.mdibrahim.mblocker;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** The protection circle: soft rings that pulse outward while the blocker is on. */
public class PulseView extends View {

    static final int RED = Color.rgb(148, 0, 0);

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shield = new Path();
    private float phase = 0f;
    private float flash = 0f;
    private boolean active = false;
    private boolean paused = false;
    private ValueAnimator pulse;

    public PulseView(Context c) {
        super(c);
    }

    public PulseView(Context c, AttributeSet attrs) {
        super(c, attrs);
    }

    public PulseView(Context c, AttributeSet attrs, int defStyle) {
        super(c, attrs, defStyle);
    }

    public void setActive(boolean on) {
        active = on;
        if (on) startPulse(); else stopPulse();
        invalidate();
    }

    public boolean isActive() {
        return active;
    }

    public void pause() {
        paused = true;
        stopPulse();
    }

    public void resume() {
        paused = false;
        if (active) startPulse();
    }

    private void startPulse() {
        if (paused || pulse != null) return;
        pulse = ValueAnimator.ofFloat(0f, 1f);
        pulse.setDuration(2200);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setInterpolator(new LinearInterpolator());
        pulse.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                Object v = a.getAnimatedValue();
                phase = v instanceof Float ? (Float) v : 0f;
                invalidate();
            }
        });
        pulse.start();
    }

    private void stopPulse() {
        if (pulse != null) {
            pulse.cancel();
            pulse = null;
        }
    }

    /** A short bright pulse, used when a request gets blocked. */
    public void flash() {
        ValueAnimator a = ValueAnimator.ofFloat(1f, 0f);
        a.setDuration(520);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator an) {
                Object v = an.getAnimatedValue();
                flash = v instanceof Float ? (Float) v : 0f;
                invalidate();
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator an) {
                flash = 0f;
                invalidate();
            }
        });
        a.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f, cy = h / 2f;
        float base = Math.min(w, h) * 0.30f;

        if (active) {
            for (int i = 0; i < 3; i++) {
                float p = (phase + i / 3f) % 1f;
                float r = base * (1f + p * 0.85f);
                int alpha = (int) (78 * (1f - p));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.6f));
                paint.setColor(Color.argb(Math.max(0, alpha), 148, 0, 0));
                c.drawCircle(cx, cy, r, paint);
            }
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active ? Color.rgb(24, 0, 0) : Color.rgb(13, 13, 13));
        c.drawCircle(cx, cy, base, paint);

        if (flash > 0f) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb((int) (90 * flash), 148, 0, 0));
            c.drawCircle(cx, cy, base, paint);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2.4f));
        paint.setColor(active ? RED : Color.rgb(84, 84, 84));
        c.drawCircle(cx, cy, base, paint);

        // shield
        float s = base * 0.72f;
        shield.reset();
        shield.moveTo(cx, cy - s * 0.78f);
        shield.lineTo(cx + s * 0.62f, cy - s * 0.46f);
        shield.lineTo(cx + s * 0.62f, cy + s * 0.10f);
        shield.quadTo(cx, cy + s * 0.92f, cx - s * 0.62f, cy + s * 0.10f);
        shield.lineTo(cx - s * 0.62f, cy - s * 0.46f);
        shield.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active ? Color.rgb(148, 0, 0) : Color.rgb(46, 46, 46));
        c.drawPath(shield, paint);

        if (active) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3.2f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(Color.WHITE);
            c.drawLine(cx - s * 0.30f, cy + s * 0.02f, cx - s * 0.06f, cy + s * 0.28f, paint);
            c.drawLine(cx - s * 0.06f, cy + s * 0.28f, cx + s * 0.36f, cy - s * 0.30f, paint);
            paint.setStrokeCap(Paint.Cap.BUTT);
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
