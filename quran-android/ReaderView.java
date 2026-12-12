package com.mdibrahim.quran;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

public class ReaderView extends SurfaceView implements SurfaceHolder.Callback, Runnable {
    final Ui ui;
    static final long FRAME_NS = 16666667L;   // 60 frames a second
    volatile boolean running;
    Thread thread;

    public ReaderView(Context c, Ui u) {
        super(c);
        ui = u;
        getHolder().addCallback(this);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setKeepScreenOn(true);
    }

    @Override public void surfaceCreated(SurfaceHolder h) { start(); }

    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {
        synchronized (ui) { ui.resize(w, hh); }
    }

    @Override public void surfaceDestroyed(SurfaceHolder h) { stopLoop(); }

    void start() {
        if (running) return;
        running = true;
        thread = new Thread(this, "reader");
        thread.start();
    }

    void stopLoop() {
        running = false;
        if (thread != null) {
            try { thread.join(500); } catch (InterruptedException ignored) {}
            thread = null;
        }
    }

    @Override
    public void run() {
        long last = System.nanoTime(), next = last + FRAME_NS;
        while (running) {
            long now = System.nanoTime();
            float dt = (now - last) / 1e9f;
            last = now;
            Canvas c = null;
            try {
                c = android.os.Build.VERSION.SDK_INT >= 26 ? getHolder().lockHardwareCanvas() : getHolder().lockCanvas();
                if (c != null) {
                    synchronized (ui) {
                        if (ui.W > 0) {
                            ui.update(dt);
                            ui.render(c);
                        }
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) {
                    try { getHolder().unlockCanvasAndPost(c); } catch (Exception ignored) {}
                }
            }
            // keep an even frame rhythm: the drawing must not free-run faster than the screen
            long wait = next - System.nanoTime();
            if (wait > 1000000L) {
                try { Thread.sleep(wait / 1000000L, (int) (wait % 1000000L)); } catch (InterruptedException ignored) {}
            }
            next += FRAME_NS;
            if (next < System.nanoTime()) next = System.nanoTime() + FRAME_NS;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        synchronized (ui) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) ui.touch(0, e.getX(), e.getY());
            else if (a == MotionEvent.ACTION_MOVE) ui.touch(1, e.getX(), e.getY());
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) ui.touch(2, e.getX(), e.getY());
        }
        return true;
    }
}
