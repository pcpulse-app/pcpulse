package com.mdibrahim.ruqyah;

/** ornaments, all drawn in code: geometric pattern, medallions, dividers, prayer beads */
public class Art {
    public static final int WHITE = 0xFFFFFFFF, PAPER = 0xFFFFFDF7, CREAM = 0xFFF8F3E6, CREAM_D = 0xFFEFE6CF;
    public static final int TEAL = 0xFF0E5A4F, TEAL_L = 0xFF17796A, TEAL_PALE = 0xFFE7F1EE;
    public static final int GOLD = 0xFFC8A24A, GOLD_L = 0xFFE7CE92, GOLD_D = 0xFF9A7A2E;
    public static final int INK = 0xFF22302E, MUTED = 0xFF7C8B87, LINE = 0xFFE9E1CC;

    /** faint eight point star lattice, used behind headers */
    public static void pattern(Px g, float x, float y, float w, float h, int col, float step) {
        g.c.save();
        g.c.clipRect(x, y, x + w, y + h);
        for (float cy = y - step; cy < y + h + step; cy += step) {
            for (float cx = x - step; cx < x + w + step; cx += step) {
                float ox = ((int) ((cy - y) / step) % 2 == 0) ? 0 : step / 2f;
                g.star(cx + ox, cy, step * 0.30f, 8, 0.46f, col);
                g.star(cx + ox, cy, step * 0.14f, 8, 0.46f, col);
            }
        }
        g.c.restore();
    }

    /** a thin gold rule with a star in the middle */
    public static void divider(Px g, float cx, float y, float w) {
        g.line(cx - w / 2, y, cx - 12, y, GOLD_L, 1f);
        g.line(cx + 12, y, cx + w / 2, y, GOLD_L, 1f);
        g.star(cx, y, 5.2f, 8, 0.45f, GOLD);
        g.circle(cx - w / 2 - 2, y, 1.6f, GOLD);
        g.circle(cx + w / 2 + 2, y, 1.6f, GOLD);
    }

    /** octagonal number medallion */
    public static void badge(Px g, float cx, float cy, float r, String num, boolean on) {
        g.star(cx, cy, r, 8, 0.86f, on ? GOLD : CREAM_D);
        g.star(cx, cy, r * 0.80f, 8, 0.86f, on ? PAPER : WHITE);
        g.ktextC(num, cx, cy + r * 0.34f, r * 0.82f, on ? TEAL : MUTED);
    }

    /** gold frame with corner stars, for the header plate */
    public static void plate(Px g, float x, float y, float w, float h) {
        g.rrect(x, y, w, h, 14, PAPER);
        g.frame(x, y, w, h, 14, GOLD_L, 1.4f);
        g.frame(x + 4, y + 4, w - 8, h - 8, 11, 0x55C8A24A, 0.8f);
        float[][] cs = {{x + 9, y + 9}, {x + w - 9, y + 9}, {x + 9, y + h - 9}, {x + w - 9, y + h - 9}};
        for (float[] c : cs) g.star(c[0], c[1], 3.4f, 4, 0.42f, GOLD);
    }

    /** mihrab style arch outline */
    public static void arch(Px g, float cx, float top, float w, float h, int col, float sw) {
        float half = w / 2f;
        float shoulder = top + half * 0.95f;
        g.line(cx - half, top + h, cx - half, shoulder, col, sw);
        g.line(cx + half, top + h, cx + half, shoulder, col, sw);
        g.arc(cx, shoulder, half, 180f, 180f, col, sw);
    }

    /** a small prayer bead string, drawn for the icon preview */
    public static void beads(Px g, float cx, float cy, float r, int bead, int string) {
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 0.15 + i * (Math.PI * 1.7) / 11.0;
            float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r * 0.92f;
            g.line(cx, cy - r * 1.28f, x, y, string, 1.2f);
            g.circle(x, y, r * 0.115f, bead);
            g.circle(x - r * 0.03f, y - r * 0.03f, r * 0.045f, 0x55FFFFFF);
        }
        g.line(cx, cy - r * 1.28f, cx, cy - r * 0.62f, string, 1.6f);
        g.circle(cx, cy - r * 1.34f, r * 0.075f, bead);
    }
}
