package com.mdibrahim.pharaoh;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.HashMap;
import java.util.Random;

/** Pixel renderer: everything is drawn in a 480x270 virtual screen scaled up by an integer factor. */
public class Px {
    public static final int VW = 480, VH = 270;

    public int devW = 480, devH = 270, scale = 1, ox = 0, oy = 0;
    /** exact device scale, integer whenever the surface is big enough to keep pixels square */
    public float sf = 1f;
    public Canvas c;
    public final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** sprites get their own paint: a rectA glow must never leave its alpha on the hero */
    private final Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
    public float camX = 0, camY = 0;
    public float zoom = 1f;
    public float shake = 0;
    public final Random rnd = new Random(7);

    private final HashMap<String, Bitmap> cache = new HashMap<String, Bitmap>();

    public Px() {
        p.setAntiAlias(false);
        p.setFilterBitmap(false);
        sp.setAntiAlias(false);
        sp.setFilterBitmap(false);
        sp.setAlpha(255);
    }

    public void begin(Canvas cv, int w, int h) {
        c = cv;
        devW = w; devH = h;
        float s = Math.min(w / (float) VW, h / (float) VH);
        if (s >= 1f) s = (float) Math.floor(s);   // integer upscale stays crisp
        if (s <= 0f) s = 1f;
        sf = s;
        scale = Math.max(1, Math.round(s));
        ox = Math.round((w - VW * s) / 2f);
        oy = Math.round((h - VH * s) / 2f);
        cv.drawColor(0xFF0B0709);
        cv.save();
        cv.translate(ox, oy);
        cv.scale(s, s);
        cv.clipRect(0, 0, VW, VH);
        if (shake > 0.4f) {
            cv.translate((rnd.nextFloat() - 0.5f) * shake, (rnd.nextFloat() - 0.5f) * shake);
        }
    }

    /**
     * Menu backdrop: cover the whole surface (the letterbox included), nearest sampling.
     * Draws outside the virtual-screen clip, so the caller must finish with clipVirtual().
     */
    public void fullBleed(Bitmap b) {
        if (b == null || c == null) return;
        int bw = b.getWidth(), bh = b.getHeight();
        float s = Math.max(devW / (float) bw, devH / (float) bh);
        float si = (float) Math.ceil(s);
        if (si - s < 0.15f) s = si;   // snap to a whole factor when it costs almost no crop: square pixels
        if (s < 0.05f) s = 0.05f;
        int dw = Math.round(bw * s), dh = Math.round(bh * s);
        int dx = (devW - dw) / 2, dy = (devH - dh) / 2;
        c.restore();                  // step outside the clip begin() set
        srcR.set(0, 0, bw, bh);
        dstR.set(dx, dy, dx + dw, dy + dh);
        sp.setAlpha(255);
        c.drawBitmap(b, srcR, dstR, sp);
    }

    /** darkening band across the whole surface, in device pixels, clamped to the surface */
    public void bandDev(int dy0, int dy1, int a0, int a1) {
        if (c == null) return;
        int y0 = Math.max(0, Math.min(devH, dy0)), y1 = Math.max(0, Math.min(devH, dy1));
        if (y1 <= y0) return;
        int n = y1 - y0;
        for (int i = 0; i < n; i++) {
            int a = a0 + (a1 - a0) * i / Math.max(1, n - 1);
            p.setColor((a & 0xFF) << 24);
            c.drawRect(0, y0 + i, devW, y0 + i + 1, p);
        }
    }

    /** put the virtual-screen clip back after a fullBleed() */
    public void clipVirtual() {
        c.save();
        c.translate(ox, oy);
        c.scale(sf, sf);
        c.clipRect(0, 0, VW, VH);
    }

    public void end() {
        c.restore();
    }

    public void clear(int col) {
        p.setColor(col);
        c.drawRect(0, 0, VW, VH, p);
    }

    // ---------- rectangles in world space (camera applied) ----------

    public void rect(float x, float y, float w, float h, int col) {
        p.setColor(col);
        int dx = Math.round((x - camX) * zoom), dy = Math.round((y - camY) * zoom);
        c.drawRect(dx, dy, dx + Math.max(1, Math.round(w * zoom)), dy + Math.max(1, Math.round(h * zoom)), p);
    }

    public void rectA(float x, float y, float w, float h, int col, int alpha) {
        int a = (col >>> 24) * alpha / 255;
        p.setColor((col & 0xFFFFFF) | (a << 24));
        int dx = Math.round((x - camX) * zoom), dy = Math.round((y - camY) * zoom);
        c.drawRect(dx, dy, dx + Math.max(1, Math.round(w * zoom)), dy + Math.max(1, Math.round(h * zoom)), p);
    }

    /** rectangle in screen space, camera ignored */
    public void ui(float x, float y, float w, float h, int col) {
        p.setColor(col);
        c.drawRect(Math.round(x), Math.round(y), Math.round(x) + w, Math.round(y) + h, p);
    }

    public void uiA(float x, float y, float w, float h, int col, int alpha) {
        int a = (col >>> 24) * alpha / 255;
        p.setColor((col & 0xFFFFFF) | (a << 24));
        c.drawRect(Math.round(x), Math.round(y), Math.round(x) + w, Math.round(y) + h, p);
    }

    public void uiCircle(float x, float y, float r, int col) {
        p.setColor(col);
        c.drawCircle(x, y, r, p);
    }

    public void uiFrame(float x, float y, float w, float h, int col, int th) {
        ui(x, y, w, th, col);
        ui(x, y + h - th, w, th, col);
        ui(x, y, th, h, col);
        ui(x + w - th, y, th, h, col);
    }

    public void line(float x1, float y1, float x2, float y2, int col, float w) {
        p.setColor(col);
        p.setStrokeWidth(w);
        p.setStyle(Paint.Style.FILL);
        c.drawLine((x1 - camX) * zoom, (y1 - camY) * zoom, (x2 - camX) * zoom, (y2 - camY) * zoom, p);
    }

    public void circle(float x, float y, float r, int col) {
        p.setColor(col);
        c.drawCircle((x - camX) * zoom, (y - camY) * zoom, r * zoom, p);
    }

    /** snaps a world x to the device pixel grid so a sprite's parts never drift against each other */
    public float snapX(float x) { return camX + Math.round((x - camX) * zoom) / zoom; }

    public float snapY(float y) { return camY + Math.round((y - camY) * zoom) / zoom; }

    // ---------- text ----------

    public void text(String s, float x, float y, int col, float size, Paint.Align al) {
        if (s == null || s.length() == 0) return;
        p.setColor(col);
        p.setTextSize(size);
        p.setTextAlign(al);
        p.setAntiAlias(false);
        c.drawText(s, Math.round(x), Math.round(y), p);
    }

    public void textC(String s, float cx, float y, int col, float size) {
        text(s, cx, y, col, size, Paint.Align.CENTER);
    }

    public void textShadow(String s, float x, float y, int col, int shadow, float size, Paint.Align al) {
        text(s, x + Math.max(1, size / 8), y + Math.max(1, size / 8), shadow, size, al);
        text(s, x, y, col, size, al);
    }

    public void textShadowC(String s, float cx, float y, int col, int shadow, float size) {
        textShadow(s, cx, y, col, shadow, size, Paint.Align.CENTER);
    }

    /** outlined centered text: dark stroke around every letter so it reads over any art */
    public void textOutlineC(String s, float cx, float y, int col, int outline, float size) {
        float o = Math.max(1, size / 7);
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++) {
                if (dx == 0 && dy == 0) continue;
                text(s, cx + dx * o, y + dy * o, outline, size, Paint.Align.CENTER);
            }
        text(s, cx, y, col, size, Paint.Align.CENTER);
    }

    public float textWidth(String s, float size) {
        p.setTextSize(size);
        p.setTextAlign(Paint.Align.LEFT);
        return p.measureText(s);
    }

    /** how many wrapped lines para() would draw for this text, so a caller can centre the block */
    public int paraLines(String s, float maxW, float size) {
        String[] words = s.split(" ");
        StringBuilder line = new StringBuilder();
        int n = 0;
        for (String w : words) {
            String tryLine = line.length() == 0 ? w : line + " " + w;
            if (textWidth(tryLine, size) > maxW && line.length() > 0) {
                n++;
                line = new StringBuilder(w);
            } else {
                line = new StringBuilder(tryLine);
            }
        }
        if (line.length() > 0) n++;
        return n;
    }

    /** draws text wrapped to a max width, returns the y after the last line */
    public float para(String s, float x, float y, float maxW, int col, float size, float lh) {
        String[] words = s.split(" ");
        StringBuilder line = new StringBuilder();
        float cy = y;
        for (String w : words) {
            String tryLine = line.length() == 0 ? w : line + " " + w;
            if (textWidth(tryLine, size) > maxW && line.length() > 0) {
                text(line.toString(), x, cy, col, size, Paint.Align.RIGHT);
                cy += lh;
                line = new StringBuilder(w);
            } else {
                line = new StringBuilder(tryLine);
            }
        }
        if (line.length() > 0) {
            text(line.toString(), x, cy, col, size, Paint.Align.RIGHT);
            cy += lh;
        }
        return cy;
    }

    // ---------- sprites ----------

    public Bitmap bake(String key, int[] px, int w, int h) {
        Bitmap b = cache.get(key);
        if (b != null) return b;
        b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                b.setPixel(x, y, px[y * w + x]);
        cache.put(key, b);
        return b;
    }

    private final android.graphics.Rect srcR = new android.graphics.Rect();
    private final android.graphics.Rect dstR = new android.graphics.Rect();

    public void spr(Bitmap b, float x, float y, boolean flip) {
        spr(b, x, y, b.getWidth(), b.getHeight(), flip);
    }

    public void spr(Bitmap b, float x, float y, float w, float h, boolean flip) {
        // same grid as rect(): whole virtual pixels, so a sprite can never drift against the world
        int dx = Math.round((x - camX) * zoom), dy = Math.round((y - camY) * zoom);
        int dw = Math.max(1, Math.round(w * zoom)), dh = Math.max(1, Math.round(h * zoom));
        srcR.set(0, 0, b.getWidth(), b.getHeight());
        dstR.set(dx, dy, dx + dw, dy + dh);
        sp.setAlpha(255);
        if (!flip) {
            c.drawBitmap(b, srcR, dstR, sp);
        } else {
            c.save();
            c.translate(dx + dw, dy);
            c.scale(-1, 1);
            dstR.set(0, 0, dw, dh);
            c.drawBitmap(b, srcR, dstR, sp);
            c.restore();
        }
    }

    public void uiSpr(Bitmap b, float x, float y, float w, float h) {
        int dx = Math.round(x), dy = Math.round(y);
        int dw = Math.round(w), dh = Math.round(h);
        srcR.set(0, 0, b.getWidth(), b.getHeight());
        dstR.set(dx, dy, dx + dw, dy + dh);
        sp.setAlpha(255);
        c.drawBitmap(b, srcR, dstR, sp);
    }

    public int rgb(int r, int g, int b) {
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int mul(int col, float f) {
        int a = col >>> 24;
        int r = Math.min(255, (int) (((col >> 16) & 255) * f));
        int g = Math.min(255, (int) (((col >> 8) & 255) * f));
        int b = Math.min(255, (int) ((col & 255) * f));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int mix(int c1, int c2, float t) {
        int r = (int) (((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
        int g = (int) (((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
        int b = (int) ((c1 & 255) * (1 - t) + (c2 & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
