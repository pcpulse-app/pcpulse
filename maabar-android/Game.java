package com.mdibrahim.maabar;

import android.graphics.Canvas;
import android.graphics.Typeface;

import java.util.ArrayList;

public class Game {
    public interface Store {
        int getInt(String k, int d);
        void putInt(String k, int v);
    }

    public interface Host {
        void vibrate(int ms);
    }

    public static final int SEL = 0, PLAY = 1;

    public int W = 0, H = 0;
    final Px g = new Px();
    Store store;
    Host host;
    Typeface ar, disp, head;

    int state = SEL;
    int level = 0, unlocked = 1;
    final int[] best;

    // ---- puzzle state ----
    Puzzle pz;
    int leftMask, boatSide, selMask, moves;
    final ArrayList<int[]> undo = new ArrayList<int[]>();

    // ---- animation / feedback ----
    float t = 0, boatPos = 0, waterT = 0;
    float shake = 0;
    String toast = null;
    float toastT = 0;
    boolean won = false;
    float winT = 0;
    int hintMask = 0;
    float hintT = 0;

    // ---- hit boxes from the last frame ----
    final float[] tokX = new float[12], tokY = new float[12];
    final int[] tokItem = new int[12], tokWhere = new int[12];   // 0 bank, 1 boat
    int tokCount = 0;
    final float[] btnX = new float[8], btnY = new float[8], btnW = new float[8], btnH = new float[8];
    final int[] btnId = new int[8];
    int btnCount = 0;

    // ---- layout ----
    static final float FAR_TOP = 96, FAR_BOT = 236, RIV_TOP = 236, RIV_BOT = 424, NEAR_TOP = 424, NEAR_BOT = 566;
    static final float TOK = 40, CELL_W = 64, CELL_H = 54;

    public Game(Store s, Host h) {
        store = s;
        host = h;
        best = new int[Levels.ALL.length];
        unlocked = Math.max(1, Math.min(Levels.ALL.length, s.getInt("unlocked", 1)));
        for (int i = 0; i < best.length; i++) best[i] = s.getInt("best" + i, -1);
    }

    public void setFont(Typeface f, Typeface body, Typeface headline) {
        ar = f;
        disp = body;
        head = headline;
    }

    public void resize(int w, int h) {
        W = w;
        H = h;
    }

    public void save() {
        store.putInt("unlocked", unlocked);
        for (int i = 0; i < best.length; i++) store.putInt("best" + i, best[i]);
    }

    // =================================================================
    public void startLevel(int i) {
        level = i;
        pz = Levels.ALL[i];
        leftMask = (1 << pz.n) - 1;
        boatSide = 0;
        selMask = 0;
        moves = 0;
        undo.clear();
        boatPos = 0;
        won = false;
        winT = 0;
        toast = null;
        hintMask = 0;
        state = PLAY;
    }

    void toSel() {
        state = SEL;
        save();
    }

    void say(String s) {
        toast = s;
        toastT = 2.2f;
    }

    void fail(String s) {
        say(s);
        shake = 1f;
        if (host != null) host.vibrate(30);
    }

    void board(int item) {
        int bank = boatSide == 0 ? leftMask : ((1 << pz.n) - 1) & ~leftMask;
        if ((bank >> item & 1) == 0) return;
        if ((selMask >> item & 1) != 0) { selMask &= ~(1 << item); return; }
        if (Integer.bitCount(selMask) >= pz.cap) {
            say("الزورق لا يحمل أكثر من " + pz.cap + "، أنزل أحدهم أولاً");
            return;
        }
        selMask |= 1 << item;
        if (host != null) host.vibrate(8);
    }

    void cross() {
        if (won) return;
        if (selMask == 0) {
            say("اختر من يعبر معك أولاً");
            return;
        }
        if (pz.rower >= 0 && (selMask >> pz.rower & 1) == 0) {
            fail("الزورق لا يسير بغير " + pz.names[pz.rower]);
            return;
        }
        int full = (1 << pz.n) - 1;
        int newLeft = boatSide == 0 ? (leftMask & ~selMask) : (leftMask | selMask);
        int farBank = full & ~newLeft;
        if (!pz.validBank(newLeft)) { fail(pz.brokenBy(newLeft)); return; }
        if (!pz.validBank(farBank)) { fail(pz.brokenBy(farBank)); return; }
        undo.add(new int[]{leftMask, boatSide, moves});
        leftMask = newLeft;
        boatSide = 1 - boatSide;
        selMask = 0;
        moves++;
        hintMask = 0;
        if (host != null) host.vibrate(12);
        if (leftMask == 0) {
            won = true;
            winT = 0;
            if (best[level] < 0 || moves < best[level]) best[level] = moves;
            if (level + 1 > unlocked) unlocked = Math.min(Levels.ALL.length, level + 1);
            if (level + 1 < Levels.ALL.length && unlocked < level + 2) unlocked = level + 2 > Levels.ALL.length ? Levels.ALL.length : level + 2;
            save();
        }
    }

    void undoMove() {
        if (won) { won = false; }
        if (undo.isEmpty()) {
            if (selMask != 0) { selMask = 0; return; }
            say("لا يوجد ما يمكن التراجع عنه");
            return;
        }
        int[] s = undo.remove(undo.size() - 1);
        leftMask = s[0];
        boatSide = s[1];
        moves = s[2];
        selMask = 0;
        won = false;
    }

    void resetLevel() {
        startLevel(level);
        say("من البداية");
    }

    void hint() {
        ArrayList<Integer> path = pz.solveFrom(leftMask, boatSide);
        if (path == null || path.isEmpty()) {
            say("الوضع الحالي لا يصل إلى الحل — تراجع أو ابدأ من جديد");
            return;
        }
        hintMask = path.get(0);
        hintT = 2.6f;
        say("جرّب هؤلاء");
    }

    // =================================================================
    public void update(float dt) {
        if (dt > 0.1f) dt = 0.1f;
        t += dt;
        waterT += dt;
        if (shake > 0) shake = Math.max(0, shake - dt * 2.4f);
        if (toastT > 0) toastT -= dt;
        if (hintT > 0) hintT -= dt;
        if (won) winT += dt;
        float want = boatSide == 1 ? 1f : 0f;
        float sp = dt * 2.2f;
        if (boatPos < want) boatPos = Math.min(want, boatPos + sp);
        else if (boatPos > want) boatPos = Math.max(want, boatPos - sp);
    }

    /** screen pixels from the view, mapped into the 360x640 design space */
    public void tapAt(float sx, float sy) {
        float z = g.zoom <= 0 ? 1f : g.zoom;
        touch((sx - g.ox) / z, (sy - g.oy) / z);
    }

    /** android back button: true when it was used up going back to the level list */
    public boolean back() {
        if (state == PLAY) {
            state = SEL;
            save();
            return true;
        }
        return false;
    }

    public void touch(float x, float y) {
        for (int i = 0; i < btnCount; i++)
            if (x >= btnX[i] && x <= btnX[i] + btnW[i] && y >= btnY[i] && y <= btnY[i] + btnH[i]) {
                tap(btnId[i]);
                return;
            }
        for (int i = 0; i < tokCount; i++) {
            float dx = x - tokX[i], dy = y - tokY[i];
            if (dx * dx + dy * dy < (TOK * 0.62f) * (TOK * 0.62f)) {
                int it = tokItem[i];
                if (tokWhere[i] == 1) selMask &= ~(1 << it);
                else board(it);
                return;
            }
        }
    }

    void tap(int id) {
        switch (id) {
            case 1: toSel(); break;
            case 2: undoMove(); break;
            case 3: resetLevel(); break;
            case 4: hint(); break;
            case 5: cross(); break;
            case 6: if (level + 1 < Levels.ALL.length) startLevel(level + 1); else toSel(); break;
            case 7: toSel(); break;
            default:
                if (id >= 100) startLevel(id - 100);
        }
    }

    // =================================================================
    void button(float x, float y, float w, float h, int id) {
        if (btnCount < btnId.length) {
            btnX[btnCount] = x; btnY[btnCount] = y; btnW[btnCount] = w; btnH[btnCount] = h; btnId[btnCount] = id;
            btnCount++;
        }
    }

    void token(int item, float x, float y, int where) {
        if (tokCount < tokItem.length) {
            tokX[tokCount] = x; tokY[tokCount] = y; tokItem[tokCount] = item; tokWhere[tokCount] = where;
            tokCount++;
        }
    }

    public void render(Canvas c) {
        if (W == 0) return;
        g.font = ar;
        g.disp = disp;
        g.head = head;
        g.begin(c, W, H);
        g.rect(0, 0, Px.VW, Px.VH, Art.SAND_L);
        btnCount = 0;
        tokCount = 0;
        if (state == SEL) renderSelect();
        else renderPlay();
        g.end();
    }

    // ---------------- level select ----------------
    void renderSelect() {
        g.rect(0, 0, Px.VW, 210, 0xFFF6DCA6);
        Art.sun(g, 300, 70, 26);
        g.rect(0, 206, Px.VW, 8, Art.SAND_D);
        // a strip of river under the header
        for (int i = 0; i < 6; i++) g.rect(0, 214 + i * 8, Px.VW, 8, i % 2 == 0 ? Art.WATER : Art.WATER_L);
        g.dtextC("المعبر", Px.VW / 2f, 74, 40, 0xFF8A4E1C);
        g.dtextC("ألغاز عبور النيل", Px.VW / 2f, 104, 14, Art.INK_SOFT);
        g.ptextC("Brain Games 1", Px.VW / 2f, 126, 11, 0xFF9A7A50);
        Art.palm(g, 40, 200, 96);
        Art.palm(g, 322, 202, 82);

        int cols = 4, cw = 86, ch = 66;
        float x0 = (Px.VW - cols * cw) / 2f + 3;
        float y0 = 228;
        for (int i = 0; i < Levels.ALL.length; i++) {
            int r = i / cols, cc = i % cols;
            float x = x0 + cc * cw, y = y0 + r * ch;
            boolean open = i < unlocked;
            boolean done = best[i] >= 0;
            g.rrect(x + 3, y + 3, 74, 54, 13, 0x33000000);
            g.rrect(x, y, 74, 54, 13, open ? (done ? 0xFFF7E7C0 : Art.PANEL) : 0xFFDCC7A4);
            g.frame(x, y, 74, 54, 13, open ? Art.GOLD_D : 0xFFB9A582, 2);
            g.textC(String.valueOf(i + 1), x + 37, y + 29, 20, open ? Art.INK : 0xFF9A8A70);
            if (open) {
                if (done) g.textC(best[i] + " حركة", x + 37, y + 43, 9, Art.GREEN_D);
                else g.textC("جديد", x + 37, y + 43, 9, 0xFF9A7A50);
                button(x, y, 74, 54, 100 + i);
            } else {
                // small padlock badge in the corner
                float lx = x + 74 - 16, ly = y + 8;
                g.rrect(lx, ly, 10, 8, 2.5f, 0xFF8A7A62);
                g.ring(lx + 5, ly - 2, 3.2f, 0xFF8A7A62, 1.7f);
            }
        }
    }

    // ---------------- play ----------------
    void renderPlay() {
        float sx = shake > 0 ? (float) Math.sin(t * 60) * shake * 4 : 0;
        g.c.save();
        g.c.translate(sx, 0);

        // sky band + far bank
        g.rect(0, 0, Px.VW, FAR_BOT, 0xFFF6DCA6);
        Art.sun(g, 318, 52, 22);
        // header panel
        g.rrect(8, 8, Px.VW - 16, 74, 14, 0xCCFFF4DE);
        g.frame(8, 8, Px.VW - 16, 74, 14, Art.PANEL_D, 2);
        // back arrow (right side, RTL)
        g.tri(Px.VW - 30, 24, Px.VW - 30, 44, Px.VW - 16, 34, Art.INK_SOFT);
        button(Px.VW - 44, 16, 40, 36, 1);
        g.textR(pz.title, Px.VW - 52, 32, 15, Art.INK);
        g.textR("الحركات " + moves, Px.VW - 52, 50, 11, Art.INK_SOFT);
        int b = best[level];
        if (b >= 0) g.text("الأفضل " + b, 16, 50, 11, 0xFF9A7A50);
        g.text("زورق يسع " + pz.cap, 16, 32, 11, 0xFF9A7A50);

        // far bank scenery
        g.rect(0, FAR_BOT - 16, Px.VW, 16, Art.SAND);
        Art.palm(g, 30, FAR_BOT - 14, 60);
        Art.palm(g, 330, FAR_BOT - 12, 52);

        // river
        g.rect(0, RIV_TOP, Px.VW, RIV_BOT - RIV_TOP, Art.WATER);
        for (int i = 0; i < 9; i++) {
            float y = RIV_TOP + 12 + i * 19 + (float) Math.sin(waterT * 1.6f + i) * 2.5f;
            g.rect(0, y, Px.VW, 5, i % 2 == 0 ? Art.WATER_L : Art.WATER_D);
        }
        for (int i = 0; i < 14; i++) {
            float x = ((i * 53 + (int) (waterT * 14)) % 380) - 10;
            float y = RIV_TOP + 20 + (i % 7) * 24 + (float) Math.sin(waterT * 2 + i) * 3;
            g.rect(x, y, 14, 2, 0x66BFE6F0);
        }

        // near bank
        g.rect(0, NEAR_TOP, Px.VW, NEAR_BOT - NEAR_TOP, Art.SAND_L);
        g.rect(0, NEAR_TOP, Px.VW, 10, Art.SAND);
        Art.reeds(g, 24, NEAR_TOP + 12, 26);
        Art.reeds(g, 336, NEAR_TOP + 12, 24);

        // tokens
        int full = (1 << pz.n) - 1;
        int startBank = leftMask, endBank = full & ~leftMask;
        int nearBank = (boatSide == 0 ? startBank : endBank) & ~selMask;
        int farBank = (boatSide == 0 ? endBank : startBank) & ~selMask;
        if (farBank == 0) g.textC("الضفة الأخرى", Px.VW / 2f, FAR_BOT - 26, 10, 0x66A8794A);
        if (nearBank == 0) g.textC("ضفتك", Px.VW / 2f, NEAR_BOT - 6, 10, 0x889A7A50);
        drawBank(nearBank, NEAR_TOP + 16, NEAR_BOT - 20);
        drawBank(farBank, FAR_TOP + 34, FAR_BOT - 26);

        // boat
        float by = RIV_BOT - 34 - boatPos * (RIV_BOT - RIV_TOP - 68);
        Art.felucca(g, Px.VW / 2f, by, 108, 1f);
        // boarded items on the deck
        int k = 0;
        for (int i = 0; i < pz.n; i++)
            if ((selMask >> i & 1) != 0) {
                float tx = Px.VW / 2f - (Integer.bitCount(selMask) - 1) * 17f + k * 34f;
                float ty = by + 10;
                g.rrect(tx - 15, ty - 15, 30, 30, 9, 0xFFF7E7C0);
                g.frame(tx - 15, ty - 15, 30, 30, 9, Art.GOLD_D, 1.5f);
                Art.icon(g, pz.kinds[i], pz.variants[i], tx, ty, 25);
                token(i, tx, ty, 1);
                k++;
            }

        // controls
        g.rect(0, NEAR_BOT, Px.VW, Px.VH - NEAR_BOT, 0xFFF6DCA6);
        g.rect(0, NEAR_BOT, Px.VW, 4, Art.SAND_D);
        float cy = NEAR_BOT + 40;
        // undo / reset / hint
        int[] ids = {2, 3, 4};
        for (int i = 0; i < 3; i++) {
            float bx = 22 + i * 52 + 20;
            g.circle(bx, cy, 20, 0xFFF7E7C0);
            g.ring(bx, cy, 20, Art.GOLD_D, 2);
            if (i == 0) {                       // undo: curved arrow to the left
                g.line(bx + 9, cy - 6, bx - 6, cy - 6, Art.INK, 2.6f);
                g.line(bx - 6, cy - 6, bx - 6, cy + 7, Art.INK, 2.6f);
                g.tri(bx - 12, cy - 6, bx - 3, cy - 12, bx - 3, cy, Art.INK);
            } else if (i == 1) {                // reset: a circular arrow
                g.ring(bx, cy, 9, Art.INK, 2.6f);
                g.tri(bx + 5, cy - 12, bx + 12, cy - 9, bx + 6, cy - 4, Art.INK);
            } else {                            // hint: question mark
                g.textC("؟", bx, cy + 8, 22, Art.INK);
            }
            button(bx - 20, cy - 20, 40, 40, ids[i]);
        }
        // cross button
        g.rrect(Px.VW - 148, cy - 24, 126, 48, 24, Art.GOLD);
        g.rrect(Px.VW - 148, cy - 24, 126, 24, 24, Art.GOLD_L);
        g.frame(Px.VW - 148, cy - 24, 126, 48, 24, Art.GOLD_D, 2);
        g.textC("اعبر", Px.VW - 85, cy + 9, 22, 0xFF4A2E10);
        button(Px.VW - 148, cy - 24, 126, 48, 5);

        // rule strip
        g.rrect(10, 88, Px.VW - 20, 22, 8, 0xAAFFFFFF);
        g.textFitC(pz.rule, Px.VW / 2f, 103, 10.5f, Px.VW - 32, Art.INK_SOFT);

        g.c.restore();

        // toast
        if (toastT > 0 && toast != null) {
            float a = Math.min(1f, toastT * 2f);
            g.rrect(20, 242, Px.VW - 40, 32, 12, 0xF03A2415);
            g.textFitC(toast, Px.VW / 2f, 263, 11.5f, Px.VW - 52, 0xFFFFF4DE);
        }
        // win overlay
        if (won) drawWin();
    }

    void drawBank(int mask, float top, float bottom) {
        int k = Integer.bitCount(mask);
        if (k == 0) return;
        int perRow = k <= 5 ? k : (k + 1) / 2;
        int rows = (k + perRow - 1) / perRow;
        float totalH = rows * CELL_H;
        float y = top + ((bottom - top) - totalH) / 2f + CELL_H / 2f;
        int idx = 0;
        for (int r = 0; r < rows; r++) {
            int inRow = Math.min(perRow, k - idx);
            float rowW = inRow * CELL_W;
            float x = (Px.VW - rowW) / 2f + CELL_W / 2f;
            for (int i = 0; i < inRow; i++) {
                int item = -1;
                int seen = 0;
                for (int q = 0; q < pz.n; q++)
                    if ((mask >> q & 1) != 0) {
                        if (seen == idx) { item = q; break; }
                        seen++;
                    }
                idx++;
                if (item < 0) continue;
                float cx = x + i * CELL_W, cy = y + r * CELL_H;
                boolean hint = (hintMask >> item & 1) != 0 && hintT > 0;
                g.rrect(cx - TOK / 2, cy - TOK / 2 + 2, TOK, TOK, 12, 0x33000000);
                g.rrect(cx - TOK / 2, cy - TOK / 2, TOK, TOK, 12, hint ? 0xFFFFE9A0 : 0xFFF7E6C0);
                g.frame(cx - TOK / 2, cy - TOK / 2, TOK, TOK, 12, hint ? Art.GOLD : Art.PANEL_D, hint ? 2.5f : 1.5f);
                Art.icon(g, pz.kinds[item], pz.variants[item], cx, cy - 1, 30);
                g.textFitC(pz.names[item], cx, cy + TOK / 2 + 11, 9, CELL_W - 4, Art.INK);
                token(item, cx, cy, 0);
            }
        }
    }

    void drawWin() {
        float a = Math.min(1f, winT * 3f);
        g.rect(0, 0, Px.VW, Px.VH, ((int) (a * 150) << 24));
        float py = 210 - (1 - a) * 20;
        g.rrect(28, py, Px.VW - 56, 210, 20, 0xFFFFF4DE);
        g.frame(28, py, Px.VW - 56, 210, 20, Art.GOLD_D, 3);
        g.dtextC("وصلتم", Px.VW / 2f, py + 54, 32, Art.GREEN_D);
        g.textC("عدد الحركات: " + moves, Px.VW / 2f, py + 92, 14, Art.INK);
        g.textC("أفضل نتيجة: " + best[level], Px.VW / 2f, py + 114, 12, Art.INK_SOFT);
        if (moves == best[level]) g.textC("أفضل حل حتى الآن", Px.VW / 2f, py + 136, 11, Art.GOLD_D);
        g.rrect(48, py + 150, 120, 42, 21, Art.GOLD);
        g.dtextC(level + 1 < Levels.ALL.length ? "التالي" : "القائمة", 108, py + 176, 17, 0xFF4A2E10);
        button(48, py + 150, 120, 42, 6);
        g.rrect(Px.VW - 168, py + 150, 120, 42, 21, 0xFFF7E7C0);
        g.frame(Px.VW - 168, py + 150, 120, 42, 21, Art.GOLD_D, 2);
        g.dtextC("المستويات", Px.VW - 108, py + 176, 16, Art.INK);
        button(Px.VW - 168, py + 150, 120, 42, 7);
    }
}
