package com.mdibrahim.pharaoh;

import java.util.ArrayList;
import java.util.Random;

/** One level: tile grid plus the spawn lists for enemies, items and scenery. */
public class Level {
    public static final int TILE = 16, ROWS = 17;
    public static final byte EMPTY = 0, SOLID = 1, PLAT = 2, SPIKE = 3, STONE2 = 4, EXIT = 5;

    public int index, theme, cols, seed;
    public byte[] t;
    public final ArrayList<int[]> enemies = new ArrayList<int[]>(); // {type, x, yBottom}
    public final ArrayList<int[]> items = new ArrayList<int[]>();   // {kind, x, y}
    public final ArrayList<int[]> decor = new ArrayList<int[]>();    // {kind, x, y, scale}
    public int exitX, exitY;
    public int arenaX = -1; // boss arena start (level 10)

    public int widthPx() { return cols * TILE; }
    public int heightPx() { return ROWS * TILE; }

    public byte at(int c, int r) {
        if (c < 0 || c >= cols || r < 0 || r >= ROWS) return SOLID;
        return t[r * cols + c];
    }

    public boolean solidAt(int c, int r) {
        if (c < 0 || c >= cols) return true;
        if (r < 0) return false;
        if (r >= ROWS) return true;
        byte b = t[r * cols + c];
        return b == SOLID || b == STONE2 || b == PLAT;
    }

    public void set(int c, int r, byte v) {
        if (c < 0 || c >= cols || r < 0 || r >= ROWS) return;
        t[r * cols + c] = v;
    }

    /** does a world-space box hit solid tiles? */
    public boolean boxHits(float x, float y, float w, float h) {
        int c0 = (int) Math.floor(x / TILE), c1 = (int) Math.floor((x + w - 1) / TILE);
        int r0 = (int) Math.floor(y / TILE), r1 = (int) Math.floor((y + h - 1) / TILE);
        for (int r = r0; r <= r1; r++)
            for (int c = c0; c <= c1; c++)
                if (solidAt(c, r)) return true;
        return false;
    }

    /** like boxHits but floating platforms are ignored: they are one-way, you jump up through them */
    public boolean boxHitsNoPlat(float x, float y, float w, float h) {
        int c0 = (int) Math.floor(x / TILE), c1 = (int) Math.floor((x + w - 1) / TILE);
        int r0 = (int) Math.floor(y / TILE), r1 = (int) Math.floor((y + h - 1) / TILE);
        for (int r = r0; r <= r1; r++)
            for (int c = c0; c <= c1; c++) {
                byte b = at(c, r);
                if (b == SOLID || b == STONE2) return true;
            }
        return false;
    }

    /** first solid row in [r0,r1] across the columns the box spans, or -1 */
    public int firstSolidRow(float x, float w, int r0, int r1) {
        int c0 = (int) Math.floor(x / TILE), c1 = (int) Math.floor((x + w - 1) / TILE);
        for (int r = r0; r <= r1; r++)
            for (int c = c0; c <= c1; c++)
                if (solidAt(c, r)) return r;
        return -1;
    }

    /** topmost solid row of a column, or -1 if the column is empty */
    public int surfaceRow(int c) {
        if (c < 0 || c >= cols) return -1;
        for (int r = 0; r < ROWS; r++) {
            byte b = t[r * cols + c];
            if (b == SOLID || b == STONE2) return r;   // platforms float, they are not the ground
        }
        return -1;
    }

    public boolean spikeAt(float x, float y, float w, float h) {
        int c0 = (int) Math.floor(x / TILE), c1 = (int) Math.floor((x + w - 1) / TILE);
        int r0 = (int) Math.floor(y / TILE), r1 = (int) Math.floor((y + h - 1) / TILE);
        for (int r = r0; r <= r1; r++)
            for (int c = c0; c <= c1; c++)
                if (c >= 0 && c < cols && r >= 0 && r < ROWS && t[r * cols + c] == SPIKE) return true;
        return false;
    }

    // =================================================================
    public static Level build(int index) {
        Level L = new Level();
        L.index = index;
        L.theme = index;
        L.seed = 1000 + index * 7919;
        Random rnd = new Random(L.seed);
        int base = 520 + index * 70;
        L.cols = base + rnd.nextInt(40);
        L.t = new byte[L.cols * ROWS];

        int ground = 15;
        // ---- base ground with pits ----
        for (int c = 0; c < L.cols; c++) {
            for (int r = ground; r < ROWS; r++) L.set(c, r, r == ground ? SOLID : STONE2);
        }
        int c = 14;
        while (c < L.cols - 20) {
            int roll = rnd.nextInt(100);
            if (roll < 16) { // pit
                int w = 2 + rnd.nextInt(2);
                for (int i = 0; i < w && c + i < L.cols - 16; i++) {
                    for (int r = ground; r < ROWS; r++) L.set(c + i, r, EMPTY);
                }
                c += w;
            } else if (roll < 34) { // raised step
                int h = 1 + rnd.nextInt(2);
                int w = 2 + rnd.nextInt(3);
                for (int i = 0; i < w; i++)
                    for (int r = ground - h; r < ground; r++) L.set(c + i, r, SOLID);
                c += w;
            } else if (roll < 50) { // floating platform with reward
                int w = 3 + rnd.nextInt(3);
                int r = ground - 2;                 // 2 tiles up: the jump clears 3.6, so this is a comfortable hop
                for (int i = 0; i < w; i++) L.set(c + i, r, PLAT);
                for (int i = 0; i < w; i++) L.items.add(new int[]{0, (c + i) * TILE + 4, r * TILE - 14});
                c += w;
            } else if (roll < 58) { // spike pit
                int w = 2 + rnd.nextInt(2);
                for (int i = 0; i < w; i++) L.set(c + i, ground, SPIKE);
                c += w;
            } else if (roll < 66) { // plateau with a reward platform above
                int w = 4 + rnd.nextInt(3);
                for (int i = 0; i < w; i++) {
                    L.set(c + i, ground - 1, SOLID);
                    L.set(c + i, ground - 2, SOLID);
                }
                for (int i = 1; i < w - 1; i++) L.set(c + i, ground - 4, PLAT);
                L.items.add(new int[]{1, (c + w / 2) * TILE, (ground - 5) * TILE});
                c += w;
            } else {
                c += 2 + rnd.nextInt(3);
            }
        }

        // ---- post-pass: no pit wider than 3 tiles (jump reach is ~4) ----
        int run = 0;
        for (int c2 = 0; c2 < L.cols; c2++) {
            boolean gapHere = !L.solidAt(c2, ground);
            if (gapHere) {
                run++;
                if (run > 3) {
                    for (int r = ground; r < ROWS; r++) L.set(c2, r, r == ground ? SOLID : STONE2);
                    run = 0;
                }
            } else {
                run = 0;
            }
        }
        // ---- post-pass: no step up taller than 2 tiles (the jump clears 3.5, so 2 is safe) ----
        int lastTop = -1;
        for (int c2 = 1; c2 < L.cols - 1; c2++) {
            int curTop = L.surfaceRow(c2);
            if (curTop < 0) continue;          // a pit: keep the last standing surface for the comparison
            if (lastTop >= 0 && lastTop - curTop > 2) {
                int newTop = lastTop - 2;          // rows are top-down: a higher row index is a lower ground
                for (int r = curTop; r < newTop; r++) {
                    byte b = L.at(c2, r);
                    if (b == SOLID || b == STONE2) L.set(c2, r, EMPTY);
                }
                curTop = L.surfaceRow(c2);
            }
            lastTop = curTop;
        }

        // ---- enemies ----
        int count = 7 + index;
        int placed = 0, tries = 0;
        while (placed < count && tries < 800) {
            tries++;
            int col = 20 + rnd.nextInt(Math.max(1, L.cols - 45));
            int r = ground - 1;
            while (r > 2 && !L.solidAt(col, r + 1)) r--;
            if (L.at(col, r) != EMPTY || L.solidAt(col, r)) continue;
            int type = rnd.nextInt(15);
            // keep flying types for open areas, no statue on flat air
            L.enemies.add(new int[]{type, col * TILE + 8, (r + 1) * TILE});
            placed++;
        }

        // ---- coins and jewels along the path ----
        for (int i = 0; i < L.cols; i += 3) {
            int r = ground - 1;
            while (r > 1 && !L.solidAt(i, r + 1)) r--;
            if (L.at(i, r) != EMPTY) continue;
            if (rnd.nextInt(100) < 42) L.items.add(new int[]{0, i * TILE + 4, r * TILE - 12});
            if (rnd.nextInt(100) < 4) L.items.add(new int[]{1, i * TILE + 4, r * TILE - 16});
        }
        // hearts: 2 per level, spread out
        for (int k = 0; k < 2; k++) {
            int col = 40 + rnd.nextInt(Math.max(1, L.cols - 80));
            int r = ground - 1;
            while (r > 1 && !L.solidAt(col, r + 1)) r--;
            L.items.add(new int[]{2, col * TILE + 4, r * TILE - 16});
        }
        // papyrus: one per level, near the middle
        int pcol = L.cols / 2 + rnd.nextInt(20) - 10;
        int pr = ground - 1;
        while (pr > 1 && !L.solidAt(pcol, pr + 1)) pr--;
        L.items.add(new int[]{3, pcol * TILE, pr * TILE - 18});
        // khopesh pickup in level 1 near the start
        if (index == 0) L.items.add(new int[]{4, 26 * TILE, (ground - 1) * TILE - 18});

        // ---- decor ----
        for (int i = 6; i < L.cols - 6; i += 4 + rnd.nextInt(5)) {
            int kind = rnd.nextInt(6);
            int r = ground - 1;
            while (r > 1 && !L.solidAt(i, r + 1)) r--;
            if (L.at(i, r) != EMPTY) continue;
            L.decor.add(new int[]{kind, i * TILE, (r + 1) * TILE, 1 + rnd.nextInt(2)});
        }
        for (int i = 8; i < L.cols - 8; i += 9) {
            L.decor.add(new int[]{6, i * TILE + 4, (ground - 5) * TILE, 1}); // torch on the wall
        }

        // ---- exit ----
        int ex = L.cols - 8;
        for (int r = ground - 4; r < ground; r++) L.set(ex, r, EXIT);
        L.exitX = ex * TILE;
        L.exitY = (ground - 4) * TILE;

        // ---- level 10: boss arena outside the pyramid ----
        if (index == 9) {
            L.arenaX = (L.cols - 40) * TILE;
            for (int i = 0; i < L.cols; i++) {
                if (i * TILE >= L.arenaX) {
                    for (int r = ground; r < ROWS; r++) L.set(i, r, r == ground ? SOLID : STONE2);
                }
            }
        }
        return L;
    }

    // ---- theme colours ----
    public static int stone(int theme) {
        switch (theme) {
            case 0: return 0xFFC9A46A;
            case 1: return 0xFF8A5340;
            case 2: return 0xFF55706E;
            case 3: return 0xFF8A6A46;
            case 4: return 0xFF46604A;
            case 5: return 0xFF5F4A6E;
            case 6: return 0xFFB08A3E;
            case 7: return 0xFF7E3E3E;
            case 8: return 0xFF33415C;
            default: return 0xFFC9A46A;
        }
    }

    public static int bgTop(int theme) {
        switch (theme) {
            case 0: return 0xFF2A1D16;
            case 1: return 0xFF1A0E0C;
            case 2: return 0xFF10201E;
            case 3: return 0xFF1C1410;
            case 4: return 0xFF0E1810;
            case 5: return 0xFF16101C;
            case 6: return 0xFF1E1508;
            case 7: return 0xFF180E0E;
            case 8: return 0xFF0A0E18;
            default: return 0xFF0B1020;
        }
    }

    public static int bgBottom(int theme) {
        switch (theme) {
            case 0: return 0xFF5A4430;
            case 1: return 0xFF3A1E14;
            case 2: return 0xFF1C3A36;
            case 3: return 0xFF3A2C20;
            case 4: return 0xFF1A3020;
            case 5: return 0xFF2C2036;
            case 6: return 0xFF3E2C10;
            case 7: return 0xFF3A1A1A;
            case 8: return 0xFF16203A;
            default: return 0xFF2A1C3A;
        }
    }

    public static int glow(int theme) {
        switch (theme) {
            case 1: return 0xFFFF7A2A;
            case 2: return 0xFF6FE0F0;
            case 4: return 0xFF8CE06A;
            case 5: return 0xFFB07AE0;
            case 6: return 0xFFF0C040;
            case 8: return 0xFF7FA8FF;
            default: return 0xFFFFC860;
        }
    }
}
