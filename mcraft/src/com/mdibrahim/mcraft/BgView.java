package com.mdibrahim.mcraft;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;

import java.util.Random;

/**
 * The quiet backdrop: a few translucent blocks drifting upward. It ticks about 20 times a second
 * and stops completely when the screen is not showing, so it costs almost nothing.
 */
public class BgView extends View {

    private static final int COUNT = 9;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] x = new float[COUNT];
    private final float[] y = new float[COUNT];
    private final float[] size = new float[COUNT];
    private final float[] speed = new float[COUNT];
    private final int[] alpha = new int[COUNT];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random(7);
    private boolean ticking;
    private boolean seeded;

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!ticking) return;
            step();
            invalidate();
            handler.postDelayed(this, 50);
        }
    };

    public BgView(Context c) { super(c); }
    public BgView(Context c, AttributeSet a) { super(c, a); }
    public BgView(Context c, AttributeSet a, int d) { super(c, a, d); }

    private void seed(int w, int h) {
        for (int i = 0; i < COUNT; i++) {
            x[i] = rnd.nextFloat() * Math.max(1, w);
            y[i] = rnd.nextFloat() * Math.max(1, h);
            size[i] = 16 + rnd.nextFloat() * 34;
            speed[i] = 0.25f + rnd.nextFloat() * 0.5f;
            alpha[i] = 10 + rnd.nextInt(16);
        }
        seeded = true;
    }

    public void start() {
        if (ticking) return;
        ticking = true;
        handler.postDelayed(tick, 50);
    }

    public void stop() {
        ticking = false;
        handler.removeCallbacks(tick);
    }

    private void step() {
        int h = getHeight();
        int w = getWidth();
        if (!seeded || w == 0 || h == 0) return;
        for (int i = 0; i < COUNT; i++) {
            y[i] -= speed[i];
            if (y[i] < -size[i]) {
                y[i] = h + size[i];
                x[i] = rnd.nextFloat() * w;
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!seeded) seed(getWidth(), getHeight());
        for (int i = 0; i < COUNT; i++) {
            p.setStyle(Paint.Style.FILL);
            p.setColor((alpha[i] << 24) | 0x5EA83C);
            canvas.drawRect(x[i], y[i], x[i] + size[i], y[i] + size[i], p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor((Math.min(255, alpha[i] * 3) << 24) | 0x5EA83C);
            canvas.drawRect(x[i], y[i], x[i] + size[i], y[i] + size[i], p);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        start();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }
}
