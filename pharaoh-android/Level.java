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
        if (index == 9) return arena();
        Level L = new Level();
        L.index = index;
        L.theme = index;
        L.seed = 1000 + index * 7919;
        Random rnd = new Random(L.seed);
        // 1.0.8: one level is about a minute, not three. The player runs at a measured 104 px/s,
        // so the length is solved from the target time: pure running 41s on level 1 rising to 53s
        // on level 10. A normal player adds ~10% for jumps and fights, which keeps every level
        // inside the 45-60s window without guessing.
        float targetSec = 41f + 12f * index / 9f;
        L.cols = 8 + Math.round(targetSec * 104f / TILE) + rnd.nextInt(10);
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
                int r = ground - 3;                 // 3 tiles up: the jump clears 3.6, and the hero sprite needs the headroom
                for (int i = 0; i < w; i++) L.set(c + i, r, PLAT);
                for (int i = 0; i < w; i++) L.items.add(new int[]{0, (c + i) * TILE + 4, r * TILE - 6});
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
                for (int i = 1; i < w - 1; i++) L.set(c + i, ground - 5, PLAT);
                L.items.add(new int[]{1, (c + w / 2) * TILE, (ground - 5) * TILE - 5});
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

        // ---- post-pass: floating platforms are solid now, so a platform must never sit over the
        // run-up or the landing of a pit, step or spike notch: 16px of headroom under a platform
        // leaves no jump, and a pit at the platform's edge would be an unjumpable life-trap.
        // Trim platform tiles at the ledge column and its neighbours (the takeoff and landing spots),
        // and drop the coins they carried.
        boolean[] edge = new boolean[L.cols];
        for (int c2 = 1; c2 < L.cols; c2++) {
            int a = L.surfaceRow(c2 - 1), b = L.surfaceRow(c2);
            boolean sa = a >= 0 && L.at(c2 - 1, a) != SPIKE, sb = b >= 0 && L.at(c2, b) != SPIKE;
            if (a != b || !sa || !sb) edge[c2] = true;
        }
        ArrayList<int[]> trimmed = new ArrayList<int[]>();
        for (int c2 = 0; c2 < L.cols; c2++) {
            if (!edge[c2]) continue;
            for (int q = c2 - 1; q <= c2 + 1; q++) {
                if (q < 0 || q >= L.cols) continue;
                for (int r = 0; r < ROWS; r++)
                    if (L.at(q, r) == PLAT) { L.set(q, r, EMPTY); trimmed.add(new int[]{q, r}); }
            }
        }
        for (int[] tr : trimmed)
            for (int i = L.items.size() - 1; i >= 0; i--) {
                int[] it = L.items.get(i);
                if (it[0] != 0 || it[1] / TILE != tr[0]) continue;
                if (it[2] < tr[1] * TILE - 10 || it[2] > tr[1] * TILE - 2) continue;
                // the platform under this coin is gone: drop the coin to the ground below it if that
                // spot is walkable, so the level keeps its coins instead of losing them
                int sr = L.surfaceRow(tr[0]);
                if (sr >= 0 && L.at(tr[0], sr) != SPIKE) it[2] = sr * TILE - 6;
                else L.items.remove(i);
            }

        // ---- enemies ----
        // 1.0.10: an enemy is only placed on real, flat, walkable ground. The old test used
        // solidAt(), which counts the one-way floating ledges as solid, so a monster could spawn on
        // a ledge 2 tiles up in the air, and because a walking monster never turned at an edge it
        // then paced along the ledge and off the end, hovering over the gap for the rest of the
        // level where the player could neither reach nor fight it. Placement now uses surfaceRow()
        // (which ignores ledges), demands flat ground with headroom, and is re-checked afterwards.
        int count = 7 + index;
        int placed = 0, tries = 0;
        while (placed < count && tries < 1200) {
            tries++;
            int col = 20 + rnd.nextInt(Math.max(1, L.cols - 45));
            int r = L.surfaceRow(col);                          // real ground: ledges do not count
            if (r < 3 || r > ground) continue;                  // no ground / pit / off the level
            if (L.at(col, r) != SOLID) continue;                // must be the ground tile itself
            if (L.at(col, r - 1) != EMPTY || L.at(col, r - 2) != EMPTY) continue;   // headroom
            if (L.surfaceRow(col - 1) != r || L.surfaceRow(col + 1) != r) continue; // flat: it can walk
            boolean near = false;
            for (int[] o : L.enemies) if (Math.abs(o[1] / TILE - col) < 7) { near = true; break; }
            if (near) continue;
            L.enemies.add(new int[]{rnd.nextInt(15), col * TILE + 8, r * TILE});
            placed++;
        }
        // safety net: drop any spawn that is not standing on the ground with room to stand
        for (int i = L.enemies.size() - 1; i >= 0; i--) {
            int[] e = L.enemies.get(i);
            int c2 = e[1] / TILE, r2 = e[2] / TILE;
            if (L.at(c2, r2) != SOLID || L.at(c2, r2 - 1) != EMPTY) L.enemies.remove(i);
        }

        // ---- coins and jewels along the path ----
        for (int i = 0; i < L.cols; i += 3) {
            int r = ground - 1;
            while (r > 1 && !L.solidAt(i, r + 1)) r--;
            if (r <= 2 || L.at(i, r) != EMPTY) continue; // pits and occupied cells get nothing
            boolean wantCoin = rnd.nextInt(100) < 42;
            boolean wantJewel = rnd.nextInt(100) < 4;
            // ground coins only on flat ground: never beside a step edge, a pit or in a pocket
            boolean flat = L.surfaceRow(i - 1) == L.surfaceRow(i) && L.surfaceRow(i + 1) == L.surfaceRow(i);
            if (wantCoin && flat) L.items.add(new int[]{0, i * TILE + 4, (r + 1) * TILE - 6});
            if (wantJewel) L.items.add(new int[]{1, i * TILE + 4, (r + 1) * TILE - 5});
        }
        // hearts: 2 per level, spread out
        for (int k = 0; k < 2; k++) {
            int col = 40 + rnd.nextInt(Math.max(1, L.cols - 80));
            int r = ground - 1;
            while (r > 1 && !L.solidAt(col, r + 1)) r--;
            if (r <= 2) continue;
            L.items.add(new int[]{2, col * TILE + 4, (r + 1) * TILE - 6});
        }
        // papyrus: one per level, near the middle
        int pcol = L.cols / 2 + rnd.nextInt(20) - 10;
        int pr = ground - 1;
        while (pr > 1 && !L.solidAt(pcol, pr + 1)) pr--;
        if (pr > 2) L.items.add(new int[]{3, pcol * TILE, (pr + 1) * TILE - 8});
        // khopesh pickup in level 1 near the start
        if (index == 0) L.items.add(new int[]{4, 26 * TILE, ground * TILE - 8});

        // ---- pickup safety pass: no pickup may intersect a solid tile ----
        // exact drawn extents per kind: half-width, top, bottom (coin, jewel, heart, papyrus, khopesh)
        int[] hw = {4, 3, 4, 5, 3}, top = {4, 6, 3, 7, 9}, bot = {4, 2, 3, 5, 6};
        for (int i = L.items.size() - 1; i >= 0; i--) {
            int[] it = L.items.get(i);
            int k = it[0] >= 0 && it[0] < 5 ? it[0] : 4;
            int lift = 0;
            while (lift < 3 && L.boxHits(it[1] - hw[k], it[2] - top[k], 2 * hw[k], top[k] + bot[k])) { it[2] -= TILE; lift++; }
            if (L.boxHits(it[1] - hw[k], it[2] - top[k], 2 * hw[k], top[k] + bot[k])) L.items.remove(i);
        }

        // ---- decor ----
        for (int i = 6; i < L.cols - 6; i += 4 + rnd.nextInt(5)) {
            int kind = rnd.nextInt(5); // kind 5 (the purple jar) is removed from the game
            int r = ground - 1;
            while (r > 1 && !L.solidAt(i, r + 1)) r--;
            if (L.at(i, r) != EMPTY) continue;
            L.decor.add(new int[]{kind, i * TILE, (r + 1) * TILE, 1 + rnd.nextInt(2)});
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
        L.placeTorches();

        // ---- 1.0.8: the two hearts and the papyrus are per-level promises, so put back any that
        // the safety passes dropped (a heart could land on a pit or a spike and be removed) ----
        int heartsNow = 0, papsNow = 0;
        for (int[] it : L.items) { if (it[0] == 2) heartsNow++; else if (it[0] == 3) papsNow++; }
        for (int k = heartsNow; k < 2; k++) if (!L.placePickup(2)) break;
        // the papyrus is not a midpoint pickup any more: it stands just before the gate, so he reads
        // it and then walks into the door. Placed for every level, not only when one is missing.
        for (int i = L.items.size() - 1; i >= 0; i--) if (L.items.get(i)[0] == 3) L.items.remove(i);
        if (!L.placePapyrus()) L.placePickup(3);

        // ---- final pass: no coin may overlap anything (tiles, decor, enemies, door, chest, other pickups) ----
        for (int pass = 0; pass < 3; pass++)
            for (int i = L.items.size() - 1; i >= 0; i--) {
                int[] it = L.items.get(i);
                if (it[0] > 1 || coinProblem(L, it) == null) continue;
                int lift = 0;
                while (lift < 2 && coinProblem(L, it) != null) { it[2] -= TILE; lift++; }
                if (coinProblem(L, it) != null) L.items.remove(i);
            }
        return L;
    }

    /** put a pickup on the first flat, walkable column nearest the middle of the level */
    /** the papyrus stands a short walk before the gate: flat walkable ground on the line he runs,
     *  clear of the chest beside the gate and clear of the gate art itself. */
    boolean placePapyrus() {
        int gate = cols - 8;
        for (int d = 4; d <= 8; d++) {
            int c = gate - d;
            if (c < 4) continue;
            int sr = surfaceRow(c);
            if (sr < 4 || at(c, sr) == SPIKE) continue;
            int r = sr - 1;                       // the empty row he stands in
            if (at(c, r) != EMPTY || at(c, r - 1) != EMPTY) continue;
            if (surfaceRow(c - 1) != sr || surfaceRow(c + 1) != sr) continue;  // flat, no ledge edge
            items.add(new int[]{3, c * TILE + 4, (r + 1) * TILE - 6});
            return true;
        }
        return false;
    }

    boolean placePickup(int kind) {
        int mid = cols / 2;
        for (int d = 0; d < cols; d++) {
            for (int s = 0; s <= 1; s++) {
                int c = s == 0 ? mid + d : mid - d;
                if (c < 30 || c > cols - 40) continue;
                int sr = surfaceRow(c);
                if (sr < 4 || at(c, sr) == SPIKE) continue;
                int r = sr - 1;                     // the empty row the player stands in
                if (at(c, r) != EMPTY || at(c, r - 1) != EMPTY) continue;
                if (surfaceRow(c - 1) != sr || surfaceRow(c + 1) != sr) continue;
                items.add(new int[]{kind, c * TILE + 4, (r + 1) * TILE - 6});
                return true;
            }
        }
        return false;
    }

    /** every torch stands on the ground line under its own column; when that column is a pit, a spike, a
     *  step edge, the exit or an enemy, it slides to the nearest column that has clear flat ground. */
    /** level 10 is the boss arena, not a full level: one closed hall, the player against Anubis,
     *  a floor full of hearts so the fight can be learned, and the temple gate at the far end that
     *  stays barred until he falls. Walking into that gate is what plays the ending. */
    public static Level arena() {
        Level L = new Level();
        L.index = 9;
        L.theme = 9;
        L.seed = 9001;
        L.cols = 34;
        L.t = new byte[L.cols * ROWS];
        int ground = 15;
        for (int c = 0; c < L.cols; c++)
            for (int r = ground; r < ROWS; r++) L.set(c, r, r == ground ? SOLID : STONE2);
        // closed walls floor to ceiling at both ends: the fight cannot be walked out of
        for (int r = 0; r < ROWS; r++) {
            L.set(0, r, SOLID); L.set(1, r, SOLID);
            L.set(L.cols - 1, r, SOLID); L.set(L.cols - 2, r, SOLID);
        }
        // two perches, one on each side of the hall, for jumping over him
        // 2 tiles up, the same hop every other level uses, so the perch is reachable in one jump
        for (int i = 0; i < 4; i++) { L.set(9 + i, ground - 3, PLAT); L.set(21 + i, ground - 3, PLAT); }
        // the temple gate, standing against the far wall on the floor line
        int ex = L.cols - 4;
        for (int r = ground - 4; r < ground; r++) L.set(ex, r, EXIT);
        L.exitX = ex * TILE;
        L.exitY = (ground - 4) * TILE;
        // the tenth papyrus stands inside the arena door, and Anubis does not come out until Karim
        // has walked past it and read it
        L.items.add(new int[]{3, 8 * TILE + 4, ground * TILE - 6});
        L.arenaX = 200;
        // many hearts: eight along the floor, spread so there is always one within reach
        for (int k = 0; k < 8; k++) L.items.add(new int[]{2, (7 + k * 3) * TILE + 4, ground * TILE - 12});
        L.placeTorches();
        return L;
    }

    private void placeTorches() {
        for (int i = 8; i < cols - 8; i += 9) {
            int pick = -1;
            for (int d = 0; d <= 8 && pick < 0; d++) {
                if (torchFits(i + d)) pick = i + d;
                else if (d > 0 && torchFits(i - d)) pick = i - d;
            }
            if (pick < 0) continue; // no clear ground anywhere near: drop it rather than float it
            decor.add(new int[]{6, pick * TILE + TILE / 2, surfaceRow(pick) * TILE, 1});
        }
    }

    private boolean torchFits(int c) {
        if (c < 4 || c >= cols - 4) return false;
        int sr = surfaceRow(c);
        if (sr < 1 || sr >= ROWS) return false;                                  // pit or spike: no ground
        if (at(c, sr - 1) != EMPTY || at(c, sr - 2) != EMPTY) return false;      // no headroom, or a wall/platform there
        if (surfaceRow(c - 1) != sr || surfaceRow(c + 1) != sr) return false;    // flat ground, never a ledge edge
        float x = c * TILE + TILE / 2f, y = sr * TILE;
        if (ov(x - 8, y - 18, x + 8, y, exitX - 104, exitY - 36, exitX + 66, exitY + 66)) return false;
        for (int[] d : decor)
            if (ov(x - 8, y - 18, x + 8, y, d[1] - 10, d[2] - 46, d[1] + 20, d[2])) return false;
        for (int[] e : enemies)
            if (ov(x - 8, y - 18, x + 8, y, e[1] - 16, e[2] - 40, e[1] + 16, e[2] + 4)) return false;
        return true;
    }

    private static boolean ov(float ax0, float ay0, float ax1, float ay1, float bx0, float by0, float bx1, float by1) {
        return ax0 < bx1 && ax1 > bx0 && ay0 < by1 && ay1 > by0;
    }

    /** null if the coin sits in clear air, else what it overlaps. Coin drawn box is about 11x11 around (x,y). */
    public static String coinProblem(Level L, int[] it) {
        boolean jw = it[0] == 1; // diamond is a little wider/taller than the coin
        float x0 = it[1] - (jw ? 7 : 6), x1 = it[1] + (jw ? 7 : 6), y0 = it[2] - (jw ? 9 : 6), y1 = it[2] + (jw ? 5 : 6);
        int c0 = (int) Math.floor(x0 / TILE), c1 = (int) Math.floor((x1 - 1) / TILE);
        int r0 = (int) Math.floor(y0 / TILE), r1 = (int) Math.floor((y1 - 1) / TILE);
        for (int r = r0; r <= r1; r++)
            for (int c = c0; c <= c1; c++) {
                byte b = L.at(c, r);
                if (b != EMPTY) return "tile";
            }
        for (int[] d : L.decor) {
            float dx = d[1], dy = d[2];
            switch (d[0]) {
                case 0: if (ov(x0, y0, x1, y1, dx - 3, dy - 22, dx + 16, dy)) return "jar"; break;
                case 1: if (ov(x0, y0, x1, y1, dx - 3, dy - 46, dx + 20, dy)) return "sarcophagus"; break;
                case 2: if (ov(x0, y0, x1, y1, dx - 10, dy - 46, dx + 18, dy)) return "column"; break;
                case 3: if (ov(x0, y0, x1, y1, dx - 1, dy - 9, dx + 15, dy)) return "treasure"; break;
                case 4: if (ov(x0, y0, x1, y1, dx - 1, dy - 13, dx + 21, dy)) return "treasure"; break;
                case 6: if (ov(x0, y0, x1, y1, dx - 8, dy - 16, dx + 8, dy)) return "torch"; break;
                default: break;
            }
        }
        for (int[] e : L.enemies)
            if (ov(x0, y0, x1, y1, e[1] - 16, e[2] - 40, e[1] + 16, e[2] + 4)) return "enemy";
        if (ov(x0, y0, x1, y1, L.exitX - 104, L.exitY - 36, L.exitX + 66, L.exitY + 66)) return "exit/chest";
        for (int[] o : L.items)
            if (o != it && o[0] != it[0] && ov(x0, y0, x1, y1, o[1] - 8, o[2] - 12, o[1] + 8, o[2] + 8)) return "pickup";
        int col = it[1] / TILE, row = it[2] / TILE, drop = -1;
        for (int r = row + 1; r < ROWS; r++) if (L.solidAt(col, r)) { drop = r - row; break; }
        if (drop < 0 || drop > 3) return "unreachable";
        return null;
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

    /** floor colour: each level's ground takes its own backdrop palette, lifted just enough to
     *  separate the walkable surface from the wall behind it. */
    public static int ground(int theme) {
        switch (theme) {
            case 0: return 0xFF4E5872;   // level 1: cold blue hall
            case 1: return 0xFF9A6A34;   // level 2: golden wall
            case 2: return 0xFF8E6234;   // level 3: pale hieroglyph wall
            case 3: return 0xFF96603A;   // level 4: warm sphinx hall
            case 4: return 0xFF77604A;   // level 5: grey-brown door
            case 5: return 0xFF96602F;   // level 6
            case 6: return 0xFF9A6032;   // level 7
            case 7: return 0xFF9C6E33;   // level 8
            case 8: return 0xFF6E4A30;   // level 9: darkest hall
            case 9: return 0xFFB07A34;   // level 10: bright amber door
            default: return 0xFF9A6A34;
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
