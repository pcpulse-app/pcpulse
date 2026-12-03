package com.mdibrahim.ruqyah;

import android.graphics.Canvas;
import android.graphics.Typeface;
import java.util.ArrayList;

public class Ui {
    public interface Store { int getInt(String k, int d); void putInt(String k, int v); }
    public interface Host {
        void vibrate(int ms);
        void toast(String s);
        void openUrl(String u);
        boolean hasAudio();
        void toggle();
        boolean playing();
        int posMs();
        int durMs();
        void seekTo(int ms);
        void setRepeat(boolean on);
    }

    static final int HOME = 0, READ = 1, LIST = 2, PLAYER = 3;
    static final float HEADER = 150f, SECROW = 42f, ROW = 64f, BAR = 68f, RHDR = 92f;
    static final float BODY = 18.5f, LINE = 31f;

    public final Px g = new Px();
    public int W = 0, H = 0;
    float t;
    public int screen = HOME;
    int cur = 0;
    float homeScroll = 0, readScroll = 0, homeVel = 0, readVel = 0;
    float downY = 0, lastY = 0, downX = 0;
    long lastT = 0;
    boolean moved = false;
    int counts[] = new int[Data.TEXTS.length];

    // per passage layout: section header offsets, row offsets, and wrapped text
    float[] rowY = new float[0];
    float[] rowH = new float[0];
    float[] secY = new float[0];
    float contentH = 0;
    String[][] lines = new String[0][];
    float readH = 0;

    byte[] env = new byte[0];
    public void setEnv(byte[] e) { env = e == null ? new byte[0] : e; }
    boolean repeat = false, seeking = false;
    float seekFrac = 0, pulse = 0;
    float[] bars = new float[64];
    Store store;
    Host host;

    public Ui(Store s, Host h) { store = s; host = h; }

    public void setFonts(Typeface body, Typeface bodyBold, Typeface kufi, Typeface kufiReg, Typeface display) {
        g.naskh = body; g.naskhBold = bodyBold; g.kufi = kufi; g.kufiReg = kufiReg; g.amiri = display;
        g.txt.setTypeface(body == null ? Typeface.DEFAULT : body);
        g.txtK.setTypeface(kufi == null ? Typeface.DEFAULT_BOLD : kufi);
        g.txtA.setTypeface(display == null ? Typeface.DEFAULT : display);
    }

    public void resize(int w, int h) { W = w; H = h; }

    public void save() { store.putInt("cur", cur); store.putInt("screen", screen); }

    public void restore() {
        cur = Math.max(0, Math.min(Data.TEXTS.length - 1, store.getInt("cur", 0)));
        screen = store.getInt("screen", HOME) == READ ? READ : HOME;
        repeat = store.getInt("repeat", 0) == 1;
        if (host != null) host.setRepeat(repeat);
        layout();
    }

    // ---------------------------------------------------------------- helpers
    static String ar(int n) {
        char[] d = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};
        String s = Integer.toString(n);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) b.append(d[s.charAt(i) - '0']);
        return b.toString();
    }

    void layout() {
        int n = Data.TEXTS.length;
        rowY = new float[n]; rowH = new float[n];
        ArrayList<Float> sy = new ArrayList<Float>();
        float y = 0;
        int lastSec = -1;
        for (int i = 0; i < n; i++) {
            if (Data.SEC[i] != lastSec) {
                lastSec = Data.SEC[i];
                sy.add(y);
                y += SECROW;
            }
            rowY[i] = y;
            rowH[i] = ROW;
            y += ROW;
        }
        secY = new float[sy.size()];
        for (int i = 0; i < secY.length; i++) secY[i] = sy.get(i);
        contentH = y;
        layoutRead();
    }

    void layoutRead() {
        String txt = Data.TEXTS[cur];
        String[] paras = txt.split("\n");
        ArrayList<String> out = new ArrayList<String>();
        float w = Px.VW - 24 - 32;
        for (String p : paras) {
            for (String ln : g.wrap(p, BODY, w)) out.add(ln);
            out.add("");                     // paragraph gap
        }
        if (!out.isEmpty() && out.get(out.size() - 1).isEmpty()) out.remove(out.size() - 1);
        lines = new String[1][];
        lines[0] = out.toArray(new String[0]);
        readH = 20 + out.size() * LINE + 34;
    }

    void open(int i) {
        cur = i;
        screen = READ;
        readScroll = 0; readVel = 0;
        layoutRead();
        save();
    }

    // ---------------------------------------------------------------- input
    public void touch(int action, float sx, float sy) {
        float z = g.zoom <= 0 ? 1f : g.zoom;
        float x = (sx - g.ox) / z, y = (sy - g.oy) / z;
        long now = System.currentTimeMillis();
        if (screen == PLAYER) { touchPlayer(action, x, y); return; }
        if (action == 0) {
            downY = lastY = y; downX = x; moved = false;
            homeVel = 0; readVel = 0; lastT = now;
        } else if (action == 1) {
            float dy = y - lastY;
            if (Math.abs(y - downY) > 6) moved = true;
            if (moved) {
                if (screen == LIST) homeScroll = clamp(homeScroll - dy, 0, maxHome());
                else readScroll = clamp(readScroll - dy, 0, maxRead());
                float dt = Math.max(1, now - lastT) / 1000f;
                if (screen == LIST) homeVel = -dy / dt; else readVel = -dy / dt;
            }
            lastY = y; lastT = now;
        } else if (action == 2) {
            if (!moved) tap(x, y);
        }
    }

    float maxHome() { return Math.max(0, contentH + 62 - (Px.VH - HEADER)); }
    float maxRead() { return Math.max(0, readH - (Px.VH - RHDR - BAR)); }
    static float clamp(float v, float a, float b) { return v < a ? a : (v > b ? b : v); }

    void tap(float x, float y) {
        if (screen == HOME) {
            if (y >= 176 && y <= 316) { screen = LIST; homeScroll = 0; homeVel = 0; save(); }
            else if (y >= 336 && y <= 476) { screen = PLAYER; save(); }
            else if (y >= 540 && y <= 580) { if (host != null) host.openUrl("https://tanzil.net"); }
        } else if (screen == LIST) {
            if (y < HEADER) { if (x > Px.VW - 70) back(); return; }
            float yy = y - HEADER + homeScroll;
            for (int i = 0; i < rowY.length; i++)
                if (yy >= rowY[i] && yy <= rowY[i] + rowH[i]) { open(i); return; }
        } else if (screen == READ) {
            if (y < RHDR) { back(); return; }
            if (y > Px.VH - BAR) {
                if (x < Px.VW / 2f) next(1); else next(-1);
            }
        }
    }

    // ---------------------------------------------------------------- player
    static final float SEEK_X = 36, SEEK_W = 288, SEEK_Y = 438;
    static final float[] BX = {40, 110, 180, 250, 320};
    static final float BY = 520;

    float durS() { int d = host == null ? 0 : host.durMs(); return d > 0 ? d : Math.max(1, env.length * 100); }

    void touchPlayer(int action, float x, float y) {
        if (action == 0) {
            if (y < RHDR) { downY = y; moved = false; return; }
            if (y > SEEK_Y - 26 && y < SEEK_Y + 26 && x > SEEK_X - 16 && x < SEEK_X + SEEK_W + 16) {
                seeking = true; seekFrac = clamp((x - SEEK_X) / SEEK_W, 0, 1);
            }
            downX = x; downY = y;
        } else if (action == 1) {
            if (seeking) seekFrac = clamp((x - SEEK_X) / SEEK_W, 0, 1);
        } else {
            if (seeking) {
                seeking = false;
                if (host != null) host.seekTo((int) (seekFrac * durS()));
                return;
            }
            if (downY < RHDR) { back(); return; }
            for (int i = 0; i < 5; i++) {
                float r = i == 2 ? 36 : 28;
                if (Math.abs(x - BX[i]) < r && Math.abs(y - BY) < r + 6) { control(i); return; }
            }
        }
    }

    void control(int i) {
        if (host == null) return;
        if (!host.hasAudio()) { host.toast("ملف الصوت غير مرفق"); return; }
        int pos = host.posMs(), dur = (int) durS();
        if (i == 0) host.seekTo(0);
        else if (i == 1) host.seekTo(Math.max(0, pos - 15000));
        else if (i == 2) host.toggle();
        else if (i == 3) host.seekTo(Math.min(dur - 500, pos + 15000));
        else { repeat = !repeat; host.setRepeat(repeat); store.putInt("repeat", repeat ? 1 : 0); }
        host.vibrate(8);
    }

    void back() { screen = screen == READ ? LIST : HOME; save(); }

    public boolean onBack() {
        if (screen != HOME) { back(); return true; }
        return false;
    }

    void next(int d) {
        int c = cur + d;
        if (c < 0 || c >= Data.TEXTS.length) return;
        cur = c;
        readScroll = 0; readVel = 0;
        layoutRead();
        save();
    }


    // ---------------------------------------------------------------- update
    public void update(float dt) {
        if (dt > 0.1f) dt = 0.1f;
        t += dt;
        if (screen == PLAYER) {
            boolean pl = host != null && host.hasAudio() && host.playing();
            int pos = host == null ? 0 : host.posMs();
            if (seeking) pos = (int) (seekFrac * durS());
            int n = bars.length, half = n / 2;
            for (int i = 0; i < n; i++) {
                int k = i < half ? i : n - 1 - i;
                float v = ampAt(pos + k * 100);
                float tgt = pl ? 0.06f + 0.94f * v : 0.05f + 0.2f * v;
                bars[i] += (tgt - bars[i]) * Math.min(1f, dt * 16f);
            }
        }
        if (screen == LIST) {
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
        if (screen == HOME) drawHome(); else if (screen == LIST) drawList(); else if (screen == PLAYER) drawPlayer(); else drawRead();
        g.end();
    }

    void drawList() {
        g.rect(0, 0, Px.VW, HEADER, Art.CREAM);
        Art.pattern(g, 0, 0, Px.VW, HEADER, 0x14C8A24A, 44);
        Art.arch(g, Px.VW / 2f, 14, 186, 104, Art.GOLD_L, 1.6f);
        g.star(Px.VW / 2f, 22, 5.5f, 8, 0.45f, Art.GOLD);
        g.ktextC("القراءة", Px.VW / 2f, 80, 24, Art.TEAL);
        g.textC("من القرآن والسنة — تُقرأ على النفس والمريض", Px.VW / 2f, 104, 10.5f, Art.MUTED);
        Art.divider(g, Px.VW / 2f, 124, 190);
        g.rect(0, HEADER - 1, Px.VW, 1, Art.LINE);
        g.line(Px.VW - 26, 70, Px.VW - 19, 78, Art.GOLD_D, 2f);
        g.line(Px.VW - 19, 78, Px.VW - 26, 86, Art.GOLD_D, 2f);

        g.c.save();
        g.c.clipRect(0, HEADER, Px.VW, Px.VH);
        float top = HEADER - homeScroll;
        for (int i = 0; i < Data.TEXTS.length; i++) {
            float y = top + rowY[i];
            if (y + ROW < HEADER || y > Px.VH) continue;
            boolean odd = i % 2 == 1;
            g.rect(0, y, Px.VW, ROW, odd ? Art.PAPER : Art.WHITE);
            g.line(76, y + ROW - 0.5f, Px.VW - 12, y + ROW - 0.5f, Art.LINE, 0.8f);
            Art.badge(g, Px.VW - 32, y + ROW / 2, 15f, ar(i + 1), true);
            g.ktextFitR(Data.TITLES[i], Px.VW - 58, y + 27, 14.5f, Px.VW - 58 - 30, Art.INK);
            g.textFitR(Data.SOURCES[i], Px.VW - 58, y + 46, 9.5f, Px.VW - 58 - 30, Art.MUTED);
            // left edge: speaker when a track is bundled, chevron otherwise
            g.line(26, y + ROW / 2 - 5, 21, y + ROW / 2, Art.GOLD_D, 1.6f);
            g.line(21, y + ROW / 2, 26, y + ROW / 2 + 5, Art.GOLD_D, 1.6f);
        }
        // section bands drawn on top of the rows they cover
        for (int s = 0; s < secY.length; s++) {
            float y = top + secY[s];
            if (y + SECROW < HEADER || y > Px.VH) continue;
            g.rect(0, y, Px.VW, SECROW, Art.CREAM);
            g.line(0, y, Px.VW, y, Art.LINE, 0.8f);
            g.line(0, y + SECROW - 0.5f, Px.VW, y + SECROW - 0.5f, Art.LINE, 0.8f);
            g.star(20, y + SECROW / 2, 4.2f, 8, 0.45f, Art.GOLD);
            g.ktextR(Data.SECTION[s], Px.VW - 16, y + SECROW / 2 + 5.5f, 13, Art.TEAL);
        }
        // credit footer
        float fy = top + contentH;
        if (fy < Px.VH) {
            Art.divider(g, Px.VW / 2f, fy + 18, 150);
            g.atextC("Designed by Mohamed Ibrahim \u00A9 2027", Px.VW / 2f, fy + 42, 10, Art.MUTED);
        }
        g.c.restore();
        g.rect(0, Px.VH - 14, Px.VW, 14, 0xFFFFFFFF);
    }


    // ---------------------------------------------------------------- home
    void drawHome() {
        g.rect(0, 0, Px.VW, HEADER, Art.CREAM);
        Art.pattern(g, 0, 0, Px.VW, HEADER, 0x14C8A24A, 44);
        Art.arch(g, Px.VW / 2f, 14, 186, 104, Art.GOLD_L, 1.6f);
        g.star(Px.VW / 2f, 22, 5.5f, 8, 0.45f, Art.GOLD);
        g.atextC("الرقية الشرعية", Px.VW / 2f, 78, 32, Art.TEAL);
        g.textC("من القرآن والسنة — تُقرأ على النفس والمريض", Px.VW / 2f, 104, 10.5f, Art.MUTED);
        Art.divider(g, Px.VW / 2f, 124, 190);
        g.rect(0, HEADER - 1, Px.VW, 1, Art.LINE);
        homeCard(176, "القراءة", "٢٠ مقطعًا مشكولًا من القرآن والسنة", 0);
        homeCard(336, "الاستماع", "تلاوة كاملة بصوت الشيخ مشاري العفاسي", 1);
        if (host != null && host.hasAudio() && host.playing()) {
            g.circle(34, 336 + 14, 4, Art.GOLD);
        }
        Art.divider(g, Px.VW / 2f, 524, 150);
        g.atextC("Designed by Mohamed Ibrahim \u00A9 2027", Px.VW / 2f, 548, 10, Art.MUTED);
        g.atextC("Quran text: Tanzil Project (tanzil.net)", Px.VW / 2f, 568, 9.5f, Art.TEAL_L);
    }

    void homeCard(float y, String title, String sub, int kind) {
        float x = 20, w = Px.VW - 40, h = 140;
        g.rrect(x, y + 2, w, h, 18, 0x10000000);
        g.rrect(x, y, w, h, 18, Art.PAPER);
        g.frame(x, y, w, h, 18, Art.GOLD_L, 1.4f);
        Art.pattern(g, x + 2, y + 2, 120, h - 4, 0x0EC8A24A, 30);
        float cx = x + 62, cy = y + h / 2f;
        g.circle(cx, cy, 36, Art.TEAL_PALE);
        g.ring(cx, cy, 36, Art.TEAL_L, 1.6f);
        if (kind == 0) {            // open book
            g.rrect(cx - 21, cy - 14, 20, 28, 4, Art.TEAL);
            g.rrect(cx + 1, cy - 14, 20, 28, 4, Art.TEAL);
            g.rect(cx - 0.8f, cy - 14, 1.6f, 28, Art.TEAL_PALE);
            for (int i = 0; i < 3; i++) {
                g.rect(cx - 17, cy - 7 + i * 7, 12, 1.4f, Art.TEAL_PALE);
                g.rect(cx + 5, cy - 7 + i * 7, 12, 1.4f, Art.TEAL_PALE);
            }
        } else {                    // headphones
            g.arc(cx, cy + 2, 19, 180, 180, Art.TEAL, 3.4f);
            g.rrect(cx - 24, cy + 1, 10, 18, 4, Art.TEAL);
            g.rrect(cx + 14, cy + 1, 10, 18, 4, Art.TEAL);
        }
        g.ktextR(title, x + w - 24, y + 58, 24, Art.TEAL);
        g.textFitR(sub, x + w - 24, y + 88, 11, w - 24 - 120, Art.MUTED);
        g.rrect(x + w - 24 - 84, y + 104, 84, 24, 12, Art.TEAL_PALE);
        g.ktextC(kind == 0 ? "افتح" : "استمع", x + w - 24 - 42, y + 120.5f, 11.5f, Art.TEAL);
    }

    // ---------------------------------------------------------------- player
    float ampAt(int ms) {
        int i = ms / 100;
        if (i < 0 || i >= env.length) return 0f;
        return (env[i] & 0xFF) / 255f;
    }

    static String mmss(int ms) {
        int s = Math.max(0, ms / 1000);
        int m = s / 60;
        return (m < 10 ? "0" : "") + m + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }

    void drawPlayer() {
        g.rect(0, 0, Px.VW, RHDR, Art.CREAM);
        Art.pattern(g, 0, 0, Px.VW, RHDR, 0x12C8A24A, 44);
        g.rect(0, RHDR - 1, Px.VW, 1, Art.LINE);
        g.ktextC("الاستماع", Px.VW / 2f, 44, 20, Art.TEAL);
        g.textC("الرقية الشرعية — الشيخ مشاري العفاسي", Px.VW / 2f, 66, 9.5f, Art.MUTED);
        Art.divider(g, Px.VW / 2f, 78, 150);
        g.line(Px.VW - 26, 30, Px.VW - 19, 38, Art.GOLD_D, 2f);
        g.line(Px.VW - 19, 38, Px.VW - 26, 46, Art.GOLD_D, 2f);

        boolean has = host != null && host.hasAudio();
        boolean playing = has && host.playing();
        int dur = (int) durS();
        int pos = has ? host.posMs() : 0;
        if (seeking) pos = (int) (seekFrac * dur);
        float cx = Px.VW / 2f, cy = 212;
        float amp = ampAt(pos);

        // radial visualizer: bar k shows the loudness k*100 ms ahead, mirrored left/right
        int n = bars.length, half = n / 2;
        for (int i = 0; i < n; i++) {
            int k = i < half ? i : n - 1 - i;
            float a = (float) (i * 2 * Math.PI / n - Math.PI / 2);
            float v = ampAt(pos + k * 100);
            float len = 5 + 46 * bars[i];
            float r0 = 60 + 3 * amp * (playing ? 1 : 0);
            float x1 = cx + (float) Math.cos(a) * r0, y1 = cy + (float) Math.sin(a) * r0;
            float x2 = cx + (float) Math.cos(a) * (r0 + len), y2 = cy + (float) Math.sin(a) * (r0 + len);
            g.line(x1, y1, x2, y2, k < 3 ? Art.GOLD : (k % 2 == 0 ? Art.TEAL : Art.TEAL_L), 3.2f);
        }
        g.circle(cx, cy, 54, Art.PAPER);
        g.ring(cx, cy, 54, Art.GOLD_L, 1.6f);
        g.ring(cx, cy, 54 + (playing ? 2 + 4 * amp : 0), Art.GOLD, 1.2f);
        g.star(cx, cy, 26 + (playing ? 6 * amp : 0), 8, 0.5f, Art.TEAL);
        g.star(cx, cy, 11, 8, 0.5f, Art.GOLD);

        g.ktextC("تلاوة الرقية الشرعية", cx, 352, 17, Art.TEAL);
        g.textC(has ? "٧٣:٣٩ دقيقة — تعمل بدون إنترنت" : "ملف الصوت غير مرفق", cx, 374, 10.5f, Art.MUTED);

        // seek bar (left = start)
        float f = dur > 0 ? Math.min(1f, pos / (float) dur) : 0;
        g.rrect(SEEK_X, SEEK_Y - 3, SEEK_W, 6, 3, 0xFFEFE9D8);
        if (f > 0) g.rrect(SEEK_X, SEEK_Y - 3, Math.max(6, SEEK_W * f), 6, 3, Art.TEAL);
        float kx = SEEK_X + SEEK_W * f;
        g.circle(kx, SEEK_Y, seeking ? 12 : 9, Art.WHITE);
        g.ring(kx, SEEK_Y, seeking ? 12 : 9, Art.GOLD, 2.4f);
        g.circle(kx, SEEK_Y, 3.4f, Art.TEAL);
        g.text(mmss(pos), SEEK_X, SEEK_Y + 30, 11.5f, Art.INK);
        String tot = mmss(dur);
        g.text(tot, SEEK_X + SEEK_W - g.width(tot, 11.5f), SEEK_Y + 30, 11.5f, Art.MUTED);

        // controls
        for (int i = 0; i < 5; i++) {
            float bx = BX[i];
            if (i == 2) {
                g.circle(bx, BY, 34, has ? Art.TEAL : 0xFFF1EEE4);
                if (playing) {
                    g.rect(bx - 9, BY - 11, 6.5f, 22, 0xFFFFFFFF);
                    g.rect(bx + 2.5f, BY - 11, 6.5f, 22, 0xFFFFFFFF);
                } else {
                    g.tri(bx - 8, BY - 13, bx - 8, BY + 13, bx + 14, BY, 0xFFFFFFFF);
                }
                continue;
            }
            boolean on = i == 4 && repeat;
            g.circle(bx, BY, 26, on ? Art.TEAL_PALE : Art.PAPER);
            g.ring(bx, BY, 26, on ? Art.TEAL_L : Art.LINE, 1.4f);
            int col = on ? Art.TEAL : Art.GOLD_D;
            if (i == 0) {
                g.rect(bx - 9, BY - 9, 3.2f, 18, col);
                g.tri(bx + 9, BY - 9, bx + 9, BY + 9, bx - 4, BY, col);
            } else if (i == 1) {
                g.tri(bx + 1, BY - 8, bx + 1, BY + 8, bx - 9, BY, col);
                g.tri(bx + 11, BY - 8, bx + 11, BY + 8, bx + 1, BY, col);
            } else if (i == 3) {
                g.tri(bx - 1, BY - 8, bx - 1, BY + 8, bx + 9, BY, col);
                g.tri(bx - 11, BY - 8, bx - 11, BY + 8, bx - 1, BY, col);
            } else {
                g.arc(bx, BY, 9, 20, 300, col, 2.4f);
                g.tri(bx + 4, BY - 14, bx + 4, BY - 5, bx + 12, BY - 9.5f, col);
            }
        }
        g.ktextC("من البداية", BX[0], 566, 10, Art.MUTED);
        g.ktextC("رجوع ١٥ ث", BX[1], 566, 10, Art.MUTED);
        g.ktextC("تقديم ١٥ ث", BX[3], 566, 10, Art.MUTED);
        g.ktextC("تكرار", BX[4], 566, 10, repeat ? Art.TEAL : Art.MUTED);
        g.rect(0, Px.VH - 14, Px.VW, 14, 0xFFFFFFFF);
    }

    void speaker(float cx, float cy, int col) {
        g.tri(cx - 6, cy - 3, cx - 6, cy + 3, cx - 1.5f, cy + 3, col);
        g.tri(cx - 6, cy - 3, cx - 1.5f, cy + 3, cx - 1.5f, cy - 3, col);
        g.arc(cx - 1, cy, 4.5f, -60, 120, col, 1.3f);
        g.arc(cx - 1, cy, 7.5f, -55, 110, col, 1.2f);
    }

    void drawRead() {
        g.rect(0, 0, Px.VW, RHDR, Art.CREAM);
        Art.pattern(g, 0, 0, Px.VW, RHDR, 0x12C8A24A, 44);
        g.rect(0, RHDR - 1, Px.VW, 1, Art.LINE);
        g.ktextFitC(Data.TITLES[cur], Px.VW / 2f, 40, 17, Px.VW - 120, Art.TEAL);
        g.textC(Data.SOURCES[cur] + " — " + ar(cur + 1) + " من " + ar(Data.TEXTS.length), Px.VW / 2f, 62, 9.5f, Art.MUTED);
        Art.divider(g, Px.VW / 2f, 76, 150);
        g.line(Px.VW - 26, 30, Px.VW - 19, 38, Art.GOLD_D, 2f);
        g.line(Px.VW - 19, 38, Px.VW - 26, 46, Art.GOLD_D, 2f);

        // text card
        float x = 12, w = Px.VW - 24;
        float cardTop = RHDR + 10 - readScroll;
        float cardH = readH;
        g.c.save();
        g.c.clipRect(0, RHDR, Px.VW, Px.VH - BAR);
        g.rrect(x, cardTop + 1.5f, w, cardH, 14, 0x0F000000);
        g.rrect(x, cardTop, w, cardH, 14, Art.PAPER);
        g.frame(x, cardTop, w, cardH, 14, Art.LINE, 1f);
        float ty = cardTop + 34;
        for (String ln : lines[0]) {
            if (!ln.isEmpty()) g.textR(ln, x + w - 16, ty, BODY, Art.INK);
            ty += LINE;
        }
        // counter chip inside the card
        int rep = Data.REPEATS[cur];
        if (rep > 1) {
            float cy = cardTop + cardH - 18;
            g.rrect(x + w - 66, cy - 12, 50, 24, 12, Art.TEAL_PALE);
            g.textC("× " + ar(rep), x + w - 41, cy + 4.5f, 11, Art.TEAL);
        }
        g.c.restore();

        // bottom bar
        float by = Px.VH - BAR;
        g.rect(0, by, Px.VW, BAR, Art.WHITE);
        g.rect(0, by, Px.VW, 1, Art.LINE);
        pill(20, by + 16, 92, 36, "التالي", cur + 1 < Data.TEXTS.length);
        pill(Px.VW - 112, by + 16, 92, 36, "السابق", cur > 0);
    }

    void pill(float x, float y, float w, float h, String label, boolean on) {
        g.rrect(x, y, w, h, h / 2, on ? Art.TEAL_PALE : 0xFFF4F2EC);
        g.frame(x, y, w, h, h / 2, on ? Art.TEAL_L : Art.LINE, 1.2f);
        g.ktextC(label, x + w / 2, y + h / 2 + 5, 13, on ? Art.TEAL : Art.MUTED);
    }
}
