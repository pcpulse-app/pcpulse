package com.mdibrahim.minvoice;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;

/** draws in page points (A4 = 595 x 842); the scale shrinks it for an on-screen preview */
public class Pg {
    public Canvas c;
    public float sc = 1f;
    public Typeface reg, bold;
    public android.graphics.Bitmap logo;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF rr = new RectF();

    public Pg() { reg = Typeface.DEFAULT; bold = Typeface.DEFAULT_BOLD; }

    public void begin(Canvas cv, float scale) {
        c = cv; sc = scale;
        cv.save();
        cv.scale(scale, scale);
    }

    public void end() { if (c != null) c.restore(); }

    public float w(String s, float size, boolean b) {
        t.setTypeface(b ? (bold == null ? Typeface.DEFAULT_BOLD : bold) : (reg == null ? Typeface.DEFAULT : reg));
        t.setTextSize(size);
        return t.measureText(s == null ? "" : s);
    }

    public void txt(String s, float x, float y, float size, boolean b, int col) {
        if (s == null || s.isEmpty() || c == null) return;
        t.setTypeface(b ? (bold == null ? Typeface.DEFAULT_BOLD : bold) : (reg == null ? Typeface.DEFAULT : reg));
        t.setTextSize(size);
        t.setColor(col);
        t.setTextAlign(Paint.Align.LEFT);
        c.drawText(s, x, y, t);
    }

    public void txtR(String s, float x, float y, float size, boolean b, int col) {
        txt(s, x - w(s, size, b), y, size, b, col);
    }

    public void txtC(String s, float cx, float y, float size, boolean b, int col) {
        txt(s, cx - w(s, size, b) / 2f, y, size, b, col);
    }

    /** single line, cut with an ellipsis when it does not fit */
    public void ell(String s, float x, float y, float size, float maxW, boolean b, int col) {
        if (s == null || s.isEmpty()) return;
        if (w(s, size, b) <= maxW) { txt(s, x, y, size, b, col); return; }
        String cut = s;
        while (cut.length() > 1 && w(cut + "\u2026", size, b) > maxW) cut = cut.substring(0, cut.length() - 1);
        txt(cut.trim() + "\u2026", x, y, size, b, col);
    }

    public void ellR(String s, float x, float y, float size, float maxW, boolean b, int col) {
        if (s == null || s.isEmpty()) return;
        if (w(s, size, b) <= maxW) { txtR(s, x, y, size, b, col); return; }
        String cut = s;
        while (cut.length() > 1 && w(cut + "\u2026", size, b) > maxW) cut = cut.substring(0, cut.length() - 1);
        txtR(cut.trim() + "\u2026", x, y, size, b, col);
    }

    public String[] wrap(String s, float size, float maxW, boolean b) {
        if (s == null) s = "";
        ArrayList<String> out = new ArrayList<String>();
        for (String para : s.split("\n")) {
            if (para.trim().isEmpty()) { out.add(""); continue; }
            String[] words = para.trim().split("\\s+");
            StringBuilder cur = new StringBuilder();
            for (String word : words) {
                String cand = cur.length() == 0 ? word : cur + " " + word;
                if (w(cand, size, b) <= maxW || cur.length() == 0) {
                    cur.setLength(0);
                    cur.append(cand);
                } else {
                    out.add(cur.toString());
                    cur.setLength(0);
                    cur.append(word);
                }
            }
            if (cur.length() > 0) out.add(cur.toString());
        }
        if (out.isEmpty()) out.add("");
        return out.toArray(new String[0]);
    }

    public void img(android.graphics.Bitmap b, float x, float y, float w, float h) {
        if (b == null || c == null) return;
        p.setStyle(Paint.Style.FILL);
        p.setFilterBitmap(true);
        c.save();
        c.translate(x, y);
        c.scale(w / b.getWidth(), h / b.getHeight());
        c.drawBitmap(b, 0, 0, p);
        c.restore();
    }

    public void rect(float x, float y, float w, float h, int col) {
        if (c == null) return;
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawRect(x, y, x + w, y + h, p);
    }

    public void rrect(float x, float y, float w, float h, float r, int col) {
        if (c == null) return;
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        rr.set(x, y, x + w, y + h);
        c.drawRoundRect(rr, r, r, p);
    }

    public void frame(float x, float y, float w, float h, float r, int col, float sw) {
        if (c == null) return;
        p.setStyle(Paint.Style.STROKE);
        p.setColor(col);
        p.setStrokeWidth(sw);
        rr.set(x + sw / 2, y + sw / 2, x + w - sw / 2, y + h - sw / 2);
        c.drawRoundRect(rr, r, r, p);
        p.setStyle(Paint.Style.FILL);
    }

    public void line(float x1, float y1, float x2, float y2, int col, float sw) {
        if (c == null) return;
        p.setStyle(Paint.Style.STROKE);
        p.setColor(col);
        p.setStrokeWidth(sw);
        c.drawLine(x1, y1, x2, y2, p);
        p.setStyle(Paint.Style.FILL);
    }
}
