package com.mdibrahim.hisn;

import android.graphics.Canvas;
import android.graphics.Typeface;
import java.util.ArrayList;

public class Ui {
    public interface Store { int getInt(String k, int d); void putInt(String k, int v); }
    public interface Host { void vibrate(int ms); }

    static final int HOME = 0, READ = 1;
    static final float HEADER = 172f, ROW = 62f, BAR = 64f;

    public final Px g = new Px();
    public int W = 0, H = 0;
    float t;
    public int screen = HOME;
    int chapter = 0;
    float homeScroll = 0, readScroll = 0, homeVel = 0, readVel = 0;
    float downY = 0, lastY = 0, downX = 0;
    long lastT = 0;
    int dragKind = -1;          // 0 = scroll, 1 = tap candidate
    boolean moved = false;

    // per chapter layout
    int[] counts = new int[0];
    float[] cardY = new float[0], cardH = new float[0];
    String[][] cardLines = new String[0][];
    float contentH = 0;

    Store store;
    Host host;

    public Ui(Store s, Host h) { store = s; host = h; }

    public void setFonts(Typeface body, Typeface bodyBold, Typeface kufi, Typeface kufiReg, Typeface display) {
        g.naskh = body; g.naskhBold = bodyBold; g.kufi = kufi; g.kufiReg = kufiReg; g.amiri = display;
        // set the paints now too: restore() wraps text before the first frame does
        g.txt.setTypeface(body == null ? Typeface.DEFAULT : body);
        g.txtK.setTypeface(kufi == null ? Typeface.DEFAULT_BOLD : kufi);
        g.txtA.setTypeface(display == null ? Typeface.DEFAULT : display);
    }

    public void resize(int w, int h) { W = w; H = h; }

    public void save() { store.putInt("chapter", chapter); store.putInt("screen", screen); }

    public void restore() {
        chapter = Math.max(0, Math.min(Data.TITLES.length - 1, store.getInt("chapter", 0)));
        screen = store.getInt("screen", HOME) == READ ? READ : HOME;
        layoutChapter();
    }

    // ---------------------------------------------------------------- helpers
    static String ar(int n) {
        char[] d = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};
        String s = Integer.toString(n);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) b.append(d[s.charAt(i) - '0']);
        return b.toString();
    }

    void open(int ch) {
        chapter = ch;
        screen = READ;
        readScroll = 0; readVel = 0;
        layoutChapter();
        save();
    }

    void layoutChapter() {
        String[] items = Data.ITEMS[chapter];
        int[] rep = Data.REPEAT[chapter];
        counts = new int[items.length];
        cardY = new float[items.length];
        cardH = new float[items.length];
        cardLines = new String[items.length][];
        float y = 0;
        float textW = Px.VW - 24 - 32;          // card inset + padding
        for (int i = 0; i < items.length; i++) {
            String[] lines = g.wrap(items[i], 18f, textW);
            cardLines[i] = lines;
            float h = lines.length * 30 + 66;
            cardY[i] = y;
            cardH[i] = h;
            y += h + 10;
        }
        contentH = y;
    }

    // ---------------------------------------------------------------- input
    public void touch(int action, float sx, float sy) {
        float z = g.zoom <= 0 ? 1f : g.zoom;
        float x = (sx - g.ox) / z, y = (sy - g.oy) / z;
        long now = System.currentTimeMillis();
        if (action == 0) {
            downY = lastY = y; downX = x; moved = false;
            homeVel = 0; readVel = 0;
            lastT = now;
        } else if (action == 1) {
            float dy = y - lastY;
            if (Math.abs(y - downY) > 6) moved = true;
            if (moved) {
                if (screen == HOME) homeScroll = clamp(homeScroll - dy, 0, maxHome());
                else readScroll = clamp(readScroll - dy, 0, maxRead());
                float dt = Math.max(1, now - lastT) / 1000f;
                if (screen == HOME) homeVel = -dy / dt; else readVel = -dy / dt;
            }
            lastY = y; lastT = now;
        } else if (action == 2) {
            if (!moved) tap(x, y);
        }
    }

    static final float FOOT = 62f;
    float maxHome() { return Math.max(0, Data.TITLES.length * ROW + FOOT - (Px.VH - HEADER)); }
    float maxRead() { return Math.max(0, contentH - (Px.VH - 92 - BAR)); }

    static float clamp(float v, float a, float b) { return v < a ? a : (v > b ? b : v); }

    void tap(float x, float y) {
        if (screen == HOME) {
            if (y < HEADER) return;
            int i = (int) ((y - HEADER + homeScroll) / ROW);
            if (i >= 0 && i < Data.TITLES.length) open(i);
        } else {
            if (y < 92) { back(); return; }
            if (y > Px.VH - BAR) {
                if (x < Px.VW / 3f) next(1);
                else if (x > Px.VW * 2 / 3f) next(-1);
                else { screen = HOME; save(); }
                return;
            }
            int i = hitCard(y - 92 + readScroll);
            if (i >= 0) {
                counts[i]++;
                if (counts[i] > Data.REPEAT[chapter][i]) counts[i] = 0;
                if (host != null) host.vibrate(counts[i] == Data.REPEAT[chapter][i] ? 18 : 8);
            }
        }
    }

    int hitCard(float y) {
        for (int i = 0; i < cardY.length; i++)
            if (y >= cardY[i] && y <= cardY[i] + cardH[i]) return i;
        return -1;
    }

    void back() { screen = HOME; save(); }

    public boolean onBack() {
        if (screen == READ) { back(); return true; }
        return false;
    }

    void next(int d) {
        int c = chapter + d;
        if (c < 0 || c >= Data.TITLES.length) return;
        chapter = c;
        readScroll = 0; readVel = 0;
        layoutChapter();
        save();
    }

    // ---------------------------------------------------------------- update
    public void update(float dt) {
        if (dt > 0.1f) dt = 0.1f;
        t += dt;
        if (screen == HOME) {
            if (homeVel != 0) {
                homeScroll = clamp(homeScroll + homeVel * dt, 0, maxHome());
                homeVel *= Math.pow(0.02f, dt);
                if (Math.abs(homeVel) < 4) homeVel = 0;
            }
        } else {
            if (readVel != 0) {
                readScroll = clamp(readScroll + readVel * dt, 0, maxRead());
                readVel *= Math.pow(0.02f, dt);
                if (Math.abs(readVel) < 4) readVel = 0;
            }
        }
    }

    // ---------------------------------------------------------------- render
    public void render(Canvas c) {
        if (W == 0) return;
        g.begin(c, W, H);
        g.rect(0, 0, Px.VW, Px.VH, Art.WHITE);
        if (screen == HOME) drawHome();
        else drawRead();
        g.end();
    }

    void drawHome() {
        // header plate
        g.rect(0, 0, Px.VW, HEADER, Art.CREAM);
        Art.pattern(g, 0, 0, Px.VW, HEADER, 0x14C8A24A, 44);
        Art.arch(g, Px.VW / 2f, 18, 196, 118, Art.GOLD_L, 1.6f);
        g.star(Px.VW / 2f, 26, 5.5f, 8, 0.45f, Art.GOLD);
        g.atextC("حصن المسلم", Px.VW / 2f, 90, 34, Art.TEAL);
        g.textC("أذكار وأدعية من السنة النبوية", Px.VW / 2f, 118, 11, Art.MUTED);
        Art.divider(g, Px.VW / 2f, 142, 200);
        g.textC("مِنْ كِتَابِ حِصْنِ الْمُسْلِمِ — ١٣٢ بابًا", Px.VW / 2f, 159, 9, 0xAA9A7A2E);
        g.rect(0, HEADER - 1, Px.VW, 1, Art.LINE);

        g.c.save();
        g.c.clipRect(0, HEADER, Px.VW, Px.VH);
        float top = HEADER - homeScroll;
        for (int i = 0; i < Data.TITLES.length; i++) {
            float y = top + i * ROW;
            if (y > Px.VH || y + ROW < HEADER) continue;
            boolean odd = i % 2 == 1;
            g.rect(0, y, Px.VW, ROW, odd ? Art.PAPER : Art.WHITE);
            g.line(76, y + ROW - 0.5f, Px.VW - 12, y + ROW - 0.5f, Art.LINE, 0.8f);
            Art.badge(g, Px.VW - 34, y + ROW / 2, 15.5f, ar(i + 1), true);
            g.ktextFitR(Data.TITLES[i], Px.VW - 62, y + 27, 14.5f, Px.VW - 62 - 30, Art.INK);
            int n = Data.ITEMS[i].length;
            g.textR(ar(n) + " " + (n == 1 ? "ذكر" : "أذكار"), Px.VW - 62, y + 45, 10f, Art.MUTED);
            // chevron pointing left (forward in RTL)
            g.line(26, y + ROW / 2 - 5, 21, y + ROW / 2, Art.GOLD_D, 1.6f);
            g.line(21, y + ROW / 2, 26, y + ROW / 2 + 5, Art.GOLD_D, 1.6f);
            if (i == Data.TITLES.length - 1) {
                float fy = y + ROW;
                Art.divider(g, Px.VW / 2f, fy + 16, 150);
                g.atextC("Designed by Mohamed Ibrahim \u00A9 2027", Px.VW / 2f, fy + 40, 10, Art.MUTED);
            }
        }
        g.c.restore();
        // bottom fade
        g.rect(0, Px.VH - 14, Px.VW, 14, 0xFFFFFFFF);
    }

    void drawRead() {
        // header
        g.rect(0, 0, Px.VW, 92, Art.CREAM);
        Art.pattern(g, 0, 0, Px.VW, 92, 0x12C8A24A, 44);
        g.rect(0, 91, Px.VW, 1, Art.LINE);
        g.ktextFitC(Data.TITLES[chapter], Px.VW / 2f, 40, 17, Px.VW - 120, Art.TEAL);
        g.textC(ar(chapter + 1) + " من " + ar(Data.TITLES.length), Px.VW / 2f, 62, 10.5f, Art.MUTED);
        Art.divider(g, Px.VW / 2f, 76, 150);
        // back chevron on the right
        g.line(Px.VW - 26, 30, Px.VW - 19, 38, Art.GOLD_D, 2f);
        g.line(Px.VW - 19, 38, Px.VW - 26, 46, Art.GOLD_D, 2f);

        // cards
        g.c.save();
        g.c.clipRect(0, 92, Px.VW, Px.VH - BAR);
        float top = 92 - readScroll;
        for (int i = 0; i < cardY.length; i++) {
            float y = top + cardY[i];
            if (y > Px.VH - BAR || y + cardH[i] < 92) continue;
            drawCard(i, y);
        }
        g.c.restore();

        // bottom bar
        g.rect(0, Px.VH - BAR, Px.VW, BAR, Art.WHITE);
        g.rect(0, Px.VH - BAR, Px.VW, 1, Art.LINE);
        pill(20, Px.VH - BAR + 14, 96, 36, "التالي", chapter + 1 < Data.TITLES.length);
        pill(Px.VW - 116, Px.VH - BAR + 14, 96, 36, "السابق", chapter > 0);
        pill(Px.VW / 2f - 44, Px.VH - BAR + 14, 88, 36, "الفهرس", true);
    }

    void pill(float x, float y, float w, float h, String label, boolean on) {
        g.rrect(x, y, w, h, h / 2, on ? Art.TEAL_PALE : 0xFFF4F2EC);
        g.frame(x, y, w, h, h / 2, on ? Art.TEAL_L : Art.LINE, 1.2f);
        g.ktextC(label, x + w / 2, y + h / 2 + 5, 13, on ? Art.TEAL : Art.MUTED);
    }

    void drawCard(int i, float y) {
        int rep = Data.REPEAT[chapter][i];
        boolean done = counts[i] >= rep;
        float x = 12, w = Px.VW - 24, h = cardH[i];
        g.rrect(x, y + 1.5f, w, h, 14, 0x0F000000);
        g.rrect(x, y, w, h, 14, done ? 0xFFFFF8E4 : Art.PAPER);
        g.frame(x, y, w, h, 14, done ? Art.GOLD : Art.LINE, done ? 1.6f : 1f);
        if (done) {
            g.star(x + 10, y + 10, 3.2f, 4, 0.42f, Art.GOLD);
            g.star(x + w - 10, y + 10, 3.2f, 4, 0.42f, Art.GOLD);
            g.star(x + 10, y + h - 10, 3.2f, 4, 0.42f, Art.GOLD);
            g.star(x + w - 10, y + h - 10, 3.2f, 4, 0.42f, Art.GOLD);
        }
        float ty = y + 38;
        for (String ln : cardLines[i]) {
            g.textR(ln, x + w - 16, ty, 18, Art.INK);
            ty += 30;
        }
        // footer row, right under the last line
        float cy = y + h - 24;
        g.circle(x + 30, cy, 14, done ? Art.GOLD : Art.WHITE);
        g.ring(x + 30, cy, 14, done ? Art.GOLD : Art.GOLD_L, 1.4f);
        if (done) { g.line(x + 24, cy, x + 29, cy + 5, 0xFFFFFFFF, 2.2f); g.line(x + 29, cy + 5, x + 37, cy - 6, 0xFFFFFFFF, 2.2f); }
        else g.ktextC(ar(rep - counts[i]), x + 30, cy + 4.5f, 12, Art.TEAL);
        if (rep > 1) {
            g.rrect(x + w - 66, cy - 12, 50, 24, 12, Art.TEAL_PALE);
            g.textC("× " + ar(rep), x + w - 41, cy + 4.5f, 11, Art.TEAL);
        }
    }
}
