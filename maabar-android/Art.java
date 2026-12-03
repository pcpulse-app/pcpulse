package com.mdibrahim.maabar;

/** everything is drawn in code: item icons, palms, reeds and the felucca */
public class Art {
    public static final int INK = 0xFF3A2415, INK_SOFT = 0xFF6B4A2E;
    public static final int SAND_L = 0xFFF0D49B, SAND = 0xFFE4C083, SAND_D = 0xFFCBA469;
    public static final int WATER_D = 0xFF1F5C7A, WATER = 0xFF2E7C9C, WATER_L = 0xFF4E9EBC, FOAM = 0xFFBFE6F0;
    public static final int GOLD = 0xFFE0A33C, GOLD_L = 0xFFF3C56A, GOLD_D = 0xFFB07A22;
    public static final int PANEL = 0xFFFFF4DE, PANEL_D = 0xFFEAD3A8;
    public static final int RED = 0xFFC0392B, GREEN = 0xFF3E8E41, GREEN_D = 0xFF2C6630;

    static final int[] MAN_COAT = {0xFFF5EFE2, 0xFFDCC79B, 0xFF3E6C9E, 0xFFB4453E, 0xFFE79AB0, 0xFF6FA8D6, 0xFF2C3E63, 0xFF4A4A52};
    static final int[] MAN_SKIN = {0xFFD9A066, 0xFFCE9257, 0xFFD9A066, 0xFFE0AE7A, 0xFFE0AE7A, 0xFFE0AE7A, 0xFFCE9257, 0xFFC08A55};

    static float lum(int c) {
        return (((c >> 16) & 0xFF) * 0.299f + ((c >> 8) & 0xFF) * 0.587f + (c & 0xFF) * 0.114f) / 255f;
    }

    // ---------------- item icons ----------------
    public static void icon(Px g, String kind, int v, float cx, float cy, float s) {
        if ("man".equals(kind)) man(g, v, cx, cy, s);
        else if ("animal".equals(kind)) animal(g, v, cx, cy, s);
        else plant(g, v, cx, cy, s);
    }

    static void man(Px g, int v, float cx, float cy, float s) {
        int coat = MAN_COAT[v % MAN_COAT.length], skin = MAN_SKIN[v % MAN_SKIN.length];
        float headR = s * 0.155f, headY = cy - s * 0.235f;
        boolean small = v == 4 || v == 5;
        float bodyTop = cy - s * 0.08f, bodyBot = cy + s * 0.40f;
        if (small) { headY = cy - s * 0.18f; bodyTop = cy - s * 0.02f; bodyBot = cy + s * 0.36f; headR = s * 0.145f; }
        // body
        g.rrect(cx - s * 0.20f, bodyTop, s * 0.40f, bodyBot - bodyTop, s * 0.10f, coat);
        if (lum(coat) > 0.80f) g.frame(cx - s * 0.20f, bodyTop, s * 0.40f, bodyBot - bodyTop, s * 0.10f, 0xFFA98B5C, 1.3f);
        // arms
        g.rect(cx - s * 0.26f, bodyTop + s * 0.04f, s * 0.07f, s * 0.30f, coat);
        g.rect(cx + s * 0.19f, bodyTop + s * 0.04f, s * 0.07f, s * 0.30f, coat);
        // head + neck
        g.rect(cx - s * 0.05f, headY + headR * 0.8f, s * 0.10f, s * 0.06f, skin);
        g.circle(cx, headY, headR, skin);
        // head cover per variant
        if (v == 0 || v == 1) {          // farmer / herder: turban
            g.rrect(cx - headR * 1.25f, headY - headR * 1.35f, headR * 2.5f, headR * 0.95f, headR * 0.5f, 0xFFF2EAD6);
            g.rect(cx - headR * 1.25f, headY - headR * 0.55f, headR * 2.5f, headR * 0.22f, 0xFFCFC2A4);
        } else if (v == 3 || v == 4) {   // women: headscarf
            g.circle(cx, headY - headR * 0.10f, headR * 1.20f, v == 3 ? 0xFF9E2F3A : 0xFFD9738C);
            g.circle(cx, headY + headR * 0.05f, headR * 0.92f, skin);
            g.rect(cx - headR * 1.1f, headY + headR * 0.35f, headR * 0.5f, headR * 1.5f, v == 3 ? 0xFF9E2F3A : 0xFFD9738C);
            g.rect(cx + headR * 0.6f, headY + headR * 0.35f, headR * 0.5f, headR * 1.5f, v == 3 ? 0xFF9E2F3A : 0xFFD9738C);
        } else if (v == 6) {             // policeman: cap
            g.rrect(cx - headR * 1.15f, headY - headR * 1.25f, headR * 2.3f, headR * 0.7f, headR * 0.2f, 0xFF1E2A44);
            g.rect(cx - headR * 1.3f, headY - headR * 0.62f, headR * 2.6f, headR * 0.22f, 0xFF14203A);
            g.rect(cx - s * 0.03f, bodyTop + s * 0.02f, s * 0.06f, s * 0.26f, 0xFFF3C56A);
        } else if (v == 7) {             // thief: dark hood + mask
            g.circle(cx, headY - headR * 0.05f, headR * 1.12f, 0xFF2B2B33);
            g.rect(cx - headR, headY - headR * 0.1f, headR * 2f, headR * 0.45f, 0xFF17171C);
            g.rect(cx - headR * 0.75f, headY - headR * 0.35f, headR * 0.5f, headR * 0.3f, 0xFFE8E2D2);
            g.rect(cx + headR * 0.25f, headY - headR * 0.35f, headR * 0.5f, headR * 0.3f, 0xFFE8E2D2);
        } else {                          // plain hair
            g.rrect(cx - headR * 1.05f, headY - headR * 1.15f, headR * 2.1f, headR * 0.9f, headR * 0.45f, 0xFF3A2415);
        }
        // eyes
        if (v != 7) {
            g.rect(cx - headR * 0.45f, headY - headR * 0.05f, headR * 0.22f, headR * 0.22f, INK);
            g.rect(cx + headR * 0.22f, headY - headR * 0.05f, headR * 0.22f, headR * 0.22f, INK);
        }
    }

    static void animal(Px g, int v, float cx, float cy, float s) {
        int body, dark, light;
        switch (v) {
            case 0: body = 0xFF8E8E96; dark = 0xFF63636B; light = 0xFFB9B9C0; break;   // wolf
            case 1: body = 0xFFF2EAD6; dark = 0xFFCFC2A4; light = 0xFFFFFFFF; break;   // goat
            case 2: body = 0xFFE0A33C; dark = 0xFFB07A22; light = 0xFFF3C56A; break;   // lion
            case 3: body = 0xFFD9B57A; dark = 0xFFB08C50; light = 0xFFF0D9A8; break;   // gazelle
            case 4: body = 0xFF4E7A3A; dark = 0xFF35562A; light = 0xFF7FA85C; break;   // crocodile
            case 5: body = 0xFF8A5A32; dark = 0xFF63401F; light = 0xFFC08A55; break;   // monkey
            case 6: body = 0xFFD8B070; dark = 0xFFB08C50; light = 0xFFF0D9A8; break;   // camel
            case 7: body = 0xFF9A9A9A; dark = 0xFF6E6E6E; light = 0xFFC4C4C4; break;   // donkey
            case 8: body = 0xFF8A5A32; dark = 0xFF5E3A1C; light = 0xFFC08A55; break;   // dog
            case 9: body = 0xFFD2622A; dark = 0xFF9E4418; light = 0xFFF08A4A; break;   // fox
            default: body = 0xFFF5EFE2; dark = 0xFFCFC2A4; light = 0xFFFFFFFF; break;  // rooster
        }
        float bw = s * 0.66f, bh = s * 0.30f;
        float bx = cx - bw * 0.5f, by = cy + s * 0.02f;
        if (v == 4) { bw = s * 0.78f; bh = s * 0.24f; bx = cx - bw * 0.5f; by = cy + s * 0.10f; }
        // legs
        int legs = 4;
        for (int i = 0; i < legs; i++) {
            float lx = bx + bw * (0.12f + 0.26f * i);
            g.rect(lx, by + bh * 0.6f, s * 0.06f, s * 0.20f, dark);
        }
        // tail
        if (v == 5) g.line(cx + bw * 0.45f, by + bh * 0.3f, cx + bw * 0.75f, by - bh * 0.9f, dark, s * 0.045f);
        else if (v == 9) { g.oval(cx + bw * 0.42f, by - bh * 0.1f, s * 0.26f, s * 0.22f, light); }
        else if (v == 10) { g.tri(cx + bw * 0.4f, by, cx + bw * 0.72f, by - bh * 0.9f, cx + bw * 0.5f, by + bh * 0.2f, dark); }
        else g.line(cx + bw * 0.46f, by + bh * 0.2f, cx + bw * 0.62f, by - bh * 0.2f, dark, s * 0.05f);
        // body
        if (v == 6) { g.oval(bx, by - bh * 0.45f, bw * 0.55f, bh * 1.1f, body); }   // camel hump
        if (lum(body) > 0.80f) g.oval(bx - 1.2f, by - 1.2f, bw + 2.4f, bh + 2.4f, 0xFFA98B5C);
        g.oval(bx, by, bw, bh, body);
        g.oval(bx + bw * 0.08f, by + bh * 0.12f, bw * 0.8f, bh * 0.55f, light);
        // head
        float hx = cx + bw * 0.36f, hy = by - bh * 0.55f, hr = s * 0.13f;
        if (v == 4) { hx = cx + bw * 0.40f; hy = by + bh * 0.1f; hr = s * 0.10f; }
        g.circle(hx, hy, hr, body);
        // ears / horns
        if (v == 0) { g.tri(hx - hr * 0.7f, hy - hr * 0.4f, hx - hr * 0.2f, hy - hr * 1.7f, hx + hr * 0.1f, hy - hr * 0.5f, dark); }
        else if (v == 1) { g.line(hx - hr * 0.4f, hy - hr * 0.7f, hx - hr * 0.9f, hy - hr * 1.9f, 0xFFB9A98A, s * 0.045f); }
        else if (v == 2) { g.circle(hx, hy, hr * 1.45f, dark); }
        else if (v == 3) { g.line(hx - hr * 0.3f, hy - hr * 0.7f, hx - hr * 0.5f, hy - hr * 2.0f, dark, s * 0.04f); }
        else if (v == 7) { g.oval(hx - hr * 0.5f, hy - hr * 2.4f, hr * 0.7f, hr * 1.9f, body); }
        else if (v == 10) { g.circle(hx - hr * 0.4f, hy - hr * 1.1f, hr * 0.5f, RED); g.circle(hx + hr * 0.3f, hy - hr * 1.15f, hr * 0.45f, RED); }
        else { g.tri(hx - hr * 0.6f, hy - hr * 0.3f, hx - hr * 0.1f, hy - hr * 1.4f, hx + hr * 0.2f, hy - hr * 0.4f, dark); }
        // eye + muzzle
        g.rect(hx + hr * 0.15f, hy - hr * 0.25f, hr * 0.28f, hr * 0.28f, INK);
        if (v == 4) g.rect(hx + hr * 0.2f, hy + hr * 0.1f, hr * 1.6f, hr * 0.35f, light);
        if (v == 1) g.rect(hx - hr * 0.2f, hy + hr * 0.7f, hr * 0.35f, hr * 0.7f, 0xFFEFE6D2);   // beard
    }

    static void plant(Px g, int v, float cx, float cy, float s) {
        if (v == 0) {                        // cabbage
            g.circle(cx, cy + s * 0.06f, s * 0.30f, GREEN_D);
            g.circle(cx - s * 0.12f, cy, s * 0.22f, GREEN);
            g.circle(cx + s * 0.13f, cy - s * 0.02f, s * 0.20f, 0xFF4FA054);
            g.circle(cx, cy - s * 0.10f, s * 0.16f, 0xFF63B368);
        } else if (v == 1) {                 // clover
            for (int i = 0; i < 3; i++) {
                double a = Math.PI / 2 + i * 2 * Math.PI / 3;
                g.circle(cx + (float) Math.cos(a) * s * 0.17f, cy - s * 0.04f + (float) Math.sin(a) * s * 0.17f, s * 0.16f, GREEN);
            }
            g.rect(cx - s * 0.02f, cy + s * 0.10f, s * 0.04f, s * 0.24f, GREEN_D);
        } else if (v == 2) {                 // bananas
            for (int i = 0; i < 3; i++) {
                float off = (i - 1) * s * 0.10f;
                g.oval(cx - s * 0.20f + off, cy - s * 0.02f + Math.abs(off) * 0.5f, s * 0.26f, s * 0.40f, 0xFFF2C231);
            }
            g.rect(cx - s * 0.03f, cy - s * 0.28f, s * 0.06f, s * 0.14f, 0xFF8A6A3A);
        } else {                             // wheat
            g.rect(cx - s * 0.015f, cy - s * 0.10f, s * 0.03f, s * 0.40f, 0xFFB08C50);
            for (int i = 0; i < 4; i++) {
                float yy = cy - s * 0.28f + i * s * 0.08f;
                g.oval(cx - s * 0.10f, yy, s * 0.09f, s * 0.06f, GOLD_L);
                g.oval(cx + s * 0.01f, yy, s * 0.09f, s * 0.06f, GOLD);
            }
        }
    }

    // ---------------- scenery ----------------
    public static void palm(Px g, float x, float y, float h) {
        // trunk: slight lean, segmented
        float topX = x + h * 0.07f, topY = y - h;
        int seg = 9;
        for (int i = 0; i < seg; i++) {
            float t = i / (float) seg, t2 = (i + 1) / (float) seg;
            float ax = x + (topX - x) * t, ay = y + (topY - y) * t;
            float bx = x + (topX - x) * t2, by = y + (topY - y) * t2;
            g.line(ax, ay, bx, by, i % 2 == 0 ? 0xFF8A6A3A : 0xFF6E5228, 5.2f - t * 1.8f);
        }
        // crown: drooping fronds, each a 4 segment curve with leaflets
        int nf = 7;
        for (int i = 0; i < nf; i++) {
            double a = -Math.PI + 0.16 + i * (Math.PI - 0.32) / (nf - 1);
            float len = h * (0.26f + 0.15f * (float) Math.abs(Math.sin(a)));
            float ex = topX + (float) Math.cos(a) * len;
            float ey = topY + (float) Math.sin(a) * len * 0.55f + h * 0.16f;
            int col = i % 2 == 0 ? 0xFF2F6B34 : 0xFF3E8E41;
            float px = topX, py = topY;
            for (int k = 1; k <= 4; k++) {
                float u = k / 4f;
                float qx = topX + (ex - topX) * u;
                float qy = topY + (ey - topY) * (u * u * 0.75f + u * 0.25f);
                g.line(px, py, qx, qy, col, 3.4f - u * 1.9f);
                if (k > 1) {   // leaflets
                    float dx = qx - px, dy = qy - py, dl = (float) Math.hypot(dx, dy);
                    float nx = -dy / dl, ny = dx / dl;
                    float ll = 4.2f * (1.15f - u);
                    g.line(qx, qy, qx + nx * ll + dx / dl * 1.5f, qy + ny * ll + dy / dl * 1.5f, col, 1.4f);
                    g.line(qx, qy, qx - nx * ll + dx / dl * 1.5f, qy - ny * ll + dy / dl * 1.5f, col, 1.4f);
                }
                px = qx; py = qy;
            }
        }
        g.circle(topX - 2, topY + 3, 2.8f, 0xFF8A5A32);
        g.circle(topX + 2, topY + 4, 2.4f, 0xFF6E5228);
    }

    public static void reeds(Px g, float x, float y, float h) {
        for (int i = 0; i < 3; i++) {
            float ox = (i - 1) * 4.5f;
            g.line(x + ox, y, x + ox + (i - 1) * 3f, y - h * (0.75f + i * 0.12f), 0xFF3E6B3A, 1.8f);
            g.oval(x + ox + (i - 1) * 3f - 1.6f, y - h * (0.75f + i * 0.12f) - 5, 3.2f, 6, 0xFF6B8E3A);
        }
    }

    public static void felucca(Px g, float x, float y, float w, float sail) {
        float h = w * 0.42f;
        // hull
        g.tri(x - w * 0.5f, y, x + w * 0.5f, y, x + w * 0.34f, y + h * 0.55f, 0xFF6B4526);
        g.tri(x - w * 0.5f, y, x - w * 0.34f, y + h * 0.55f, x + w * 0.34f, y + h * 0.55f, 0xFF8A5A32);
        g.rect(x - w * 0.5f, y - 2, w, 3, 0xFFB07A22);
        // mast
        g.rect(x - 1.5f, y - h * 1.75f, 3, h * 1.75f, 0xFF6B4526);
        // lateen sail
        float sy = y - h * 1.7f;
        g.tri(x - w * 0.34f * sail, y - h * 0.10f, x + 1, sy, x + w * 0.40f * sail, y - h * 0.16f, 0xFFFFF6E2);
        g.tri(x - w * 0.30f * sail, y - h * 0.14f, x + 1, sy + 4, x + w * 0.36f * sail, y - h * 0.20f, 0xFFF0E2C4);
        // flag
        g.tri(x + 1.5f, sy, x + 13, sy + 5, x + 1.5f, sy + 10, RED);
    }

    public static void sun(Px g, float x, float y, float r) {
        g.circle(x, y, r * 1.5f, 0x33FFE9B0);
        g.circle(x, y, r, 0xFFFFE9B0);
    }
}
