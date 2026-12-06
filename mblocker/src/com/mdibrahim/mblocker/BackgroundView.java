package com.mdibrahim.mblocker;

import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** A slow drift of faint dots behind everything, so the screen is never completely still. */
public class BackgroundView extends View {

    private static final int DOTS = 16;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] seedX = new float[DOTS];
    private final float[] seedY = new float[DOTS];
    private final float[] speed = new float[DOTS];
    private final float[] size = new float[DOTS];
    private float t = 0f;
    private float glow = 0.35f;
    private ValueAnimator anim;
    private boolean paused = false;

    public BackgroundView(Context c) {
        super(c);
        seed();
    }

    public BackgroundView(Context c, AttributeSet attrs) {
        super(c, attrs);
        seed();
    }

    public BackgroundView(Context c, AttributeSet attrs, int defStyle) {
        super(c, attrs, defStyle);
        seed();
    }

    private void seed() {
        for (int i = 0; i < DOTS; i++) {
            seedX[i] = (float) Math.random();
            seedY[i] = (float) Math.random();
            speed[i] = 0.4f + (float) Math.random() * 1.4f;
            size[i] = 0.8f + (float) Math.random() * 1.8f;
        }
    }

    public void setGlow(float g) {
        glow = g;
        invalidate();
    }

    public void pause() {
        paused = true;
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
    }

    public void resume() {
        paused = false;
        start();
    }

    public void start() {
        if (paused || anim != null) return;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(24000);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            private float last = -1f;

            public void onAnimationUpdate(ValueAnimator a) {
                Object v = a.getAnimatedValue();
                t = v instanceof Float ? (Float) v : 0f;
                // about 20 redraws a second is plenty for a slow drift
                if (last < 0f || Math.abs(t - last) > 0.0008f) {
                    last = t;
                    invalidate();
                }
            }
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < DOTS; i++) {
            float y = (seedY[i] + t * speed[i]) % 1f;
            float x = seedX[i] + (float) Math.sin((t * 6.283f + i) * 0.8f) * 0.02f;
            int alpha = (int) (26 * glow);
            paint.setColor(Color.argb(Math.max(0, alpha), 148, 0, 0));
            c.drawCircle(x * w, y * h, dp(size[i] * 2.2f), paint);
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
