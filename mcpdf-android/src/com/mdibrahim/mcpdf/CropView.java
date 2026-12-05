package com.mdibrahim.mcpdf;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** The photo with four draggable corners. */
public class CropView extends View {

    public interface Listener { void onQuadChanged(float[] quad); }

    private Bitmap bmp;
    private final float[] qx = new float[4], qy = new float[4];
    private final RectF dst = new RectF();
    private final Paint dim = new Paint();
    private final Paint edge = new Paint();
    private final Paint handle = new Paint();
    private final Paint handleIn = new Paint();
    private final Path path = new Path();
    private int dragging = -1;
    private Listener listener;
    private final float density;

    public CropView(Context c, AttributeSet a) {
        super(c, a);
        density = c.getResources().getDisplayMetrics().density;
        dim.setColor(0x99000000);
        dim.setStyle(Paint.Style.FILL);
        edge.setColor(0xFFFFFFFF);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(2.2f * density);
        edge.setAntiAlias(true);
        handle.setColor(0xFF940000);
        handle.setStyle(Paint.Style.FILL);
        handle.setAntiAlias(true);
        handleIn.setColor(Color.WHITE);
        handleIn.setStyle(Paint.Style.FILL);
        handleIn.setAntiAlias(true);
    }

    public void setListener(Listener l) { listener = l; }

    public void setBitmap(Bitmap b) {
        bmp = b;
        invalidate();
    }

    public void setQuad(float[] q) {
        for (int i = 0; i < 4; i++) { qx[i] = q[i * 2]; qy[i] = q[i * 2 + 1]; }
        invalidate();
    }

    public float[] getQuad() {
        float[] q = new float[8];
        for (int i = 0; i < 4; i++) { q[i * 2] = qx[i]; q[i * 2 + 1] = qy[i]; }
        return q;
    }

    private void layoutBitmap() {
        if (bmp == null) return;
        float vw = getWidth(), vh = getHeight();
        float scale = Math.min(vw / bmp.getWidth(), vh / bmp.getHeight());
        float w = bmp.getWidth() * scale, h = bmp.getHeight() * scale;
        dst.set((vw - w) / 2f, (vh - h) / 2f, (vw + w) / 2f, (vh + h) / 2f);
    }

    private float toViewX(float bx) { return dst.left + bx * dst.width() / bmp.getWidth(); }
    private float toViewY(float by) { return dst.top + by * dst.height() / bmp.getHeight(); }

    @Override
    protected void onDraw(Canvas c) {
        if (bmp == null) return;
        layoutBitmap();
        c.drawBitmap(bmp, null, dst, null);

        path.reset();
        for (int i = 0; i < 4; i++) {
            float x = toViewX(qx[i]), y = toViewY(qy[i]);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();

        // dim everything outside the sheet
        Path outside = new Path();
        outside.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        outside.op(path, Path.Op.DIFFERENCE);
        c.drawPath(outside, dim);
        c.drawPath(path, edge);

        for (int i = 0; i < 4; i++) {
            float x = toViewX(qx[i]), y = toViewY(qy[i]);
            float r = 13 * density;
            c.drawCircle(x, y, r, handle);
            c.drawCircle(x, y, r * 0.45f, handleIn);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (bmp == null) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                float bx = (e.getX() - dst.left) * bmp.getWidth() / dst.width();
                float by = (e.getY() - dst.top) * bmp.getHeight() / dst.height();
                float best = 1e9f; int which = -1;
                for (int i = 0; i < 4; i++) {
                    float d = (float) Math.hypot(bx - qx[i], by - qy[i]);
                    if (d < best) { best = d; which = i; }
                }
                float limit = 70 * density * bmp.getWidth() / dst.width();
                if (best <= limit) { dragging = which; getParent().requestDisallowInterceptTouchEvent(true); return true; }
                return false;
            }
            case MotionEvent.ACTION_MOVE: {
                if (dragging < 0) return false;
                float bx = (e.getX() - dst.left) * bmp.getWidth() / dst.width();
                float by = (e.getY() - dst.top) * bmp.getHeight() / dst.height();
                qx[dragging] = Math.max(0, Math.min(bmp.getWidth() - 1, bx));
                qy[dragging] = Math.max(0, Math.min(bmp.getHeight() - 1, by));
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (dragging < 0) return false;
                dragging = -1;
                if (listener != null) listener.onQuadChanged(getQuad());
                return true;
            }
        }
        return false;
    }
}
