package com.mdibrahim.pharaoh;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {
    final Game game;
    volatile boolean running;
    Thread thread;

    public GameView(Context c, Game g) {
        super(c);
        game = g;
        getHolder().addCallback(this);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
    }

    @Override public void surfaceCreated(SurfaceHolder h) { start(); }

    @Override
    public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {
        synchronized (game) { game.resize(w, hh); }
    }

    @Override public void surfaceDestroyed(SurfaceHolder h) { stopLoop(); }

    void start() {
        if (running) return;
        running = true;
        thread = new Thread(this, "game");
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
        long last = System.nanoTime();
        while (running) {
            long now = System.nanoTime();
            float dt = (now - last) / 1e9f;
            last = now;
            Canvas c = null;
            try {
                c = android.os.Build.VERSION.SDK_INT >= 26 ? getHolder().lockHardwareCanvas() : getHolder().lockCanvas();
                if (c != null) {
                    synchronized (game) {
                        if (game.W > 0) {
                            game.update(dt);
                            game.render(c);
                        }
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) {
                    try { getHolder().unlockCanvasAndPost(c); } catch (Exception ignored) {}
                }
            }
            if (c == null) { try { Thread.sleep(16); } catch (InterruptedException ignored) {} }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        synchronized (game) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
                int i = e.getActionIndex();
                game.touch(0, e.getPointerId(i), e.getX(i), e.getY(i));
            } else if (a == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < e.getPointerCount(); i++) game.touch(1, e.getPointerId(i), e.getX(i), e.getY(i));
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_POINTER_UP) {
                int i = e.getActionIndex();
                game.touch(2, e.getPointerId(i), e.getX(i), e.getY(i));
            } else if (a == MotionEvent.ACTION_CANCEL) {
                for (int i = 0; i < e.getPointerCount(); i++) game.touch(2, e.getPointerId(i), -999, -999);
            }
        }
        return true;
    }
}
