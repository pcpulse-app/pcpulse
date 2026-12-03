package com.mdibrahim.sharena;

import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;

/** Sky, skyline, road and the building walls of the street. */
public class World {
    public static class Pal {
        public int skyTop, skyMid, skyBot, sun, haze, tint, asphalt, asphaltFar, pave, rim;
        public float tintT, lamp;
    }

    static final int[][] ZONES = {
            // sunset
            {0xFF5B4AA6, 0xFFFF9A5C, 0xFFFFD983, 0xFFFFF3B8, 0xFFFFC98A, 0xFFFFFFFF, 0xFF6A5A58, 0xFFB08A6A, 0xFFC9A57A, 0xFF8B3A2E},
            // night
            {0xFF080C34, 0xFF29286E, 0xFF8A5CA8, 0xFFF4F1FF, 0xFF5B4A92, 0xFF141A4C, 0xFF343446, 0xFF4C4670, 0xFF625C7C, 0xFF3A2250},
            // morning
            {0xFF3C9CFF, 0xFF8DD0FF, 0xFFFFF0C8, 0xFFFFFCE0, 0xFFE2F2FF, 0xFFFFFFFF, 0xFF70706E, 0xFFB5B2A8, 0xFFD9C9A5, 0xFFB04A3A}
    };
    static final float[] TINT_T = {0f, 0.52f, 0f};
    static final float[] LAMP = {0.12f, 1f, 0f};

    public static void blend(Pal o, int za, int zb, float t) {
        int[] a = ZONES[za], b = ZONES[zb];
        o.skyTop = Gfx.mix(a[0], b[0], t);
        o.skyMid = Gfx.mix(a[1], b[1], t);
        o.skyBot = Gfx.mix(a[2], b[2], t);
        o.sun = Gfx.mix(a[3], b[3], t);
        o.haze = Gfx.mix(a[4], b[4], t);
        o.tint = Gfx.mix(a[5], b[5], t);
        o.asphalt = Gfx.mix(a[6], b[6], t);
        o.asphaltFar = Gfx.mix(a[7], b[7], t);
        o.pave = Gfx.mix(a[8], b[8], t);
        o.rim = Gfx.mix(a[9], b[9], t);
        o.tintT = TINT_T[za] + (TINT_T[zb] - TINT_T[za]) * t;
        o.lamp = LAMP[za] + (LAMP[zb] - LAMP[za]) * t;
    }

    static final int[] WALL = {0xFFE8C48A, 0xFFD9906A, 0xFFF0DDB0, 0xFFE2A9A0, 0xFFB9D1B0, 0xFFD6A25A, 0xFFEBC98E, 0xFFC98D79};
    static final int[] AWN1 = {0xFFD63A3A, 0xFF2E8B57, 0xFF2D6FB8, 0xFFE07B1E};
    static final String[] SIGNS = {"فرن بلدي", "عطارة", "كشري", "قهوة", "صيدلية", "بقالة", "عصير قصب", "ملابس", "حلويات", "مكتبة"};
    static final int[] SIGN_COL = {0xFF7A3E1D, 0xFF1F6B4B, 0xFF9B2C2C, 0xFF3C2A6B, 0xFF1F7A5C, 0xFF2D5D8C, 0xFF3E7A1F, 0xFF8A3A68, 0xFF7B3B2A, 0xFF2B4B7A};

    static final int SEG = 6;
    static Matrix mtx = new Matrix();
    static float[] mv = new float[9];

    // wall-plane point
    static float wx(Gfx g, int side, float d, float o) {
        return g.cx + side * (Gfx.WALLX - o) * g.LW * g.s(d);
    }

    static float wy(Gfx g, float d, float v) {
        float s = g.s(d);
        return g.py(s) - v * g.LW * s;
    }

    static void wquad(Gfx g, int color, int side, float dA, float vA, float dB, float vB, float o) {
        g.poly(color, wx(g, side, dA, o), wy(g, dA, vA), wx(g, side, dB, o), wy(g, dB, vA), wx(g, side, dB, o), wy(g, dB, vB), wx(g, side, dA, o), wy(g, dA, vB));
    }

    static int lit(Pal pal, int c) {
        return pal.tintT <= 0 ? c : Gfx.mix(c, pal.tint, pal.tintT);
    }

    // ---------------------------------------------------------------- sky
    public static void sky(Gfx g, Pal pal, float time) {
        float hz = g.hz;
        g.vgrad(0, 0, g.W, hz * 0.62f, pal.skyTop, pal.skyMid);
        g.vgrad(0, hz * 0.62f - 1, g.W, hz + 2, pal.skyMid, pal.skyBot);
        // stars
        if (pal.lamp > 0.5f) {
            for (int i = 0; i < 70; i++) {
                float x = Gfx.hash(i * 7 + 1) * g.W, y = Gfx.hash(i * 13 + 5) * hz * 0.75f;
                float tw = 0.5f + 0.5f * (float) Math.sin(time * (1 + Gfx.hash(i) * 2) + i);
                g.circ(x, y, (0.8f + Gfx.hash(i + 99) * 1.6f) * g.u, Gfx.alpha(0xFFFFFFFF, (pal.lamp - 0.5f) * 2 * (0.35f + 0.55f * tw)));
            }
        }
        // sun or moon
        float sx = g.cx, sy = hz - g.H * 0.085f;
        g.glow(sx, sy, 380 * g.u, 0, 0.85f);
        g.glow(sx, sy, 150 * g.u, 1, 0.6f);
        g.circ(sx, sy, 46 * g.u, pal.sun);
        g.circ(sx, sy, 38 * g.u, Gfx.alpha(0xFFFFFFFF, 0.55f));
        if (pal.lamp > 0.8f) { // moon bite
            g.circ(sx + 14 * g.u, sy - 8 * g.u, 36 * g.u, pal.skyBot);
        }
        // clouds
        for (int i = 0; i < 6; i++) {
            float cxp = ((Gfx.hash(i * 3 + 2) * g.W * 1.6f + time * (6 + i * 2) * g.u) % (g.W * 1.6f)) - g.W * 0.3f;
            float cyp = hz * (0.18f + 0.5f * Gfx.hash(i * 5 + 8));
            float w = (90 + 80 * Gfx.hash(i + 40)) * g.u;
            int cc = Gfx.alpha(Gfx.mix(0xFFFFFFFF, pal.skyMid, 0.35f), 0.5f - 0.3f * pal.lamp);
            g.oval(cxp - w, cyp - w * 0.17f, cxp + w, cyp + w * 0.17f, cc);
            g.oval(cxp - w * 0.6f, cyp - w * 0.3f, cxp + w * 0.5f, cyp + w * 0.1f, cc);
        }
        // birds
        for (int i = 0; i < 5; i++) {
            float bx = ((time * (30 + i * 9) * g.u + i * 200 * g.u) % (g.W + 200 * g.u)) - 100 * g.u;
            float by = hz * (0.3f + 0.12f * i) + (float) Math.sin(time * 2 + i) * 8 * g.u;
            float fl = (float) Math.sin(time * 9 + i * 2) * 5 * g.u;
            g.path.reset();
            g.path.moveTo(bx - 9 * g.u, by - fl);
            g.path.quadTo(bx - 3 * g.u, by - 4 * g.u, bx, by);
            g.path.quadTo(bx + 3 * g.u, by - 4 * g.u, bx + 9 * g.u, by - fl);
            g.strokePath(g.path, 2f * g.u, Gfx.alpha(0xFF2A1840, 0.7f));
        }
    }

    // ----------------------------------------------------------- skyline
    static void minaret(Gfx g, float x, float base, float h, float w, int col) {
        g.rect(x - w / 2, base - h, x + w / 2, base, col);
        g.rect(x - w * 0.8f, base - h * 0.62f, x + w * 0.8f, base - h * 0.57f, col);
        g.rect(x - w * 0.7f, base - h * 0.95f, x + w * 0.7f, base - h * 0.9f, col);
        g.poly(col, x - w * 0.55f, base - h, x + w * 0.55f, base - h, x, base - h - w * 2.2f);
        g.circ(x, base - h - w * 2.3f, w * 0.18f, col);
    }

    static void dome(Gfx g, float x, float base, float r, int col) {
        g.rect(x - r, base - r * 0.7f, x + r, base, col);
        g.path.reset();
        g.path.moveTo(x - r, base - r * 0.7f);
        g.path.cubicTo(x - r, base - r * 2.0f, x + r, base - r * 2.0f, x + r, base - r * 0.7f);
        g.path.close();
        g.fillPath(g.path, col);
        g.rect(x - 1.2f * g.u, base - r * 1.85f - 12 * g.u, x + 1.2f * g.u, base - r * 1.5f, col);
    }

    public static void skyline(Gfx g, Pal pal, float dist) {
        float base = g.hz + 3 * g.u;
        int far = Gfx.mix(pal.haze, 0xFF5A3A78, 0.35f + 0.25f * pal.lamp);
        int near = Gfx.mix(pal.haze, 0xFF3A2358, 0.62f + 0.2f * pal.lamp);
        float off = (dist * 0.02f) % 1f;
        for (int layer = 0; layer < 2; layer++) {
            int col = layer == 0 ? far : near;
            float amp = layer == 0 ? 1f : 0.7f;
            int n = layer == 0 ? 20 : 14;
            for (int i = 0; i < n; i++) {
                float x = (i + 0.5f) * g.W / n + (Gfx.hash(i * 11 + layer) - 0.5f) * 30 * g.u;
                float w = (24 + 34 * Gfx.hash(i * 3 + layer * 50)) * g.u * (layer == 0 ? 0.8f : 1f);
                float h = (40 + 100 * Gfx.hash(i * 5 + layer * 70)) * g.u * amp;
                float k = Gfx.hash(i * 17 + layer * 9);
                if (k < 0.18f) minaret(g, x, base, h * 1.35f, w * 0.22f, col);
                else if (k < 0.30f) dome(g, x, base, w * 0.55f, col);
                else {
                    g.rect(x - w / 2, base - h, x + w / 2, base, col);
                    if (k > 0.8f) g.rect(x - w * 0.3f, base - h - 10 * g.u, x + w * 0.3f, base - h, col);
                }
            }
        }
        // palms
        int pc = Gfx.mix(0xFF2A1840, pal.haze, 0.3f);
        for (int i = 0; i < 4; i++) {
            float x = g.W * (0.08f + i * 0.28f) + Gfx.hash(i + 200) * 40 * g.u;
            float h = (95 + Gfx.hash(i + 300) * 50) * g.u;
            g.line(x, base, x + 4 * g.u, base - h, 5 * g.u, pc);
            for (int f = 0; f < 7; f++) {
                float a = (float) (-Math.PI + f * Math.PI / 6f);
                g.path.reset();
                g.path.moveTo(x + 4 * g.u, base - h);
                g.path.quadTo(x + 4 * g.u + (float) Math.cos(a) * 24 * g.u, base - h + (float) Math.sin(a) * 30 * g.u - 12 * g.u, x + 4 * g.u + (float) Math.cos(a) * 46 * g.u, base - h + (float) Math.sin(a) * 18 * g.u + 14 * g.u);
                g.strokePath(g.path, 3.2f * g.u, pc);
            }
        }
        // horizon haze
        g.vgrad(0, base - 70 * g.u, g.W, base + 6 * g.u, Gfx.alpha(pal.haze, 0f), Gfx.alpha(pal.haze, 0.85f));
    }

    // ------------------------------------------------------------- ground
    static void gq(Gfx g, int color, float l0, float l1, float d0, float d1) {
        float s0 = g.s(d0), s1 = g.s(d1);
        g.poly(color, g.px(l0, s0), g.py(s0), g.px(l1, s0), g.py(s0), g.px(l1, s1), g.py(s1), g.px(l0, s1), g.py(s1));
    }

    public static void ground(Gfx g, Pal pal, float dist) {
        float hz = g.hz;
        g.vgrad(0, hz, g.W, g.H, pal.asphaltFar, pal.asphalt);
        // end of street light
        g.glow(g.cx, hz + 6 * g.u, 120 * g.u, 5, 0.35f);
        // pavements
        int pave = lit(pal, pal.pave);
        gq(g, pave, 1.5f, Gfx.WALLX + 0.1f, -7f, 150f);
        gq(g, pave, -Gfx.WALLX - 0.1f, -1.5f, -7f, 150f);
        // pavement tile lines
        float step = 2f;
        float o = dist % step;
        for (float d = -8f - o; d < 60; d += step) {
            float d0 = d + step;
            if (d0 < -7) continue;
            float s = g.s(Math.max(d0, -7f));
            g.line(g.px(1.5f, s), g.py(s), g.px(Gfx.WALLX, s), g.py(s), Math.max(0.6f, 1.4f * s * g.u), Gfx.alpha(0xFF000000, 0.12f));
            g.line(g.px(-1.5f, s), g.py(s), g.px(-Gfx.WALLX, s), g.py(s), Math.max(0.6f, 1.4f * s * g.u), Gfx.alpha(0xFF000000, 0.12f));
        }
        // road bands
        float band = 4f;
        float ob = dist % (band * 2);
        for (float d = -8f - ob; d < 110; d += band * 2) {
            float a = Math.max(d, -7f), b = d + band;
            if (b < -7) continue;
            gq(g, Gfx.alpha(0xFF000000, 0.06f), -1.5f, 1.5f, a, b);
        }
        // building shadows on road (long evening shadows)
        int si = (int) Math.floor(dist / SEG);
        for (int i = si - 1; i < si + 20; i++) {
            float d0 = i * SEG - dist, d1 = d0 + SEG * (0.55f + 0.4f * Gfx.hash(i + 4));
            if (d1 < -7) continue;
            d0 = Math.max(d0, -7);
            float w = 0.5f + 1.2f * Gfx.hash(i * 3 + 1);
            float fade = Math.min(0.28f, 0.28f * (1 - d0 / 130f));
            gq(g, Gfx.alpha(0xFF1A0E30, fade * (1 - 0.7f * pal.lamp)), -1.5f, -1.5f + w, d0, d1);
            float w2 = 0.4f + 1.0f * Gfx.hash(i * 7 + 2);
            gq(g, Gfx.alpha(0xFF1A0E30, fade * (1 - 0.7f * pal.lamp)), 1.5f - w2, 1.5f, d0, d1);
        }
        // road patches, cracks and manholes
        int bi = (int) Math.floor(dist / 10f);
        for (int i = bi - 1; i < bi + 12; i++) {
            float z = i * 10f;
            float d = z + 10f * Gfx.hash(i + 31) - dist;
            if (d < -6 || d > 110) continue;
            float s = g.s(d);
            float lane = (Gfx.hash(i * 5 + 9) - 0.5f) * 2.4f;
            float k = Gfx.hash(i * 3 + 7);
            if (k < 0.3f) { // manhole
                g.oval(g.px(lane, s) - 0.26f * g.LW * s, g.py(s) - 0.05f * g.LW * s, g.px(lane, s) + 0.26f * g.LW * s, g.py(s) + 0.07f * g.LW * s, 0xFF2B2630);
                g.oval(g.px(lane, s) - 0.21f * g.LW * s, g.py(s) - 0.035f * g.LW * s, g.px(lane, s) + 0.21f * g.LW * s, g.py(s) + 0.04f * g.LW * s, 0xFF4A4452);
            } else if (k < 0.65f) { // patch
                g.poly(Gfx.alpha(0xFF000000, 0.14f), g.px(lane - 0.5f, s), g.py(s) - 0.05f * g.LW * s, g.px(lane + 0.5f, s), g.py(s) - 0.04f * g.LW * s, g.px(lane + 0.55f, s), g.py(s) + 0.12f * g.LW * s, g.px(lane - 0.45f, s), g.py(s) + 0.13f * g.LW * s);
            } else { // crack
                g.path.reset();
                float x0 = g.px(lane, s), y0 = g.py(s);
                g.path.moveTo(x0 - 0.4f * g.LW * s, y0);
                g.path.lineTo(x0 - 0.1f * g.LW * s, y0 + 0.05f * g.LW * s);
                g.path.lineTo(x0 + 0.05f * g.LW * s, y0 - 0.02f * g.LW * s);
                g.path.lineTo(x0 + 0.4f * g.LW * s, y0 + 0.06f * g.LW * s);
                g.strokePath(g.path, Math.max(0.8f, 2.2f * s * g.u), Gfx.alpha(0xFF000000, 0.35f));
            }
        }
        // lane dashes
        float dash = 2.2f, gap = 3.0f, per = dash + gap;
        float od = dist % per;
        for (float d = -8f - od; d < 100; d += per) {
            float a = Math.max(d, -7f), b = d + dash;
            if (b < -7) continue;
            gq(g, 0xDDFFF3C8, -0.52f, -0.47f, a, b);
            gq(g, 0xDDFFF3C8, 0.47f, 0.52f, a, b);
        }
        // curbs, red and white like the street
        float cs = 1.5f;
        float oc = dist % (cs * 2);
        for (float d = -8f - oc; d < 55; d += cs) {
            float a = Math.max(d, -7f), b = d + cs;
            if (b < -7) continue;
            boolean red = ((int) Math.floor((d + dist) / cs)) % 2 == 0;
            int cc = red ? 0xFFC8362F : 0xFFF2EBDD;
            gq(g, cc, 1.5f, 1.66f, a, b);
            gq(g, cc, -1.66f, -1.5f, a, b);
        }
        gq(g, 0xFF8B7B6A, 1.5f, 1.66f, 55f, 150f);
        gq(g, 0xFF8B7B6A, -1.66f, -1.5f, 55f, 150f);
    }

    // -------------------------------------------------------------- walls
    static void planeMatrix(Gfx g, int side, float d0, float d1, float v0, float v1, float wpx, float hpx) {
        float dL = side < 0 ? d0 : d1, dR = side < 0 ? d1 : d0;
        float tlx = wx(g, side, dL, 0), tly = wy(g, dL, v1);
        float trx = wx(g, side, dR, 0), try_ = wy(g, dR, v1);
        float blx = wx(g, side, dL, 0), bly = wy(g, dL, v0);
        mv[0] = (trx - tlx) / wpx;
        mv[3] = (try_ - tly) / wpx;
        mv[1] = (blx - tlx) / hpx;
        mv[4] = (bly - tly) / hpx;
        mv[2] = tlx;
        mv[5] = tly;
        mv[6] = 0; mv[7] = 0; mv[8] = 1;
        mtx.setValues(mv);
    }

    static void wall(Gfx g, Pal pal, int side, int i, float d0, float time) {
        float d1 = d0 + SEG;
        if (d1 < -7f) return;
        int key = i * 2 + (side > 0 ? 1 : 0);
        float h = 6.5f + 5.5f * Gfx.hash(key * 3 + 1);
        int base = lit(pal, WALL[(int) (Gfx.hash(key * 5 + 3) * WALL.length) % WALL.length]);
        int type = (int) (Gfx.hash(key * 7 + 11) * 4);
        float dd0 = Math.max(d0, -7f), dd1 = d1;
        // main facade, slightly darker toward the bottom
        wquad(g, base, side, dd0, 0, dd1, h, 0);
        wquad(g, Gfx.alpha(0xFF2A1010, 0.12f), side, dd0, 0, dd1, 1.1f, 0);
        // cornice
        wquad(g, Gfx.shade(base, 1.12f), side, dd0, h, dd1, h + 0.35f, 0.12f);
        wquad(g, Gfx.shade(base, 0.82f), side, dd0, h - 0.18f, dd1, h, 0.0f);
        // building edge pilaster
        wquad(g, Gfx.shade(base, 0.86f), side, d0, 0, d0 + 0.22f, h, 0.1f);
        if (d0 < 70) decorate(g, pal, side, key, d0, d1, h, base, type, time);
        // fog
        float f = Math.max(0f, Math.min(0.85f, (d0 - 8f) / 105f));
        if (f > 0.02f) wquad(g, Gfx.alpha(pal.haze, f), side, dd0, 0, dd1, h + 0.4f, 0.0f);
    }

    static void decorate(Gfx g, Pal pal, int side, int key, float d0, float d1, float h, int base, int type, float time) {
        float s0 = g.s(Math.max(d0, -7f));
        boolean night = pal.lamp > 0.3f;
        // ground floor
        if (type <= 1) {
            // shop opening
            float a = d0 + 0.7f, b = d1 - 0.7f;
            wquad(g, Gfx.shade(0xFF3A2410, 1f), side, a, 0, b, 2.15f, 0.02f);
            int warm = night ? 0xFFFFC862 : 0xFFE6A85A;
            wquad(g, Gfx.alpha(warm, night ? 0.95f : 0.55f), side, a + 0.15f, 0.05f, b - 0.15f, 1.95f, 0.04f);
            // shelf lines and goods
            for (int k = 0; k < 3; k++) {
                float v = 0.55f + k * 0.55f;
                wquad(g, Gfx.alpha(0xFF2A1408, 0.55f), side, a + 0.15f, v, b - 0.15f, v + 0.06f, 0.05f);
                for (int j = 0; j < 4; j++) {
                    float dj = a + 0.4f + j * 0.85f;
                    int gc = ((k + j + key) % 3 == 0) ? 0xFFD08A3A : ((k + j + key) % 3 == 1 ? 0xFF8A4A2A : 0xFFB5C46A);
                    wquad(g, gc, side, dj, v + 0.06f, dj + 0.45f, v + 0.34f, 0.06f);
                }
            }
            // awning with stripes
            int ac = AWN1[(int) (Gfx.hash(key * 13 + 5) * AWN1.length) % AWN1.length];
            int ns = 6;
            for (int k = 0; k < ns; k++) {
                float da = a - 0.35f + (b - a + 0.7f) * k / ns, db = a - 0.35f + (b - a + 0.7f) * (k + 1) / ns;
                int col = k % 2 == 0 ? ac : 0xFFF5EFE2;
                g.poly(col, wx(g, side, da, 0.0f), wy(g, da, 2.45f), wx(g, side, db, 0.0f), wy(g, db, 2.45f), wx(g, side, db, 0.55f), wy(g, db, 2.0f), wx(g, side, da, 0.55f), wy(g, da, 2.0f));
            }
            g.poly(Gfx.alpha(0xFF000000, 0.25f), wx(g, side, a - 0.35f, 0.55f), wy(g, a - 0.35f, 2.0f), wx(g, side, b + 0.35f, 0.55f), wy(g, b + 0.35f, 2.0f), wx(g, side, b + 0.35f, 0.55f), wy(g, b + 0.35f, 1.9f), wx(g, side, a - 0.35f, 0.55f), wy(g, a - 0.35f, 1.9f));
            // sign
            int si = (int) (Gfx.hash(key * 17 + 2) * SIGNS.length) % SIGNS.length;
            float sa = d0 + 0.5f, sb = d1 - 0.5f;
            wquad(g, Gfx.shade(SIGN_COL[si], 0.7f), side, sa - 0.06f, 2.52f, sb + 0.06f, 3.62f, 0.0f);
            wquad(g, SIGN_COL[si], side, sa, 2.58f, sb, 3.56f, 0.02f);
            if (s0 > 0.2f) {
                planeMatrix(g, side, sa, sb, 2.58f, 3.56f, 100, 48);
                g.c.save();
                g.c.concat(mtx);
                g.text(SIGNS[si], 50, 34, 30, 0xFFFFF0D0, Paint.Align.CENTER, true);
                g.c.restore();
            }
            if (night) g.glow(wx(g, side, (d0 + d1) / 2, 0.3f), wy(g, (d0 + d1) / 2, 1.2f), 160 * s0 * g.u, 5, 0.35f);
        } else if (type == 2) {
            // closed shutter door
            wquad(g, 0xFF5A6A78, side, d0 + 1.0f, 0, d1 - 1.0f, 2.3f, 0.02f);
            for (int k = 0; k < 8; k++) {
                float v = 0.2f + k * 0.28f;
                wquad(g, Gfx.alpha(0xFF000000, 0.22f), side, d0 + 1.0f, v, d1 - 1.0f, v + 0.04f, 0.03f);
            }
        } else {
            // entrance with arch
            wquad(g, 0xFF2B1A12, side, d0 + 1.6f, 0, d1 - 1.6f, 2.4f, 0.02f);
            if (night) wquad(g, Gfx.alpha(0xFFFFC862, 0.7f), side, d0 + 1.8f, 0.0f, d1 - 1.8f, 2.1f, 0.03f);
        }
        // upper floors
        int floors = (int) ((h - 3.7f) / 1.55f);
        for (int f = 0; f < floors; f++) {
            float v = 3.9f + f * 1.55f;
            for (int w = 0; w < 2; w++) {
                float a = d0 + 0.9f + w * 2.6f, b = a + 1.15f;
                int wid = key * 31 + f * 7 + w;
                boolean onLit = night && Gfx.hash(wid) > 0.35f;
                int shutter = Gfx.hash(wid + 3) > 0.5f ? 0xFF2F7A52 : 0xFF7A4B2A;
                wquad(g, Gfx.shade(base, 0.78f), side, a - 0.1f, v - 0.08f, b + 0.1f, v + 1.12f, 0.0f);
                int glass = onLit ? 0xFFFFD36A : Gfx.mix(0xFF2C4A5E, 0xFF9CC8DC, 0.25f * Gfx.hash(wid + 9));
                if (!night && Gfx.hash(wid + 5) > 0.7f) glass = 0xFFFFE4A8;
                wquad(g, glass, side, a, v, b, v + 1.0f, 0.02f);
                if (onLit) g.glow(wx(g, side, (a + b) / 2, 0.1f), wy(g, (a + b) / 2, v + 0.5f), 90 * g.s((a + b) / 2) * g.u, 5, 0.38f);
                wquad(g, shutter, side, a - 0.34f, v, a - 0.02f, v + 1.0f, 0.04f);
                wquad(g, shutter, side, b + 0.02f, v, b + 0.34f, v + 1.0f, 0.04f);
                wquad(g, Gfx.alpha(0xFFFFFFFF, 0.12f), side, a, v + 0.55f, b, v + 0.6f, 0.03f);
                wquad(g, Gfx.shade(base, 0.7f), side, a - 0.15f, v - 0.14f, b + 0.15f, v - 0.04f, 0.2f);
            }
            // balconies and laundry
            float k = Gfx.hash(key * 11 + f * 5);
            if (k > 0.55f && f % 2 == 0) {
                float a = d0 + 0.7f, b = d1 - 0.7f;
                g.poly(Gfx.shade(base, 0.62f), wx(g, side, a, 0f), wy(g, a, v - 0.05f), wx(g, side, b, 0f), wy(g, b, v - 0.05f), wx(g, side, b, 0.55f), wy(g, b, v - 0.05f), wx(g, side, a, 0.55f), wy(g, a, v - 0.05f));
                wquad(g, Gfx.alpha(0xFF1A1208, 0.55f), side, a, v - 0.05f, b, v + 0.5f, 0.55f);
                wquad(g, Gfx.shade(base, 0.7f), side, a, v + 0.5f, b, v + 0.56f, 0.55f);
                for (int j = 0; j < 3; j++) {
                    float dj = a + 0.4f + j * 1.5f;
                    float sj = g.s(dj);
                    g.circ(wx(g, side, dj, 0.45f), wy(g, dj, v + 0.72f), 0.2f * g.LW * sj, 0xFF2F8A44);
                    g.circ(wx(g, side, dj, 0.45f) + 3 * sj * g.u, wy(g, dj, v + 0.85f), 0.12f * g.LW * sj, 0xFF49B05C);
                }
            } else if (k < 0.3f && f % 2 == 1) {
                float a = d0 + 0.5f, b = d1 - 0.5f;
                float yv = v + 1.4f;
                g.line(wx(g, side, a, 0.35f), wy(g, a, yv), wx(g, side, b, 0.35f), wy(g, b, yv), Math.max(1f, 1.5f * s0 * g.u), 0xFF3A2A20);
                for (int j = 0; j < 5; j++) {
                    float dj = a + 0.35f + j * 0.85f;
                    int cc = new int[]{0xFFE8E8F0, 0xFFD64545, 0xFF4F7FD6, 0xFFF0D060, 0xFF8AD08A}[Math.floorMod(j + key, 5)];
                    float sw = (float) Math.sin(time * 2.2f + j + key) * 0.04f;
                    wquad(g, cc, side, dj, yv - 0.85f, dj + 0.5f, yv, 0.35f + sw);
                }
            }
        }
        // satellite dish and AC
        if (Gfx.hash(key * 19 + 4) > 0.6f && s0 > 0.1f) {
            float d = d0 + 4.8f;
            float s = g.s(d);
            float x = wx(g, side, d, 0.28f), y = wy(g, d, 5.2f);
            g.oval(x - 0.16f * g.LW * s, y - 0.34f * g.LW * s, x + 0.16f * g.LW * s, y + 0.34f * g.LW * s, 0xFFC8CCD2);
            g.oval(x - 0.1f * g.LW * s, y - 0.26f * g.LW * s, x + 0.1f * g.LW * s, y + 0.26f * g.LW * s, 0xFF8E939C);
            g.line(x, y, x - side * 0.2f * g.LW * s, y - 0.08f * g.LW * s, Math.max(1f, 2f * s * g.u), 0xFF555A62);
        }
    }

    public static void walls(Gfx g, Pal pal, float dist, float time) {
        int si = (int) Math.floor(dist / SEG);
        for (int i = si + 24; i >= si - 2; i--) {
            float d0 = i * SEG - dist;
            wall(g, pal, -1, i, d0, time);
            wall(g, pal, 1, i, d0, time);
        }
    }
}
