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
 * A one-shot burst of little pixels, used when a detail screen opens. It runs for about half a
 * second and then stops completely: no timer, no invalidation, nothing left running.
 */
public class SparkView extends View {

    private static final int COUNT = 16;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] dx = new float[COUNT];
    private final float[] dy = new float[COUNT];
    private final float[] size = new float[COUNT];
    private final int[] shade = new int[COUNT];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private long startedAt;
    private boolean running;

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!running) return;
            if (System.currentTimeMillis() - startedAt > 620) {
                running = false;
                invalidate();
                return;
            }
            invalidate();
            handler.postDelayed(this, 33);
        }
    };

    public SparkView(Context c) { super(c); }
    public SparkView(Context c, AttributeSet a) { super(c, a); }
    public SparkView(Context c, AttributeSet a, int d) { super(c, a, d); }

    /** Fires a burst from the middle of the view. Cheap to call on every screen change. */
    public void burst() {
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < COUNT; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            float speed = (18f + rnd.nextFloat() * 34f) * d;
            dx[i] = (float) Math.cos(a) * speed;
            dy[i] = (float) Math.sin(a) * speed;
            size[i] = (2f + rnd.nextFloat() * 4f) * d;
            shade[i] = rnd.nextInt(3);
        }
        startedAt = System.currentTimeMillis();
        running = true;
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 16);
    }

    public boolean isRunning() {
        return running;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!running) return;
        float t = (System.currentTimeMillis() - startedAt) / 620f;
        if (t > 1f) t = 1f;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 3f;
        int alpha = (int) (255 * (1f - t));
        for (int i = 0; i < COUNT; i++) {
            int color = shade[i] == 0 ? Ui.GRASS : (shade[i] == 1 ? 0xFFB9E39A : 0xFF2E7D3B);
            p.setColor((alpha << 24) | (color & 0x00FFFFFF));
            float x = cx + dx[i] * t;
            float y = cy + dy[i] * t + 60f * t * t;
            float s = size[i] * (1f - t * 0.5f);
            canvas.drawRect(x, y, x + s, y + s, p);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        handler.removeCallbacks(tick);
        super.onDetachedFromWindow();
    }
}
