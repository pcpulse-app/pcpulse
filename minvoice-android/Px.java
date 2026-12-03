package com.mdibrahim.minvoice;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/** drawing in a fixed 360 x 640 space, scaled and centred on whatever screen we get */
public class Px {
    public static final float VW = 360f;
    public static float VH = 640f;
    public final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final Paint txtK = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final Paint txtQ = new Paint(Paint.ANTI_ALIAS_FLAG);
    public final Paint txtA = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF rr = new RectF();
    final Path path = new Path();
    public Canvas c;
    public float zoom = 1f, ox = 0, oy = 0;
    public Typeface quranFace, naskh, naskhBold, kufi, kufiReg, amiri;

    public void begin(Canvas cv, int w, int h) {
        c = cv;
        zoom = w / VW;
        VH = h / zoom;
        ox = 0; oy = 0;
        cv.save();
        cv.translate(ox, oy);
        cv.scale(zoom, zoom);
        txt.setTypeface(naskh == null ? Typeface.DEFAULT : naskh);
        txtQ.setTypeface(quranFace == null ? Typeface.DEFAULT : quranFace);
        txtK.setTypeface(kufi == null ? Typeface.DEFAULT_BOLD : kufi);
        txtA.setTypeface(amiri == null ? (kufi == null ? Typeface.DEFAULT_BOLD : kufi) : amiri);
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
        rr.set(x + sw / 2, y + sw / 2, x + w - sw / 2, y + h - sw / 2);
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

    public void line(float x1, float y1, float x2, float y2, int col, float sw) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(col);
        p.setStrokeWidth(sw);
        c.drawLine(x1, y1, x2, y2, p);
        p.setStyle(Paint.Style.FILL);
    }

    public void img(android.graphics.Bitmap b, float x, float y, float w, float h) {
        if (b == null || w <= 0 || h <= 0) return;
        Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG);
        ip.setFilterBitmap(true);
        c.save();
        c.translate(x, y);
        c.scale(w / b.getWidth(), h / b.getHeight());
        c.drawBitmap(b, 0, 0, ip);
        c.restore();
    }

    public void tri(float x1, float y1, float x2, float y2, float x3, float y3, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        path.reset();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        path.lineTo(x3, y3);
        path.close();
        c.drawPath(path, p);
    }

    public void arc(float cx, float cy, float r, float a0, float a1, int col, float sw) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(col);
        p.setStrokeWidth(sw);
        path.reset();
        int steps = Math.max(8, (int) (Math.abs(a1) / 4f));
        for (int i = 0; i <= steps; i++) {
            double a = Math.toRadians(a0 + a1 * i / (double) steps);
            float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
    }

    public void star(float cx, float cy, float r, int points, float inner, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        path.reset();
        for (int i = 0; i < points * 2; i++) {
            double a = -Math.PI / 2 + i * Math.PI / points;
            float rad = (i % 2 == 0) ? r : r * inner;
            float x = cx + (float) Math.cos(a) * rad, y = cy + (float) Math.sin(a) * rad;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
        c.drawPath(path, p);
    }

    void drawT(Paint pa, String s, float x, float y, float size, int col) {
        if (s == null || s.isEmpty()) return;
        pa.setColor(col);
        pa.setTextSize(size * zoom);
        pa.setTextAlign(Paint.Align.LEFT);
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

    // ASCII goes to the Amiri fallback face; the Arabic faces carry no Latin
    static final String FB_BODY;
    static final String FB_KUFI;
    static {
        StringBuilder b = new StringBuilder();
        for (char c = 0x20; c <= 0x7E; c++) b.append(c);
        FB_BODY = b.toString();
        FB_KUFI = FB_BODY;
    }

    static boolean inSet(String s, String set) {
        for (int i = 0; i < s.length(); i++) if (set.indexOf(s.charAt(i)) >= 0) return true;
        return false;
    }

    static String mirror(char ch) {
        switch (ch) {
            case '(': return ")";
            case ')': return "(";
            case '[': return "]";
            case ']': return "[";
        }
        return String.valueOf(ch);
    }

    float mixWidth(Paint pa, Paint fb, String set, String s, float size) {
        if (!inSet(s, set)) return measure(pa, s, size);
        float w = 0;
        int i = 0;
        while (i < s.length()) {
            boolean f = set.indexOf(s.charAt(i)) >= 0;
            int j = i;
            while (j < s.length() && (set.indexOf(s.charAt(j)) >= 0) == f) j++;
            w += measure(f ? fb : pa, s.substring(i, j), size);
            i = j;
        }
        return w;
    }

    void drawMix(Paint pa, Paint fb, String set, String s, float rightX, float y, float size, int col) {
        if (!inSet(s, set)) {
            drawT(pa, s, rightX - measure(pa, s, size), y, size, col);
            return;
        }
        float cur = rightX;
        int i = 0;
        while (i < s.length()) {
            boolean f = set.indexOf(s.charAt(i)) >= 0;
            int j = i;
            while (j < s.length() && (set.indexOf(s.charAt(j)) >= 0) == f) j++;
            String run = s.substring(i, j);
            if (f) {
                // ASCII run: draw as one left-to-right unit (no mirroring; the pen already moves right-to-left)
                float cw = measure(fb, run, size);
                drawT(fb, run, cur - cw, y, size, col);
                cur -= cw;
            } else {
                float rw = measure(pa, run, size);
                drawT(pa, run, cur - rw, y, size, col);
                cur -= rw;
            }
            i = j;
        }
    }

    public float qwidth(String s, float size) { return measure(txtQ, s, size); }
    public void qtextR(String s, float rightX, float y, float size, int col) { drawT(txtQ, s, rightX - measure(txtQ, s, size), y, size, col); }
    public void qtextC(String s, float cx, float y, float size, int col) { drawT(txtQ, s, cx - measure(txtQ, s, size) / 2f, y, size, col); }
    public float width(String s, float size) { return mixWidth(txt, txtA, FB_BODY, s, size); }
    public float kwidth(String s, float size) { return mixWidth(txtK, txtA, FB_KUFI, s, size); }

    public void text(String s, float x, float y, float size, int col) { drawMix(txt, txtA, FB_BODY, s, x + width(s, size), y, size, col); }
    public void textR(String s, float x, float y, float size, int col) { drawMix(txt, txtA, FB_BODY, s, x, y, size, col); }
    public void textC(String s, float cx, float y, float size, int col) { drawMix(txt, txtA, FB_BODY, s, cx + width(s, size) / 2f, y, size, col); }

    public float awidth(String s, float size) { return measure(txtA, s, size); }
    public void atextC(String s, float cx, float y, float size, int col) { drawT(txtA, s, cx - awidth(s, size) / 2f, y, size, col); }
    public void atextL(String s, float x, float y, float size, int col) { drawT(txtA, s, x, y, size, col); }
    public void atextR(String s, float x, float y, float size, int col) { drawT(txtA, s, x - awidth(s, size), y, size, col); }

    public void ktextR(String s, float x, float y, float size, int col) { drawMix(txtK, txtA, FB_KUFI, s, x, y, size, col); }
    public void ktextC(String s, float cx, float y, float size, int col) { drawMix(txtK, txtA, FB_KUFI, s, cx + kwidth(s, size) / 2f, y, size, col); }
    public void ktextFitR(String s, float x, float y, float size, float maxW, int col) {
        float z = size;
        while (z > 10f && kwidth(s, z) > maxW) z -= 0.25f;
        ktextR(s, x, y, z, col);
    }

    public void textFitR(String s, float x, float y, float size, float maxW, int col) {
        float z = size;
        while (z > 6f && width(s, z) > maxW) z -= 0.25f;
        textR(s, x, y, z, col);
    }

    public void ktextFitC(String s, float cx, float y, float size, float maxW, int col) {
        float z = size;
        while (z > 6f && kwidth(s, z) > maxW) z -= 0.5f;
        ktextC(s, cx, y, z, col);
    }

    /** word wrap for the body face */
    public String[] wrap(String s, float size, float maxW) {
        String[] words = s.split(" ");
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (String w : words) {
            String cand = cur.length() == 0 ? w : cur + " " + w;
            if (width(cand, size) <= maxW || cur.length() == 0) {
                cur.setLength(0);
                cur.append(cand);
            } else {
                out.add(cur.toString());
                cur.setLength(0);
                cur.append(w);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out.toArray(new String[0]);
    }
}
