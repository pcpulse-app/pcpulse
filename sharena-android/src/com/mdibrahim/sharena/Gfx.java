package com.mdibrahim.sharena;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Drawing helpers and the street projection. */
public class Gfx {
    public Canvas c;
    public Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    public Path path = new Path();
    public RectF rf = new RectF();
    public Typeface ar, lat;
    public float W, H, u, cx, hz, gy, LW, time, dist;
    public static final float WALLX = 2.45f;

    // cached glow shaders (radius 100, centre 0,0)
    static final int[] GLOW_COL = {0xFFFFE9A0, 0xFFFFFFFF, 0xFF6FC3FF, 0xFFFF5A4A, 0xFF8CFF9A, 0xFFFFB347, 0xFF000000};
    Shader[] glows = new Shader[GLOW_COL.length];

    public void init(float w, float h) {
        W = w; H = h; u = w / 804f;
        cx = w / 2f;
        hz = h * 0.30f;
        gy = h * 0.855f;
        LW = w * 0.285f;
        for (int i = 0; i < GLOW_COL.length; i++) {
            int col = GLOW_COL[i] & 0xFFFFFF;
            glows[i] = new RadialGradient(0, 0, 100, new int[]{0xFF000000 | col, (0x88 << 24) | col, (0x30 << 24) | col, col}, new float[]{0f, 0.28f, 0.62f, 1f}, Shader.TileMode.CLAMP);
        }
    }

    // ----- projection -----
    public float s(float d) { return 1f / (1f + d * 0.055f); }
    public float py(float s) { return hz + (gy - hz) * s; }
    public float px(float lane, float s) { return cx + lane * LW * s; }

    // ----- helpers -----
    public static int mix(int a, int b, float t) {
        if (t <= 0) return a;
        if (t >= 1) return b;
        int aa = (int) (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t);
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.argb(aa, r, g, bl);
    }

    public static int alpha(int c, float a) {
        return (c & 0xFFFFFF) | (Math.max(0, Math.min(255, (int) (a * 255))) << 24);
    }

    public static int shade(int c, float k) { // k<1 darker, >1 lighter
        int r = Math.min(255, (int) (Color.red(c) * k)), g = Math.min(255, (int) (Color.green(c) * k)), b = Math.min(255, (int) (Color.blue(c) * k));
        return Color.argb(Color.alpha(c), r, g, b);
    }

    public static float hash(int n) {
        n = (n << 13) ^ n;
        int x = (n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff;
        return x / 2147483647f;
    }

    public void fillMode(int color) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
    }

    public void rect(float l, float t, float r, float b, int color) {
        fillMode(color);
        c.drawRect(l, t, r, b, p);
    }

    public void rrect(float l, float t, float r, float b, float rad, int color) {
        fillMode(color);
        rf.set(l, t, r, b);
        c.drawRoundRect(rf, rad, rad, p);
    }

    public void circ(float x, float y, float r, int color) {
        fillMode(color);
        c.drawCircle(x, y, r, p);
    }

    public void oval(float l, float t, float r, float b, int color) {
        fillMode(color);
        rf.set(l, t, r, b);
        c.drawOval(rf, p);
    }

    public void poly(int color, float... xy) {
        fillMode(color);
        path.reset();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        c.drawPath(path, p);
    }

    public void line(float x1, float y1, float x2, float y2, float w, int color) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(w);
        p.setColor(color);
        c.drawLine(x1, y1, x2, y2, p);
        p.setStyle(Paint.Style.FILL);
    }

    public void strokePath(Path pa, float w, int color) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(w);
        p.setColor(color);
        c.drawPath(pa, p);
        p.setStyle(Paint.Style.FILL);
    }

    public void fillPath(Path pa, int color) {
        fillMode(color);
        c.drawPath(pa, p);
    }

    public void glow(float x, float y, float r, int kind, float a) {
        if (a <= 0.01f || r < 1) return;
        p.setStyle(Paint.Style.FILL);
        p.setShader(glows[kind]);
        p.setAlpha((int) (Math.min(1f, a) * 255));
        c.save();
        c.translate(x, y);
        c.scale(r / 100f, r / 100f);
        c.drawCircle(0, 0, 100, p);
        c.restore();
        p.setShader(null);
        p.setAlpha(255);
    }

    public void vgrad(float l, float t, float r, float b, int top, int bottom) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(new android.graphics.LinearGradient(0, t, 0, b, top, bottom, Shader.TileMode.CLAMP));
        p.setAlpha(255);
        c.drawRect(l, t, r, b, p);
        p.setShader(null);
    }

    public void text(String s, float x, float y, float size, int color, Paint.Align al, boolean arabic) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(arabic ? ar : lat);
        p.setTextSize(size);
        p.setTextAlign(al);
        p.setColor(color);
        c.drawText(s, x, y, p);
    }

    /** Text in local (scaled) units. */
    public void ltext(String s, float x, float y, float size, int color, Paint.Align al, boolean arabic) {
        c.save();
        c.scale(0.01f, 0.01f);
        text(s, x * 100, y * 100, size * 100, color, al, arabic);
        c.restore();
    }

    /** Outlined text: outer stroke, optional inner stroke, fill. */
    public void textOutline(String s, float x, float y, float size, int fill, int outer, float outerW, int inner, float innerW, Paint.Align al, boolean arabic) {
        p.setShader(null);
        p.setTypeface(arabic ? ar : lat);
        p.setTextSize(size);
        p.setTextAlign(al);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(outerW);
        p.setColor(outer);
        c.drawText(s, x, y, p);
        if (innerW > 0) {
            p.setStrokeWidth(innerW);
            p.setColor(inner);
            c.drawText(s, x, y, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(fill);
        c.drawText(s, x, y, p);
    }

    public float measure(String s, float size, boolean arabic) {
        p.setTypeface(arabic ? ar : lat);
        p.setTextSize(size);
        return p.measureText(s);
    }

    public Path heart(float cxp, float cyp, float r) {
        Path h = new Path();
        h.moveTo(cxp, cyp + r * 0.95f);
        h.cubicTo(cxp - r * 1.35f, cyp + r * 0.2f, cxp - r * 1.1f, cyp - r * 0.95f, cxp, cyp - r * 0.35f);
        h.cubicTo(cxp + r * 1.1f, cyp - r * 0.95f, cxp + r * 1.35f, cyp + r * 0.2f, cxp, cyp + r * 0.95f);
        h.close();
        return h;
    }
}
