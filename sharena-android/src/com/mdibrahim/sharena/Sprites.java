package com.mdibrahim.sharena;

import android.graphics.Paint;
import android.graphics.Path;

/** All the things drawn in the street. Local units: 1.0 = one lane width, y up is negative. */
public class Sprites {
    static final int SKIN = 0xFFE2A97C, SKIN_D = 0xFFC88A5E, HAIR = 0xFF2B1B14, TEE = 0xFFF8F4EA, JEANS = 0xFF3F72B8, JEANS_D = 0xFF2C5190;

    static void shadow(Gfx g, float w, float a) {
        g.oval(-w, -0.07f, w, 0.07f, Gfx.alpha(0xFF000000, a));
    }

    // ----------------------------------------------------------------- barrier
    public static void barrier(Gfx g, boolean night) {
        shadow(g, 0.62f, 0.32f);
        // side face
        g.poly(0xFFC85A1A, 0.5f, 0f, 0.63f, -0.07f, 0.54f, -0.74f, 0.42f, -0.78f);
        // front
        g.poly(0xFFFF7A2A, -0.5f, 0f, 0.5f, 0f, 0.42f, -0.78f, -0.42f, -0.78f);
        g.poly(0xFFFFA05A, -0.5f, 0f, -0.36f, 0f, -0.3f, -0.78f, -0.42f, -0.78f);
        g.rrect(-0.46f, -0.86f, 0.46f, -0.72f, 0.05f, 0xFFFF9A48);
        g.rrect(-0.46f, -0.86f, 0.46f, -0.82f, 0.03f, 0xFFFFC890);
        // reflective bands
        g.poly(0xFFF6F6F2, -0.455f, -0.2f, 0.455f, -0.2f, 0.445f, -0.3f, -0.445f, -0.3f);
        g.poly(0xFFF6F6F2, -0.425f, -0.46f, 0.425f, -0.46f, 0.415f, -0.56f, -0.415f, -0.56f);
        g.poly(0xFFD8D8D2, 0.1f, -0.2f, 0.455f, -0.2f, 0.445f, -0.3f, 0.12f, -0.3f);
        // holes
        g.oval(-0.15f, -0.66f, 0.15f, -0.6f, 0xFFB5430F);
        // warning light on top
        g.circ(0, -0.95f, 0.07f, 0xFFFF3B2F);
        g.glow(0, -0.95f, 0.5f, 3, night ? 0.6f : 0.35f);
    }

    // ----------------------------------------------------------------- pothole
    public static void pothole(Gfx g) {
        g.oval(-0.66f, -0.2f, 0.66f, 0.2f, Gfx.alpha(0xFF000000, 0.22f));
        g.path.reset();
        int n = 16;
        for (int i = 0; i < n; i++) {
            float a = (float) (i * Math.PI * 2 / n);
            float r = (i % 2 == 0 ? 0.6f : 0.46f) * (0.9f + 0.2f * Gfx.hash(i * 3 + 7));
            float x = (float) Math.cos(a) * r, y = (float) Math.sin(a) * r * 0.32f;
            if (i == 0) g.path.moveTo(x, y); else g.path.lineTo(x, y);
        }
        g.path.close();
        g.fillPath(g.path, 0xFF8E7B66);
        g.oval(-0.5f, -0.14f, 0.5f, 0.14f, 0xFF3B2F26);
        g.oval(-0.42f, -0.1f, 0.42f, 0.11f, 0xFF1A1310);
        g.oval(-0.3f, -0.05f, 0.3f, 0.08f, 0xFF0A0706);
        // crumbs
        for (int i = 0; i < 6; i++) {
            float a = i * 1.1f;
            g.circ((float) Math.cos(a) * 0.68f, (float) Math.sin(a) * 0.2f, 0.035f, 0xFF6A5A48);
        }
        // cracks
        g.line(-0.6f, -0.03f, -0.95f, -0.12f, 0.025f, Gfx.alpha(0xFF000000, 0.5f));
        g.line(0.58f, 0.03f, 0.95f, 0.1f, 0.025f, Gfx.alpha(0xFF000000, 0.5f));
    }

    // ------------------------------------------------------------------ tuk-tuk
    public static void tuktuk(Gfx g, float time, boolean night, float dark) {
        shadow(g, 0.7f, 0.3f);
        // wheels
        g.oval(-0.62f, -0.34f, -0.3f, 0f, 0xFF151515);
        g.oval(0.3f, -0.34f, 0.62f, 0f, 0xFF151515);
        g.oval(-0.5f, -0.22f, -0.42f, -0.1f, 0xFF8A8A8A);
        g.oval(0.42f, -0.22f, 0.5f, -0.1f, 0xFF8A8A8A);
        g.oval(-0.18f, -0.3f, 0.18f, 0f, 0xFF101010);
        // body
        g.rrect(-0.56f, -0.84f, 0.56f, -0.22f, 0.14f, 0xFF2F9A52);
        g.rrect(-0.56f, -0.5f, 0.56f, -0.22f, 0.12f, 0xFF237A40);
        g.rect(-0.56f, -0.52f, 0.56f, -0.47f, 0xFFF2C230);
        g.rrect(-0.36f, -0.3f, 0.36f, -0.2f, 0.04f, 0xFF2A2A2E);
        // windshield frame and glass
        g.poly(0xFF1E2A24, -0.46f, -0.82f, 0.46f, -0.82f, 0.39f, -1.42f, -0.39f, -1.42f);
        g.poly(0xFF9ED6E8, -0.4f, -0.86f, 0.4f, -0.86f, 0.34f, -1.38f, -0.34f, -1.38f);
        g.poly(0xFFC9EBF5, -0.4f, -0.86f, -0.1f, -0.86f, 0.02f, -1.38f, -0.34f, -1.38f);
        g.rect(-0.015f, -1.38f, 0.015f, -0.86f, 0xFF1E2A24);
        // driver
        g.circ(-0.16f, -1.12f, 0.085f, 0xFF3A2418);
        g.rrect(-0.27f, -1.04f, -0.05f, -0.86f, 0.05f, 0xFF3A4A66);
        // roof
        g.rrect(-0.58f, -1.56f, 0.58f, -1.38f, 0.08f, 0xFFF2C230);
        g.rrect(-0.58f, -1.44f, 0.58f, -1.38f, 0.04f, 0xFF1E2A24);
        // headlight
        float fl = night ? 1f : 0.6f + 0.2f * (float) Math.sin(time * 14);
        g.circ(0, -0.62f, 0.075f, 0xFFFFF6C0);
        g.glow(0, -0.62f, 0.7f, 0, 0.55f * fl);
        g.circ(-0.4f, -0.6f, 0.04f, 0xFFFF8A2A);
        g.circ(0.4f, -0.6f, 0.04f, 0xFFFF8A2A);
        // mirrors
        g.circ(-0.62f, -0.98f, 0.04f, 0xFF222222);
        g.circ(0.62f, -0.98f, 0.04f, 0xFF222222);
        if (dark > 0) g.rrect(-0.6f, -1.58f, 0.6f, 0f, 0.1f, Gfx.alpha(0xFF1A1030, dark));
    }

    // ----------------------------------------------------------------- laundry rope (span across the street)
    public static void laundry(Gfx g, float time, int seed) {
        float half = Gfx.WALLX;
        float yTop = -2.55f, yBot = -2.3f;
        g.path.reset();
        g.path.moveTo(-half, yTop - 0.25f);
        g.path.quadTo(0, yTop + 0.55f, half, yTop - 0.25f);
        g.strokePath(g.path, 0.035f, 0xFF3A2A20);
        int[] cols = {0xFFE8E8F0, 0xFFD64545, 0xFF4F7FD6, 0xFFF0D060, 0xFF8AD08A, 0xFFE87FB0, 0xFFFF9A3C};
        int n = 11;
        for (int i = 0; i < n; i++) {
            float t = (i + 0.5f) / n;
            float x = -half + 2 * half * t;
            float sag = 4 * 0.4f * t * (1 - t); // 0..0.4 approx
            float y = yTop - 0.25f + (0.4f + 0.15f) * 4 * t * (1 - t) * 0.0f + 0.8f * t * (1 - t) * 2f;
            float sw = (float) Math.sin(time * 2.5f + i * 1.3f + seed) * 0.05f;
            float w = 0.34f + 0.12f * Gfx.hash(i + seed);
            float hh = 0.7f + 0.35f * Gfx.hash(i * 3 + seed);
            int c = cols[Math.floorMod(i + seed, cols.length)];
            g.poly(c, x - w / 2, y, x + w / 2, y, x + w / 2 + sw, y + hh, x - w / 2 + sw, y + hh);
            g.poly(Gfx.alpha(0xFF000000, 0.14f), x, y, x + w / 2, y, x + w / 2 + sw, y + hh, x + sw, y + hh);
            g.rect(x - 0.04f, y - 0.03f, x - 0.01f, y + 0.07f, 0xFFF5F0E0);
        }
        // poles into walls
        g.rect(-half - 0.15f, yTop - 0.35f, -half + 0.05f, yTop - 0.15f, 0xFF4A3A30);
        g.rect(half - 0.05f, yTop - 0.35f, half + 0.15f, yTop - 0.15f, 0xFF4A3A30);
    }

    // ------------------------------------------------------------------ bunting
    public static void bunting(Gfx g, float time, boolean night, int seed) {
        float half = Gfx.WALLX;
        float y0 = -5.4f;
        g.path.reset();
        g.path.moveTo(-half, y0);
        g.path.quadTo(0, y0 + 1.0f, half, y0);
        g.strokePath(g.path, 0.03f, 0xFF2A1B14);
        int[] cols = {0xFFE63946, 0xFFFFC928, 0xFF2EAD6B, 0xFF2D7FD6, 0xFFFF7A2A, 0xFFB44FD6};
        int n = 16;
        for (int i = 0; i < n; i++) {
            float t = (i + 0.5f) / n;
            float x = -half + 2 * half * t;
            float y = y0 + 1.0f * 2 * t * (1 - t);
            float sw = (float) Math.sin(time * 3 + i) * 0.03f;
            g.poly(cols[Math.floorMod(i + seed, cols.length)], x - 0.13f, y, x + 0.13f, y, x + sw, y + 0.34f);
        }
        // fanous lanterns
        for (int k = 0; k < 3; k++) {
            float t = 0.25f + 0.25f * k;
            float x = -half + 2 * half * t;
            float y = y0 + 1.0f * 2 * t * (1 - t) + 0.2f;
            lantern(g, x, y + 0.2f, 0.16f, night, k + seed);
        }
    }

    static void lantern(Gfx g, float x, float y, float r, boolean night, int seed) {
        int[] cols = {0xFFE63946, 0xFF2EAD6B, 0xFFFFC928, 0xFF2D7FD6};
        int c = cols[Math.abs(seed) % 4];
        g.line(x, y - r * 1.6f, x, y - r * 0.6f, 0.02f, 0xFF2A1B14);
        g.poly(0xFF3A2A1C, x - r * 0.5f, y - r * 0.6f, x + r * 0.5f, y - r * 0.6f, x, y - r * 1.2f);
        g.poly(night ? 0xFFFFE08A : Gfx.shade(c, 1.1f), x - r * 0.7f, y - r * 0.6f, x + r * 0.7f, y - r * 0.6f, x + r * 0.5f, y + r * 0.8f, x - r * 0.5f, y + r * 0.8f);
        g.poly(Gfx.alpha(c, 0.8f), x - r * 0.7f, y - r * 0.6f, x - r * 0.25f, y - r * 0.6f, x - r * 0.18f, y + r * 0.8f, x - r * 0.5f, y + r * 0.8f);
        g.poly(Gfx.alpha(c, 0.8f), x + r * 0.7f, y - r * 0.6f, x + r * 0.25f, y - r * 0.6f, x + r * 0.18f, y + r * 0.8f, x + r * 0.5f, y + r * 0.8f);
        g.rect(x - r * 0.55f, y + r * 0.8f, x + r * 0.55f, y + r * 0.95f, 0xFF3A2A1C);
        if (night) g.glow(x, y + r * 0.1f, r * 4.5f, 0, 0.75f);
    }

    // -------------------------------------------------------------- collectibles
    public static void coin(Gfx g, float time, int seed) {
        float spin = (float) Math.abs(Math.cos(time * 5.5f + seed * 0.7f));
        float w = 0.03f + 0.17f * spin;
        g.glow(0, -0.2f, 0.55f, 0, 0.5f);
        g.oval(-w, -0.37f, w, -0.03f, 0xFFD39A14);
        g.oval(-w * 0.9f, -0.36f, w * 0.9f, -0.04f, 0xFFFFCF3A);
        g.oval(-w * 0.6f, -0.3f, w * 0.6f, -0.1f, 0xFFFFE17A);
        if (spin > 0.4f) {
            g.poly(0xFFD39A14, 0, -0.29f, w * 0.18f, -0.21f, w * 0.5f, -0.2f, w * 0.2f, -0.15f, w * 0.3f, -0.08f, 0, -0.13f, -w * 0.3f, -0.08f, -w * 0.2f, -0.15f, -w * 0.5f, -0.2f, -w * 0.18f, -0.21f);
        }
    }

    public static void falafel(Gfx g, float time) {
        g.glow(0, -0.25f, 0.9f, 0, 0.7f);
        // pita
        g.path.reset();
        g.path.moveTo(-0.3f, -0.02f);
        g.path.cubicTo(-0.32f, -0.5f, 0.32f, -0.5f, 0.3f, -0.02f);
        g.path.close();
        g.fillPath(g.path, 0xFFE8C07A);
        g.path.reset();
        g.path.moveTo(0.3f, -0.02f);
        g.path.cubicTo(0.32f, -0.5f, 0.1f, -0.5f, 0.06f, -0.26f);
        g.path.lineTo(0.16f, -0.02f);
        g.path.close();
        g.fillPath(g.path, 0xFFC9964A);
        // fillings
        g.circ(-0.2f, -0.36f, 0.085f, 0xFF63C84F);
        g.circ(-0.08f, -0.42f, 0.09f, 0xFF7ADB5A);
        g.circ(0.06f, -0.4f, 0.08f, 0xFF63C84F);
        g.circ(-0.14f, -0.34f, 0.07f, 0xFFE0433A);
        g.circ(-0.2f, -0.28f, 0.1f, 0xFF8A5A2A);
        g.circ(-0.02f, -0.3f, 0.1f, 0xFF9A6A32);
        g.circ(0.14f, -0.28f, 0.08f, 0xFF8A5A2A);
        g.circ(-0.22f, -0.3f, 0.02f, 0xFFD9B070);
        g.circ(0.0f, -0.32f, 0.02f, 0xFFD9B070);
        g.circ(0.12f, -0.3f, 0.018f, 0xFFD9B070);
        g.path.reset();
        g.path.moveTo(-0.3f, -0.02f);
        g.path.cubicTo(-0.3f, -0.2f, -0.1f, -0.2f, 0.3f, -0.02f);
        g.path.close();
        g.fillPath(g.path, 0xFFF0D08E);
        sparkle(g, 0.26f, -0.46f, 0.07f, time, 1);
    }

    public static void tea(Gfx g, float time) {
        g.glow(0, -0.25f, 0.8f, 3, 0.45f);
        g.oval(-0.22f, -0.07f, 0.22f, 0.02f, 0xFFD9A62E);
        g.oval(-0.2f, -0.08f, 0.2f, 0f, 0xFFF2CB5A);
        // glass
        g.path.reset();
        g.path.moveTo(-0.13f, -0.06f);
        g.path.cubicTo(-0.2f, -0.18f, -0.14f, -0.32f, -0.17f, -0.44f);
        g.path.lineTo(0.17f, -0.44f);
        g.path.cubicTo(0.14f, -0.32f, 0.2f, -0.18f, 0.13f, -0.06f);
        g.path.close();
        g.fillPath(g.path, Gfx.alpha(0xFFEAF6FF, 0.55f));
        g.path.reset();
        g.path.moveTo(-0.115f, -0.07f);
        g.path.cubicTo(-0.18f, -0.18f, -0.125f, -0.3f, -0.15f, -0.38f);
        g.path.lineTo(0.15f, -0.38f);
        g.path.cubicTo(0.125f, -0.3f, 0.18f, -0.18f, 0.115f, -0.07f);
        g.path.close();
        g.fillPath(g.path, 0xFFB5321A);
        g.rect(-0.15f, -0.38f, 0.15f, -0.355f, 0xFFE8604A);
        g.line(-0.09f, -0.3f, -0.11f, -0.16f, 0.025f, Gfx.alpha(0xFFFFFFFF, 0.5f));
        g.rect(-0.17f, -0.46f, 0.17f, -0.44f, Gfx.alpha(0xFFFFFFFF, 0.8f));
        // spoon
        g.line(0.04f, -0.2f, 0.18f, -0.5f, 0.015f, 0xFFE6E6E6);
        // steam
        for (int i = 0; i < 2; i++) {
            float ph = time * 2 + i * 2;
            g.path.reset();
            g.path.moveTo(-0.05f + i * 0.1f, -0.5f);
            g.path.cubicTo(-0.1f + i * 0.1f + (float) Math.sin(ph) * 0.05f, -0.58f, 0f + i * 0.1f + (float) Math.cos(ph) * 0.05f, -0.64f, -0.05f + i * 0.1f, -0.74f);
            g.strokePath(g.path, 0.025f, Gfx.alpha(0xFFFFFFFF, 0.6f));
        }
        sparkle(g, -0.26f, -0.42f, 0.06f, time, 2);
    }

    public static void scarab(Gfx g, float time) {
        float pulse = 0.75f + 0.25f * (float) Math.sin(time * 4);
        g.glow(0, -0.25f, 1.0f, 2, 0.75f * pulse);
        // legs
        for (int i = -1; i <= 1; i++) {
            g.line(-0.15f, -0.22f + i * 0.07f, -0.3f, -0.18f + i * 0.12f, 0.025f, 0xFFD9A62E);
            g.line(0.15f, -0.22f + i * 0.07f, 0.3f, -0.18f + i * 0.12f, 0.025f, 0xFFD9A62E);
        }
        // wings
        g.oval(-0.36f, -0.42f, -0.02f, -0.06f, 0xFFD9A62E);
        g.oval(0.02f, -0.42f, 0.36f, -0.06f, 0xFFD9A62E);
        // shell
        g.oval(-0.2f, -0.38f, 0.2f, -0.02f, 0xFF1F5FD0);
        g.oval(-0.16f, -0.36f, 0.0f, -0.1f, 0xFF4C92FF);
        g.line(0, -0.36f, 0, -0.04f, 0.02f, 0xFFD9A62E);
        g.oval(-0.17f, -0.37f, 0.17f, -0.34f, Gfx.alpha(0xFFFFFFFF, 0.25f));
        // head
        g.circ(0, -0.42f, 0.09f, 0xFF184FB0);
        g.circ(-0.04f, -0.44f, 0.02f, 0xFFFFFFFF);
        g.circ(0.04f, -0.44f, 0.02f, 0xFFFFFFFF);
        // sun disc
        g.circ(0, -0.56f, 0.07f, 0xFFFF5A2A);
        g.circ(0, -0.56f, 0.04f, 0xFFFFB347);
        g.path.reset();
        g.path.moveTo(-0.09f, -0.54f);
        g.path.quadTo(0, -0.46f, 0.09f, -0.54f);
        g.strokePath(g.path, 0.02f, 0xFFFFD25A);
        sparkle(g, 0.3f, -0.5f, 0.08f, time, 3);
        sparkle(g, -0.3f, -0.1f, 0.06f, time, 4);
    }

    public static void sparkle(Gfx g, float x, float y, float r, float time, int seed) {
        float k = 0.5f + 0.5f * (float) Math.sin(time * 6 + seed * 1.7f);
        float rr = r * (0.4f + 0.8f * k);
        g.poly(Gfx.alpha(0xFFFFFFFF, 0.5f + 0.5f * k), x, y - rr, x + rr * 0.22f, y - rr * 0.22f, x + rr, y, x + rr * 0.22f, y + rr * 0.22f, x, y + rr, x - rr * 0.22f, y + rr * 0.22f, x - rr, y, x - rr * 0.22f, y - rr * 0.22f);
    }

    // --------------------------------------------------------------------- gate
    public static void gate(Gfx g, float open, float time, int need, int have, boolean night, float lightK) {
        float W = Gfx.WALLX;
        float H = 4.6f;
        // light beyond
        if (open > 0.02f) {
            g.rect(-W, -H, W, 0, Gfx.alpha(0xFFFFF0B0, lightK));
            g.glow(0, -2.0f, 4.5f, 1, 0.9f * open * lightK);
            g.glow(0, -2.0f, 6.5f, 0, 0.8f * open * lightK);
        } else {
            g.rect(-W, -H, W, 0, 0xFF2A2430);
        }
        // doors
        float off = open * (W * 0.98f);
        for (int side = -1; side <= 1; side += 2) {
            float x0 = side < 0 ? -W + (-off) : off, x1 = side < 0 ? -off : W + off;
            if (side < 0) { x0 = -W - off; x1 = -off; } else { x0 = off; x1 = W + off; }
            g.rect(x0, -H + 0.35f, x1, 0, 0xFF6C7A8E);
            g.rect(x0, -H + 0.35f, x1, -H + 0.6f, 0xFF55616F);
            int ribs = 10;
            for (int i = 0; i < ribs; i++) {
                float rx = x0 + (x1 - x0) * (i + 0.5f) / ribs;
                g.rect(rx - 0.03f, -H + 0.6f, rx + 0.03f, 0, 0xFF58667A);
                g.rect(rx + 0.03f, -H + 0.6f, rx + 0.06f, 0, Gfx.alpha(0xFFFFFFFF, 0.13f));
            }
            for (int j = 0; j < 3; j++) {
                float yy = -0.4f - j * 1.5f;
                g.rect(x0, yy - 0.09f, x1, yy + 0.09f, 0xFF4A5666);
                g.rect(x0, yy - 0.09f, x1, yy - 0.06f, Gfx.alpha(0xFFFFFFFF, 0.15f));
            }
        }
        // posts and beam
        g.rect(-W - 0.35f, -H - 0.2f, -W + 0.12f, 0, 0xFFB5A890);
        g.rect(W - 0.12f, -H - 0.2f, W + 0.35f, 0, 0xFFB5A890);
        g.rect(-W - 0.35f, -H - 0.2f, W + 0.35f, -H + 0.35f, 0xFFA09580);
        g.rect(-W - 0.35f, -H + 0.3f, W + 0.35f, -H + 0.38f, 0xFF6F665A);
        // lock plate
        if (open < 0.5f) {
            float a = 1f - open * 2f;
            g.rrect(-0.55f, -3.1f, 0.55f, -2.1f, 0.08f, Gfx.alpha(0xFFE63946, a));
            g.rrect(-0.5f, -3.05f, 0.5f, -2.15f, 0.06f, Gfx.alpha(0xFFFF5A5A, a));
            // lock icon
            g.rrect(-0.14f, -2.72f, 0.14f, -2.5f, 0.03f, Gfx.alpha(0xFFFFFFFF, a));
            g.path.reset();
            g.path.moveTo(-0.08f, -2.72f);
            g.path.cubicTo(-0.08f, -2.95f, 0.08f, -2.95f, 0.08f, -2.72f);
            g.strokePath(g.path, 0.035f, Gfx.alpha(0xFFFFFFFF, a));
            g.ltext("مقفل", 0, -2.2f, 0.26f, Gfx.alpha(0xFFFFFFFF, a), Paint.Align.CENTER, true);
            // key counter
            g.rrect(-0.6f, -1.95f, 0.6f, -1.55f, 0.18f, Gfx.alpha(0xFF1E1830, 0.85f * a));
            g.circ(-0.4f, -1.75f, 0.12f, Gfx.alpha(0xFFFFCF3A, a));
            g.ltext(have + "/" + need, 0.08f, -1.65f, 0.3f, Gfx.alpha(have >= need ? 0xFF8CFF9A : 0xFFFFFFFF, a), Paint.Align.CENTER, false);
        }
        // barriers at base
        for (int s = -1; s <= 1; s += 2) {
            g.c.save();
            g.c.translate(s * 1.7f, 0);
            g.c.scale(0.9f, 0.9f);
            barrier(g, night);
            g.c.restore();
        }
    }

    // --------------------------------------------------------------- side props
    public static void lamppost(Gfx g, boolean night, float time) {
        shadow(g, 0.25f, 0.25f);
        g.rect(-0.04f, -3.3f, 0.04f, 0, 0xFF2A2A30);
        g.rect(-0.08f, -0.35f, 0.08f, 0, 0xFF3A3A44);
        g.line(0, -3.2f, 0.0f, -3.35f, 0.05f, 0xFF2A2A30);
        lantern(g, 0, -3.1f, 0.2f, night, 1);
        if (night) g.glow(0, -3.0f, 1.8f, 0, 0.55f);
    }

    public static void plant(Gfx g, int seed) {
        shadow(g, 0.34f, 0.25f);
        g.poly(0xFFC4673A, -0.2f, -0.34f, 0.2f, -0.34f, 0.15f, 0f, -0.15f, 0f);
        g.rect(-0.22f, -0.38f, 0.22f, -0.32f, 0xFFD97A48);
        g.circ(-0.14f, -0.55f, 0.2f, 0xFF2F8A44);
        g.circ(0.14f, -0.55f, 0.2f, 0xFF3C9E50);
        g.circ(0, -0.72f, 0.22f, 0xFF49B05C);
        g.circ(-0.05f, -0.78f, 0.09f, 0xFF7ADB7A);
        if (seed % 2 == 0) { g.circ(0.1f, -0.8f, 0.04f, 0xFFFF5A7A); g.circ(-0.15f, -0.62f, 0.04f, 0xFFFFD25A); }
    }

    public static void fruitCart(Gfx g, float time) {
        shadow(g, 0.7f, 0.3f);
        g.circ(-0.42f, -0.3f, 0.3f, 0xFF3A2A1C);
        g.circ(-0.42f, -0.3f, 0.22f, 0xFFB08850);
        g.circ(-0.42f, -0.3f, 0.05f, 0xFF3A2A1C);
        for (int i = 0; i < 6; i++) {
            float a = i * 1.047f;
            g.line(-0.42f, -0.3f, -0.42f + (float) Math.cos(a) * 0.22f, -0.3f + (float) Math.sin(a) * 0.22f, 0.02f, 0xFF3A2A1C);
        }
        g.rrect(-0.6f, -0.86f, 0.62f, -0.62f, 0.04f, 0xFF8A5A2E);
        g.rrect(-0.6f, -0.86f, 0.62f, -0.82f, 0.02f, 0xFFB57A40);
        g.poly(0xFF6A431F, -0.5f, -0.62f, 0.52f, -0.62f, 0.46f, -0.4f, -0.44f, -0.4f);
        g.line(0.5f, -0.5f, 0.85f, -0.62f, 0.05f, 0xFF3A2A1C);
        int[] fc = {0xFFFF8A1F, 0xFFFF9D2E, 0xFF8FD14A, 0xFFFFB02E, 0xFFFF7A1A};
        for (int r = 0; r < 3; r++) for (int i = 0; i < 6 - r; i++) {
            float x = -0.5f + r * 0.1f + i * 0.2f;
            g.circ(x, -0.95f - r * 0.14f, 0.11f, fc[(i + r * 2) % fc.length]);
            g.circ(x - 0.03f, -0.98f - r * 0.14f, 0.03f, Gfx.alpha(0xFFFFFFFF, 0.45f));
        }
    }

    public static void breadTable(Gfx g) {
        shadow(g, 0.6f, 0.25f);
        g.rect(-0.55f, -0.62f, 0.55f, -0.56f, 0xFF7A4A28);
        g.rect(-0.5f, -0.56f, -0.44f, 0f, 0xFF5A381E);
        g.rect(0.44f, -0.56f, 0.5f, 0f, 0xFF5A381E);
        for (int i = 0; i < 5; i++) {
            g.oval(-0.5f + i * 0.2f, -0.78f, -0.32f + i * 0.2f, -0.62f, 0xFFD9A25A);
            g.oval(-0.48f + i * 0.2f, -0.77f, -0.36f + i * 0.2f, -0.7f, 0xFFF0C98A);
        }
        g.poly(0xFFD63A3A, -0.6f, -1.3f, 0.6f, -1.3f, 0.7f, -1.05f, -0.7f, -1.05f);
        g.poly(0xFFF5EFE2, -0.2f, -1.3f, 0.2f, -1.3f, 0.23f, -1.05f, -0.23f, -1.05f);
        g.line(-0.55f, -1.05f, -0.55f, -0.6f, 0.03f, 0xFF3A2A1C);
        g.line(0.55f, -1.05f, 0.55f, -0.6f, 0.03f, 0xFF3A2A1C);
    }

    public static void stool(Gfx g) {
        shadow(g, 0.3f, 0.25f);
        g.rrect(-0.2f, -0.46f, 0.2f, -0.38f, 0.04f, 0xFF2D7FD6);
        g.line(-0.14f, -0.38f, -0.18f, 0f, 0.04f, 0xFF1F5FA8);
        g.line(0.14f, -0.38f, 0.18f, 0f, 0.04f, 0xFF1F5FA8);
        g.line(-0.2f, -0.4f, -0.2f, -0.9f, 0.04f, 0xFF2D7FD6);
        g.rrect(-0.2f, -0.95f, 0.2f, -0.55f, 0.05f, 0xFF2D7FD6);
    }

    public static void bin(Gfx g) {
        shadow(g, 0.3f, 0.25f);
        g.poly(0xFF3F6E4F, -0.22f, -0.7f, 0.22f, -0.7f, 0.18f, 0f, -0.18f, 0f);
        g.rect(-0.25f, -0.76f, 0.25f, -0.68f, 0xFF2E5239);
        g.rect(-0.1f, -0.5f, -0.06f, -0.08f, Gfx.alpha(0xFF000000, 0.25f));
        g.rect(0.06f, -0.5f, 0.1f, -0.08f, Gfx.alpha(0xFF000000, 0.25f));
    }

    // ------------------------------------------------------------------- player
    /** feet at (0,0). phase = run cycle. */
    public static void player(Gfx g, float phase, float jumpH, float slide, boolean hurt, float t) {
        boolean air = jumpH > 0.05f;
        float sn = (float) Math.sin(phase);
        float bob = air ? 0f : Math.abs(sn) * 0.07f;
        g.c.save();
        if (slide > 0) {
            g.c.translate(0, -0.02f);
            g.c.scale(1.12f, 0.58f);
        }
        g.c.translate(0, -bob);
        float liftL = air ? 0.36f : Math.max(0f, sn) * 0.3f;
        float liftR = air ? 0.22f : Math.max(0f, -sn) * 0.3f;
        float scL = air ? 1f : 1f + 0.16f * sn, scR = air ? 1f : 1f - 0.16f * sn;
        float hipY = -0.92f;
        // backpack bulk
        g.rrect(-0.42f, -1.46f, 0.42f, -0.82f, 0.12f, 0xFF1E1E24);
        g.rrect(-0.38f, -1.42f, -0.2f, -1.2f, 0.06f, 0xFF3A3A44);
        // legs
        for (int side = -1; side <= 1; side += 2) {
            float lift = side < 0 ? liftL : liftR;
            float sc = side < 0 ? scL : scR;
            float fx = side * (0.13f + (air ? 0.05f : 0f) + lift * 0.1f);
            float fy = -0.1f - lift;
            // leg shape
            g.poly(side < 0 ? JEANS : JEANS_D, side * 0.02f - 0.13f, hipY, side * 0.02f + 0.13f, hipY, fx + 0.11f * sc, fy - 0.06f, fx - 0.11f * sc, fy - 0.06f);
            g.poly(Gfx.alpha(0xFF000000, 0.12f), side * 0.02f + (side > 0 ? 0 : 0.05f), hipY, side * 0.02f + 0.13f, hipY, fx + 0.11f * sc, fy - 0.06f, fx + (side > 0 ? 0 : 0.04f), fy - 0.06f);
            // cuff + shoe
            g.rrect(fx - 0.125f * sc, fy - 0.1f, fx + 0.125f * sc, fy - 0.02f, 0.02f, 0xFF244A86);
            g.rrect(fx - 0.15f * sc, fy - 0.04f, fx + 0.15f * sc, fy + 0.1f * sc, 0.06f, 0xFFF7F7F7);
            g.rrect(fx - 0.15f * sc, fy + 0.07f * sc, fx + 0.15f * sc, fy + 0.11f * sc, 0.03f, 0xFF9AA2B0);
            g.rect(fx - 0.04f, fy - 0.0f, fx + 0.04f, fy + 0.03f, 0xFFD64545);
        }
        // shorts hip
        g.rrect(-0.26f, hipY - 0.1f, 0.26f, hipY + 0.14f, 0.08f, JEANS);
        // torso
        g.poly(TEE, -0.33f, -1.52f, 0.33f, -1.52f, 0.27f, hipY - 0.02f, -0.27f, hipY - 0.02f);
        g.poly(Gfx.alpha(0xFF000000, 0.08f), 0.06f, -1.52f, 0.33f, -1.52f, 0.27f, hipY - 0.02f, 0.1f, hipY - 0.02f);
        // tee graphic: pyramids and sun
        g.poly(0xFFE8A33C, -0.12f, -1.15f, 0.0f, -1.38f, 0.12f, -1.15f);
        g.poly(0xFF2FA6A0, -0.04f, -1.15f, 0.1f, -1.32f, 0.2f, -1.15f);
        g.poly(0xFF3E6FD0, -0.2f, -1.15f, -0.1f, -1.28f, -0.0f, -1.15f);
        g.circ(0.14f, -1.4f, 0.04f, 0xFFFF6A3C);
        g.rect(-0.2f, -1.14f, 0.2f, -1.11f, 0xFFB5C4D6);
        // straps
        g.poly(0xFF1E1E24, -0.2f, -1.52f, -0.12f, -1.52f, -0.17f, -0.98f, -0.25f, -0.98f);
        g.poly(0xFF1E1E24, 0.12f, -1.52f, 0.2f, -1.52f, 0.25f, -0.98f, 0.17f, -0.98f);
        g.rect(-0.27f, -1.12f, -0.2f, -1.06f, 0xFF4A4A56);
        g.rect(0.2f, -1.12f, 0.27f, -1.06f, 0xFF4A4A56);
        // arms
        for (int side = -1; side <= 1; side += 2) {
            float sw = side < 0 ? sn : -sn;
            float hx, hy;
            if (air) { hx = side * 0.52f; hy = -1.75f; }
            else { hx = side * (0.46f - 0.08f * Math.max(0f, sw)); hy = -1.02f - sw * 0.2f; }
            float shx = side * 0.33f, shy = -1.46f;
            g.line(shx, shy, hx, hy, 0.15f, SKIN);
            g.line(shx, shy, shx + (hx - shx) * 0.35f, shy + (hy - shy) * 0.35f, 0.2f, TEE);
            g.circ(hx, hy, 0.085f, SKIN_D);
            g.circ(hx - side * 0.01f, hy - 0.01f, 0.07f, SKIN);
        }
        // neck and head
        g.rect(-0.07f, -1.6f, 0.07f, -1.48f, SKIN_D);
        float hy = -1.8f;
        g.circ(-0.255f, hy + 0.03f, 0.055f, SKIN_D);
        g.circ(0.255f, hy + 0.03f, 0.055f, SKIN_D);
        // hair behind
        g.circ(0, hy - 0.04f, 0.285f, HAIR);
        g.oval(-0.255f, hy - 0.2f, 0.255f, hy + 0.27f, SKIN);
        g.oval(-0.1f, hy - 0.05f, 0.255f, hy + 0.27f, Gfx.alpha(0xFFC88A5E, 0.28f));
        // curls
        for (int i = 0; i < 11; i++) {
            float a = (float) (Math.PI + (i + 0.5f) * Math.PI / 11f);
            float cr = 0.27f + 0.02f * Gfx.hash(i);
            g.circ((float) Math.cos(a) * cr, hy + 0.0f + (float) Math.sin(a) * cr * 0.95f, 0.085f + 0.02f * Gfx.hash(i + 5), HAIR);
        }
        for (int i = 0; i < 6; i++) g.circ(-0.2f + i * 0.08f, hy - 0.2f + 0.02f * Gfx.hash(i + 9), 0.07f, HAIR);
        g.circ(-0.1f, hy - 0.3f, 0.03f, 0xFF5A3A2A);
        g.circ(0.12f, hy - 0.28f, 0.025f, 0xFF5A3A2A);
        // face
        float ey = hy + 0.03f;
        if (hurt) {
            g.line(-0.13f, ey - 0.04f, -0.05f, ey + 0.04f, 0.025f, 0xFF1A1010);
            g.line(-0.05f, ey - 0.04f, -0.13f, ey + 0.04f, 0.025f, 0xFF1A1010);
            g.line(0.05f, ey - 0.04f, 0.13f, ey + 0.04f, 0.025f, 0xFF1A1010);
            g.line(0.13f, ey - 0.04f, 0.05f, ey + 0.04f, 0.025f, 0xFF1A1010);
            g.oval(-0.06f, ey + 0.12f, 0.06f, ey + 0.2f, 0xFF5A1A1A);
        } else {
            g.oval(-0.15f, ey - 0.055f, -0.04f, ey + 0.055f, 0xFFFFFFFF);
            g.oval(0.04f, ey - 0.055f, 0.15f, ey + 0.055f, 0xFFFFFFFF);
            g.circ(-0.085f, ey, 0.04f, 0xFF3A2216);
            g.circ(0.095f, ey, 0.04f, 0xFF3A2216);
            g.circ(-0.075f, ey - 0.015f, 0.014f, 0xFFFFFFFF);
            g.circ(0.105f, ey - 0.015f, 0.014f, 0xFFFFFFFF);
            // smile
            g.path.reset();
            g.path.moveTo(-0.09f, ey + 0.13f);
            g.path.quadTo(0.0f, ey + 0.22f, 0.09f, ey + 0.13f);
            g.strokePath(g.path, 0.025f, 0xFF5A2A1A);
            g.path.reset();
            g.path.moveTo(-0.07f, ey + 0.14f);
            g.path.quadTo(0.0f, ey + 0.2f, 0.07f, ey + 0.14f);
            g.path.close();
            g.fillPath(g.path, 0xFFFFFFFF);
        }
        g.line(-0.16f, ey - 0.11f, -0.04f, ey - 0.13f, 0.03f, HAIR);
        g.line(0.04f, ey - 0.13f, 0.16f, ey - 0.11f, 0.03f, HAIR);
        g.line(0, ey + 0.03f, -0.015f, ey + 0.09f, 0.02f, SKIN_D);
        g.circ(-0.16f, ey + 0.1f, 0.04f, Gfx.alpha(0xFFFF7A6A, 0.3f));
        g.circ(0.16f, ey + 0.1f, 0.04f, Gfx.alpha(0xFFFF7A6A, 0.3f));
        g.c.restore();
    }
}
