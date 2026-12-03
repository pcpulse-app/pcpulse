package com.mdibrahim.maabar;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/** drawing in a fixed 360 x 640 space, scaled and centred on whatever screen we get */
public class Px {
    public static final float VW = 360f, VH = 640f;
    public final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final Paint txtD = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final Paint txtP = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF rr = new RectF();
    public Canvas c;
    public float zoom = 1f, ox = 0, oy = 0;
    public Typeface font, disp, head;

    public void begin(Canvas cv, int w, int h) {
        c = cv;
        zoom = Math.min(w / VW, h / VH);
        ox = (w - VW * zoom) / 2f;
        oy = (h - VH * zoom) / 2f;
        cv.save();
        cv.translate(ox, oy);
        cv.scale(zoom, zoom);
        txt.setTypeface(disp == null ? font : disp);
        txtD.setTypeface(head == null ? font : head);
        txtP.setTypeface(font);
    }

    public void end() { c.restore(); }

    public void rect(float x, float y, float w, float h, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawRect(x, y, x + w, y + h, p);
    }

    public void rrect(float x, float y, float w, float h, float r, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        rr.set(x, y, x + w, y + h);
        c.drawRoundRect(rr, r, r, p);
    }

    public void frame(float x, float y, float w, float h, float r, int col, float sw) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(col);
        p.setStrokeWidth(sw);
        rr.set(x, y, x + w, y + h);
        c.drawRoundRect(rr, r, r, p);
        p.setStyle(Paint.Style.FILL);
    }

    public void circle(float x, float y, float r, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawCircle(x, y, r, p);
    }

    public void ring(float x, float y, float r, int col, float sw) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(col);
        p.setStrokeWidth(sw);
        c.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.FILL);
    }

    public void oval(float x, float y, float w, float h, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        rr.set(x, y, x + w, y + h);
        c.drawOval(rr, p);
    }

    public void tri(float x1, float y1, float x2, float y2, float x3, float y3, int col) {
        android.graphics.Path pa = new android.graphics.Path();
        pa.moveTo(x1, y1);
        pa.lineTo(x2, y2);
        pa.lineTo(x3, y3);
        pa.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawPath(pa, p);
    }

    public void line(float x1, float y1, float x2, float y2, int col, float sw) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(col);
        p.setStrokeWidth(sw);
        c.drawLine(x1, y1, x2, y2, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** text is drawn in device space so it keeps its metrics at any zoom */
    void drawT(Paint pa, String s, float x, float y, float size, int col, Paint.Align al) {
        pa.setColor(col);
        pa.setTextSize(size * zoom);
        pa.setTextAlign(al);
        c.save();
        c.translate(x, y);
        c.scale(1f / zoom, 1f / zoom);
        c.drawText(s, 0, 0, pa);
        c.restore();
    }

    float measure(Paint pa, String s, float size) {
        pa.setTextAlign(Paint.Align.LEFT);
        pa.setTextSize(size * zoom);
        return pa.measureText(s) / zoom;
    }

    // body text: clean sans (Arabic + digits)
    public void text(String s, float x, float y, float size, int col) { drawT(txt, s, x, y, size, col, Paint.Align.LEFT); }
    public void textC(String s, float x, float y, float size, int col) { drawT(txt, s, x - width(s, size) / 2f, y, size, col, Paint.Align.LEFT); }
    public void textR(String s, float x, float y, float size, int col) { drawT(txt, s, x - width(s, size), y, size, col, Paint.Align.LEFT); }
    public float width(String s, float size) { return measure(txt, s, size); }

    // headlines: kufi
    public void dtextC(String s, float x, float y, float size, int col) { drawT(txtD, s, x - dwidth(s, size) / 2f, y, size, col, Paint.Align.LEFT); }
    public float dwidth(String s, float size) { return measure(txtD, s, size); }
    public void dtextFitC(String s, float x, float y, float size, float maxW, int col) {
        float z = size;
        while (z > 6f && dwidth(s, z) > maxW) z -= 0.5f;
        dtextC(s, x, y, z, col);
    }

    // latin bits: pixel face
    public void ptextC(String s, float x, float y, float size, int col) { drawT(txtP, s, x - measure(txtP, s, size) / 2f, y, size, col, Paint.Align.LEFT); }

    public void textShadowC(String s, float x, float y, float size, int col, int shadow) {
        textShadowC(s, x, y, size, col, shadow, size * 0.06f);
    }

    public void textShadowC(String s, float x, float y, float size, int col, int shadow, float off) {
        textC(s, x + off, y + off * 1.2f, size, shadow);
        textC(s, x, y, size, col);
    }

    /** draw text shrunk until it fits the given width */
    public void textFitC(String s, float x, float y, float size, float maxW, int col) {
        float z = size;
        while (z > 5f && width(s, z) > maxW) z -= 0.5f;
        textC(s, x, y, z, col);
    }

    // ---- display face for headlines (the pixel face overlaps above ~16px) ----
}
