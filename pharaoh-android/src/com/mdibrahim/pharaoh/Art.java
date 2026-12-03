package com.mdibrahim.pharaoh;

/**
 * All art is drawn in code as pixel rectangles, on a 1px grid of the virtual screen.
 * No bitmap assets are used, so everything scales crisply with the integer pixel scale.
 */
public class Art {

    // ---------------- palette ----------------
    public static final int OUT   = 0xFF120C10;
    public static final int OUT2  = 0xFF241A1E;
    public static final int BR_D  = 0xFF4A3324;
    public static final int BR    = 0xFF7A5232;
    public static final int BR_L  = 0xFFA97C4A;
    public static final int TAN   = 0xFFD9B483;
    public static final int TAN_L = 0xFFF0D3A6;
    public static final int SKIN  = 0xFFE0A87A;
    public static final int SKIN_D= 0xFFB87A4E;
    public static final int CLOTH = 0xFFF2EAD6;
    public static final int CLOTH_D=0xFFCFC3A8;
    public static final int RED   = 0xFFB03A3A;
    public static final int RED_D = 0xFF75222E;
    public static final int GOLD  = 0xFFE0A52C;
    public static final int GOLD_D= 0xFFA8741A;
    public static final int GOLD_L= 0xFFF7DE8A;
    public static final int BLUE  = 0xFF3B6EA5;
    public static final int BLUE_D= 0xFF23476E;
    public static final int GREEN = 0xFF4FA86B;
    public static final int GREEN_D=0xFF2C6A44;
    public static final int PURP  = 0xFF6D5F8A;
    public static final int PURP_D= 0xFF413455;
    public static final int GREY  = 0xFF8A8A94;
    public static final int GREY_D= 0xFF4E4A56;
    public static final int GREY_L= 0xFFC9C4BB;
    public static final int CYAN  = 0xFF7FD1E0;
    public static final int CYAN_D= 0xFF3FA8C9;
    public static final int ORANGE= 0xFFE88B3A;
    public static final int ORANGE_D=0xFFA8541E;
    public static final int WHITE = 0xFFFBF7EC;
    public static final int BLOOD = 0xFF8E1E28;
    public static final int SAND  = 0xFFE0C083;
    public static final int SAND_D= 0xFFC29C5C;
    public static final int SAND_DD=0xFF9A7742;

    /** when non-zero every rect is drawn in this colour (used for a 1px silhouette outline) */
    public static int OVER = 0;

    static void r(Px g, float x, float y, float w, float h, int c) { g.rect(x, y, w, h, OVER != 0 ? OVER : c); }

    /** pixel rectangle helper with alpha */
    static void ra(Px g, float x, float y, float w, float h, int c, int a) { g.rectA(x, y, w, h, c, a); }

    // =====================================================================
    // HERO: young Egyptian explorer, 12x16 units. x,y = feet centre.
    // =====================================================================
    public static void hero(Px g, float cx, float by, int pose, float t, boolean flip, int flash) {
        int u = 1; // pixel unit
        float x = Math.round(cx - 6 * u);
        float y = Math.round(by - 16 * u);
        int skin = flash > 0 ? WHITE : SKIN;
        int skinD = flash > 0 ? WHITE : SKIN_D;
        int cloth = flash > 0 ? WHITE : CLOTH;
        int clothD = flash > 0 ? WHITE : CLOTH_D;
        int hat = flash > 0 ? WHITE : BR;
        int hatD = flash > 0 ? WHITE : BR_D;
        int pack = flash > 0 ? WHITE : BR_D;
        int boot = flash > 0 ? WHITE : OUT2;

        float bob = 0;
        int legA = 0, legB = 0, armY = 0;
        if (pose == 1) { // run
            int f = ((int) (t * 10)) % 4;
            bob = (f == 1 || f == 3) ? -1 : 0;
            if (f == 0) { legA = -2; legB = 2; }
            if (f == 1) { legA = 0; legB = 0; }
            if (f == 2) { legA = 2; legB = -2; }
            if (f == 3) { legA = 0; legB = 0; }
            armY = (f == 0 || f == 2) ? 1 : 0;
        } else if (pose == 0) { // idle breathe
            bob = (Math.sin(t * 2.2) > 0) ? 0 : 0.5f;
        }
        y += bob;

        // backpack (behind body)
        r(g, x + (flip ? 8 : 0), y + 6, 4, 5, pack);
        r(g, x + (flip ? 8 : 0), y + 6, 4, 1, hatD);

        // head + face
        r(g, x + 3, y + 3, 6, 5, skin);
        r(g, x + 3, y + 3, 6, 1, skinD);
        // eyes
        r(g, x + (flip ? 3 : 7), y + 5, 1, 2, OUT);
        r(g, x + (flip ? 7 : 3), y + 5, 1, 1, OUT2);
        // hat
        r(g, x + 2, y + 1, 8, 2, hat);
        r(g, x + 1, y + 2, 10, 1, hatD);
        r(g, x + 3, y + 0, 6, 1, hat);
        // scarf / collar
        r(g, x + 2, y + 8, 8, 1, RED);
        // shirt / torso
        r(g, x + 3, y + 8, 6, 4, cloth);
        r(g, x + 3, y + 11, 6, 1, clothD);
        // vest straps
        r(g, x + 3, y + 8, 1, 4, hatD);
        r(g, x + 8, y + 8, 1, 4, hatD);
        // legs
        r(g, x + 3 + legA, y + 12, 2, 3, clothD);
        r(g, x + 7 + legB, y + 12, 2, 3, clothD);
        r(g, x + 2 + legA, y + 15, 3, 1, boot);
        r(g, x + 6 + legB, y + 15, 3, 1, boot);

        // arms + khopesh
        if (pose == 4) { // attack swing
            float sw = Math.min(1f, t * 6f);
            int ax = (int) (6 + 4 * Math.sin(sw * 3.14f));
            r(g, x + 8, y + 8 - (int) (2 * sw), 2, 2, skin);
            // khopesh blade arc
            for (int i = 0; i < 5; i++) {
                float bx = x + (flip ? 2 - i : 10 + i);
                float byy = y + 6 - (i * (1 + 2 * sw));
                r(g, bx, byy, 1, 2, i > 3 ? WHITE : GOLD_L);
            }
            r(g, x + (flip ? 9 : 2), y + 7, 2, 2, BR_L);
        } else {
            r(g, x + (flip ? 1 : 9), y + 8 + armY, 2, 4, skin);
            r(g, x + (flip ? 2 : 8), y + 7 + armY, 2, 2, cloth);
            // idle weapon on the back
            r(g, x + (flip ? 1 : 9), y + 12 + armY, 1, 3, GOLD_D);
        }
        if (pose == 5) { // hurt
            r(g, x + 2, y + 4, 8, 1, RED);
        }
    }

    // =====================================================================
    // MONSTERS. type index matches Game.M_* constants.
    // x,y = bottom centre, w,h = box.
    // =====================================================================
    public static void mon(Px g, int type, float cx, float by, float w, float h, float t, boolean flip, int flash) {
        float x = Math.round(cx - w / 2), y = Math.round(by - h);
        int F = flash > 0 ? WHITE : 0;
        switch (type) {
            case 0: { // scarab beetle
                int sh = (int) (Math.sin(t * 8) * 1);
                r(g, x + 2, y + 4, w - 4, h - 5, F != 0 ? F : 0xFF2E5E8C);
                r(g, x + 2, y + 4, w - 4, 2, F != 0 ? F : 0xFF4C86B8);
                r(g, x + 4, y + 2, 3, 3, F != 0 ? F : 0xFF1E3F63);
                for (int i = 0; i < 3; i++) {
                    r(g, x + 1, y + 5 + i * 3 + sh, 2, 1, OUT);
                    r(g, x + w - 3, y + 5 + i * 3 - sh, 2, 1, OUT);
                }
                r(g, x + 5, y + 6, 1, 1, GOLD_L);
                r(g, x + 8, y + 6, 1, 1, GOLD_L);
                break;
            }
            case 1: { // mummy
                int sh = (int) (Math.sin(t * 3) * 1);
                r(g, x + 2, y + 2 + sh, w - 4, h - 3, F != 0 ? F : 0xFFD8CDB4);
                for (int i = 0; i < 5; i++) r(g, x + 2, y + 3 + i * 3 + sh, w - 4, 1, 0xFFB8A98C);
                r(g, x + 4, y + 5 + sh, 2, 2, F != 0 ? F : 0xFF120C10);
                r(g, x + w - 6, y + 5 + sh, 2, 2, F != 0 ? F : 0xFF120C10);
                r(g, x + 3, y + h - 4, 2, 4, 0xFFC4B596);
                r(g, x + w - 5, y + h - 4, 2, 4, 0xFFC4B596);
                break;
            }
            case 2: { // sand scorpion
                r(g, x + 4, y + 6, w - 8, 5, F != 0 ? F : 0xFF8A5A2E);
                r(g, x + 5, y + 5, w - 10, 2, F != 0 ? F : 0xFFA87342);
                // claws
                r(g, x + 1, y + 7, 3, 2, F != 0 ? F : 0xFF8A5A2E);
                r(g, x + w - 4, y + 7, 3, 2, F != 0 ? F : 0xFF8A5A2E);
                // tail
                r(g, x + w - 5, y + 4, 2, 2, F != 0 ? F : 0xFF8A5A2E);
                r(g, x + w - 4, y + 2, 2, 2, F != 0 ? F : 0xFF8A5A2E);
                r(g, x + w - 2, y, 2, 2, F != 0 ? F : 0xFFD8B25A);
                for (int i = 0; i < 3; i++) { r(g, x + 4 + i * 3, y + 11, 1, 2, OUT); }
                r(g, x + 5, y + 7, 1, 1, RED);
                break;
            }
            case 3: { // cobra
                int hh = (int) (Math.sin(t * 4) * 2);
                r(g, x + 3, y + h - 6, w - 6, 6, F != 0 ? F : 0xFF3E6E3A);
                r(g, x + 4, y + 2 + hh, w - 8, h - 7, F != 0 ? F : 0xFF4E8A44);
                r(g, x + 4, y + 1 + hh, w - 8, 3, F != 0 ? F : 0xFF6AAE56);
                r(g, x + 5, y + 3 + hh, 1, 1, RED);
                r(g, x + w - 6, y + 3 + hh, 1, 1, RED);
                r(g, x + 6, y + 5 + hh, w - 12, 1, OUT);
                break;
            }
            case 4: { // jackal
                int sh = (int) (Math.sin(t * 7) * 1);
                r(g, x + 2, y + 5 + sh, w - 6, h - 6, F != 0 ? F : 0xFF2B2B36);
                r(g, x + w - 7, y + 2 + sh, 5, 4, F != 0 ? F : 0xFF2B2B36);
                r(g, x + w - 6, y + sh, 1, 2, F != 0 ? F : 0xFF2B2B36);
                r(g, x + w - 4, y + sh, 1, 2, F != 0 ? F : 0xFF2B2B36);
                r(g, x + w - 5, y + 3 + sh, 1, 1, GOLD_L);
                r(g, x + 1, y + 4 + sh, 2, 2, F != 0 ? F : 0xFF2B2B36);
                r(g, x + 3, y + h - 4, 1, 4, F != 0 ? F : 0xFF2B2B36);
                r(g, x + w - 6, y + h - 4, 1, 4, F != 0 ? F : 0xFF2B2B36);
                break;
            }
            case 5: { // vulture
                int f = (int) (Math.sin(t * 9) * 2);
                r(g, x + 4, y + 4, w - 8, h - 6, F != 0 ? F : 0xFF3A2A20);
                r(g, x + 1, y + 3 - f, 4, 3, F != 0 ? F : 0xFF4E382A);
                r(g, x + w - 5, y + 3 + f, 4, 3, F != 0 ? F : 0xFF4E382A);
                r(g, x + w - 5, y + 2, 2, 2, F != 0 ? F : 0xFFC8B48A);
                r(g, x + w - 3, y + 3, 2, 1, GOLD);
                r(g, x + 5, y + 5, 1, 1, RED);
                break;
            }
            case 6: { // anubis guard with spear
                r(g, x + 2, y + 4, w - 4, h - 4, F != 0 ? F : 0xFF1F2A3C);
                r(g, x + 3, y + 1, w - 6, 4, F != 0 ? F : 0xFF2C3A52);
                r(g, x + 4, y, 1, 2, F != 0 ? F : 0xFF2C3A52);
                r(g, x + w - 5, y, 1, 2, F != 0 ? F : 0xFF2C3A52);
                r(g, x + 4, y + 2, 1, 1, GOLD_L);
                r(g, x + w - 5, y + 2, 1, 1, GOLD_L);
                r(g, x + 3, y + 7, w - 6, 1, GOLD_D);
                // spear
                r(g, x + (flip ? 0 : w - 1), y - 2, 1, h + 2, BR);
                r(g, x + (flip ? 0 : w - 1), y - 4, 1, 3, GREY_L);
                break;
            }
            case 7: { // cursed canopic jar
                r(g, x + 3, y + 5, w - 6, h - 5, F != 0 ? F : 0xFFB8894E);
                r(g, x + 4, y + 2, w - 8, 4, F != 0 ? F : 0xFFD9A868);
                r(g, x + 5, y + 1, w - 10, 2, F != 0 ? F : 0xFF8E1E28);
                r(g, x + 5, y + 8, 1, 2, OUT);
                r(g, x + w - 6, y + 8, 1, 2, OUT);
                r(g, x + 4, y + 12, w - 8, 1, GOLD_D);
                break;
            }
            case 8: { // sand worm
                int e = (int) (Math.sin(t * 5) * 2);
                r(g, x + 3, y + h - 8 + e, w - 6, 8 - e, F != 0 ? F : 0xFFC08A50);
                r(g, x + 4, y + h - 12 + e, w - 8, 5, F != 0 ? F : 0xFFD8A468);
                r(g, x + 5, y + h - 13 + e, 2, 2, F != 0 ? F : 0xFFF2EAD6);
                r(g, x + w - 7, y + h - 13 + e, 2, 2, F != 0 ? F : 0xFFF2EAD6);
                r(g, x + 6, y + h - 10 + e, w - 12, 2, OUT);
                for (int i = 0; i < 3; i++) r(g, x + 4 + i * 3, y + h - 16 + e, 1, 2, 0xFFB07A44);
                break;
            }
            case 9: { // ghost pharaoh
                int bob = (int) (Math.sin(t * 2) * 2);
                ra(g, x + 2, y + 2 + bob, w - 4, h - 4, F != 0 ? WHITE : 0xFF9EDCE8, 150);
                ra(g, x + 3, y + 1 + bob, w - 6, 3, F != 0 ? WHITE : 0xFFE0A52C, 190);
                ra(g, x + 4, y + 5 + bob, 2, 2, 0xFF120C10, 220);
                ra(g, x + w - 6, y + 5 + bob, 2, 2, 0xFF120C10, 220);
                ra(g, x + 4, y + h - 6 + bob, w - 8, 2, 0xFF9EDCE8, 90);
                break;
            }
            case 10: { // dormant stone statue
                boolean awake = flash > 0;
                r(g, x + 2, y, w - 4, h, awake ? 0xFFB0A79A : GREY);
                r(g, x + 3, y + 1, w - 6, 4, awake ? 0xFFD0C6B4 : GREY_L);
                r(g, x + 4, y + 3, 2, 1, awake ? RED : GREY_D);
                r(g, x + w - 6, y + 3, 2, 1, awake ? RED : GREY_D);
                r(g, x + 3, y + 8, w - 6, 1, GREY_D);
                r(g, x + 5, y + 10, 1, 3, GREY_D);
                r(g, x + w - 6, y + 12, 1, 3, GREY_D);
                break;
            }
            case 11: { // fire spirit
                int f = (int) (Math.sin(t * 11) * 1);
                r(g, x + 4, y + 4, w - 8, h - 5, F != 0 ? F : 0xFFE8621E);
                r(g, x + 5, y + 1 + f, w - 10, 4, F != 0 ? F : 0xFFF5A623);
                r(g, x + 6, y + 5, w - 12, 3, 0xFFFFE07A);
                r(g, x + 5, y + 7, 1, 1, OUT);
                r(g, x + w - 6, y + 7, 1, 1, OUT);
                ra(g, x + 3, y + 2, w - 6, 3, 0xFFFFC04A, 120);
                break;
            }
            case 12: { // bat
                int f = (int) (Math.sin(t * 16) * 2);
                r(g, x + 5, y + 4, w - 10, 5, F != 0 ? F : 0xFF3A2A3A);
                r(g, x, y + 2 + f, 6, 3, F != 0 ? F : 0xFF4A3648);
                r(g, x + w - 6, y + 2 - f, 6, 3, F != 0 ? F : 0xFF4A3648);
                r(g, x + 6, y + 5, 1, 1, RED);
                r(g, x + w - 7, y + 5, 1, 1, RED);
                r(g, x + 6, y + 2, 1, 2, F != 0 ? F : 0xFF3A2A3A);
                r(g, x + w - 7, y + 2, 1, 2, F != 0 ? F : 0xFF3A2A3A);
                break;
            }
            case 13: { // crocodile
                r(g, x, y + 6, w, 6, F != 0 ? F : 0xFF3E6E46);
                r(g, x, y + 4, w - 4, 3, F != 0 ? F : 0xFF4E8A54);
                r(g, x + w - 3, y + 5, 3, 3, F != 0 ? F : 0xFF3E6E46);
                r(g, x + w - 4, y + 6, 1, 1, GOLD_L);
                for (int i = 0; i < 4; i++) r(g, x + 2 + i * 3, y + 4, 1, 1, WHITE);
                r(g, x + 1, y + 12, 2, 2, F != 0 ? F : 0xFF2E5236);
                r(g, x + w - 4, y + 12, 2, 2, F != 0 ? F : 0xFF2E5236);
                break;
            }
            default: { // 14: cursed priest
                r(g, x + 2, y + 3, w - 4, h - 3, F != 0 ? F : 0xFF3A2A46);
                r(g, x + 4, y + 1, w - 8, 4, F != 0 ? F : 0xFF5A4468);
                r(g, x + 5, y + 2, 1, 1, CYAN);
                r(g, x + w - 6, y + 2, 1, 1, CYAN);
                r(g, x + 3, y + 8, w - 6, 1, GOLD_D);
                // staff with orb
                r(g, x + (flip ? 1 : w - 2), y - 2, 1, h + 2, BR);
                r(g, x + (flip ? 0 : w - 3), y - 4, 3, 3, CYAN);
                ra(g, x + (flip ? -1 : w - 4), y - 5, 5, 5, CYAN, 90);
                break;
            }
        }
    }

    // =====================================================================
    // BOSS: Anubis, 34x40 units. x,y = bottom centre.
    // =====================================================================
    public static void boss(Px g, float cx, float by, float t, int pose, int flash) {
        float w = 34, h = 40;
        float x = Math.round(cx - w / 2), y = Math.round(by - h);
        int F = flash > 0 ? WHITE : 0;
        int body = F != 0 ? WHITE : 0xFF35446B;
        int body2 = F != 0 ? WHITE : 0xFF4C6091;
        int gold = F != 0 ? WHITE : GOLD;
        float bob = (float) (Math.sin(t * 2) * 1.5);
        y += bob;

        // outline
        r(g, x + 7, y + 15, 20, 17, 0xFF0E1420);
        r(g, x + 10, y + 3, 14, 13, 0xFF0E1420);
        // legs
        r(g, x + 8, y + 30, 6, 10, body);
        r(g, x + 20, y + 30, 6, 10, body);
        r(g, x + 7, y + 38, 8, 2, gold);
        r(g, x + 19, y + 38, 8, 2, gold);
        // torso
        r(g, x + 8, y + 16, 18, 16, body);
        r(g, x + 10, y + 18, 14, 12, body2);
        // chest plate
        r(g, x + 12, y + 20, 10, 6, gold);
        r(g, x + 15, y + 21, 4, 4, F != 0 ? WHITE : RED_D);
        // arms
        r(g, x + 3, y + 17, 6, 13, body);
        r(g, x + 25, y + 17, 6, 13, body);
        r(g, x + 2, y + 28, 7, 3, gold);
        r(g, x + 25, y + 28, 7, 3, gold);
        // jackal head
        r(g, x + 11, y + 4, 12, 12, body);
        r(g, x + 9, y + 12, 16, 5, body);          // muzzle
        r(g, x + 12, y + 1, 3, 4, body);           // ear
        r(g, x + 19, y + 1, 3, 4, body);           // ear
        r(g, x + 13, y + 1, 1, 2, gold);
        r(g, x + 20, y + 1, 1, 2, gold);
        // eyes glow
        r(g, x + 13, y + 8, 3, 2, F != 0 ? WHITE : 0xFFFF3B2E);
        r(g, x + 18, y + 8, 3, 2, F != 0 ? WHITE : 0xFFFF3B2E);
        ra(g, x + 12, y + 7, 5, 4, 0xFFFF3B2E, 70);
        ra(g, x + 17, y + 7, 5, 4, 0xFFFF3B2E, 70);
        // nemes headdress stripes
        for (int i = 0; i < 4; i++) {
            r(g, x + 10, y + 5 + i * 3, 2, 1, gold);
            r(g, x + 22, y + 5 + i * 3, 2, 1, gold);
        }
        // staff
        float sx = x + (pose == 1 ? 30 : 30);
        r(g, sx, y - 6, 2, 46, BR);
        r(g, sx - 2, y - 10, 6, 5, gold);
        r(g, sx - 1, y - 9, 4, 3, F != 0 ? WHITE : CYAN);
        ra(g, sx - 5, y - 13, 12, 12, CYAN, pose == 1 ? 120 : 60);
        // ankh on chest
        r(g, x + 16, y + 22, 2, 6, F != 0 ? WHITE : CYAN_D);
        r(g, x + 14, y + 24, 6, 2, F != 0 ? WHITE : CYAN_D);
    }

    // =====================================================================
    // PICKUPS + PROPS
    // =====================================================================
    public static void coin(Px g, float cx, float cy, float t) {
        int f = (int) (Math.abs(Math.cos(t * 4)) * 3);
        r(g, cx - 3, cy - 5, 6 - f, 10, GOLD);
        r(g, cx - 3 + (6 - f) / 2, cy - 4, Math.max(1, 2 - f / 2), 8, GOLD_L);
        r(g, cx - 3, cy - 5, 6 - f, 1, GOLD_D);
    }

    public static void jewel(Px g, float cx, float cy, float t) {
        int b = (int) (Math.sin(t * 3) * 1);
        r(g, cx - 2, cy - 6 + b, 4, 3, 0xFF6FE0F0);
        r(g, cx - 3, cy - 4 + b, 6, 3, 0xFF39B8D8);
        r(g, cx - 2, cy - 2 + b, 4, 2, 0xFF8CF0FF);
        ra(g, cx - 5, cy - 8 + b, 10, 10, 0xFF6FE0F0, 50);
    }

    /** proper pixel heart icon, 7x6 units scaled by s */
    public static void heart(Px g, float cx, float cy, float s) {
        int fill = 0xFFE8464A, dark = 0xFF9E1F2A, hi = 0xFFFF9EA0;
        String[] pat = {".XX.XX.", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."};
        float w = 7 * s, h = 6 * s;
        float x = cx - w / 2, y = cy - h / 2;
        for (int r = 0; r < pat.length; r++) {
            for (int c = 0; c < 7; c++) {
                if (pat[r].charAt(c) == 'X') {
                    int col = (r >= 3) ? dark : fill;
                    if (r == 1 && (c == 1 || c == 2)) col = hi;
                    g.rect(x + c * s, y + r * s, s, s, col);
                }
            }
        }
    }

    /** small coin icon with an ankh stamped on it */
    public static void coinIcon(Px g, float cx, float cy, float s, float t) {
        float w = 8 * s, h = 8 * s;
        float x = cx - w / 2, y = cy - h / 2;
        g.rect(x + s, y, 6 * s, 8 * s, GOLD);
        g.rect(x, y + s, 8 * s, 6 * s, GOLD);
        g.rect(x + s, y, 6 * s, s, GOLD_L);
        g.rect(x + s, y + 7 * s, 6 * s, s, GOLD_D);
        // ankh
        g.rect(x + 3 * s, y + 2 * s, 2 * s, s, GOLD_D);
        g.rect(x + 2 * s, y + 3 * s, 4 * s, s, GOLD_D);
        g.rect(x + 3 * s, y + 4 * s, 2 * s, 2 * s, GOLD_D);
    }

    /** jewel icon */
    public static void jewelIcon(Px g, float cx, float cy, float s) {
        float w = 7 * s, h = 8 * s;
        float x = cx - w / 2, y = cy - h / 2;
        g.rect(x + 2 * s, y, 3 * s, s, 0xFF9BF0FF);
        g.rect(x + s, y + s, 5 * s, 2 * s, 0xFF5FD8F0);
        g.rect(x + 2 * s, y + 3 * s, 3 * s, 2 * s, 0xFF2FA8CC);
        g.rect(x + 3 * s, y + 5 * s, s, 2 * s, 0xFF1E7E9C);
        g.rect(x + 2 * s, y + s, s, s, 0xFFD8FBFF);
    }

    /** attack icon: khopesh sword with a bright edge and a strike arc */
    public static void attackIcon(Px g, float cx, float cy, float s, boolean down) {
        int steel = down ? 0xFFFFFFFF : 0xFFE8EEF4;
        int steelD = down ? 0xFFBFCBD8 : 0xFF9AA7B4;
        int gold = down ? 0xFFF7DE8A : 0xFFE0A52C;
        int goldD = 0xFFA8741A;
        // blade (curved khopesh)
        g.rect(cx - s, cy - 11 * s, 3 * s, 8 * s, steel);
        g.rect(cx - s, cy - 11 * s, s, 8 * s, 0xFFFFFFFF);
        g.rect(cx, cy - 11 * s, 2 * s, 8 * s, steelD);
        g.rect(cx + 2 * s, cy - 9 * s, s, 5 * s, steel);
        g.rect(cx + 3 * s, cy - 7 * s, s, 3 * s, steelD);
        // guard
        g.rect(cx - 4 * s, cy - 3 * s, 9 * s, 2 * s, gold);
        g.rect(cx - 4 * s, cy - 1 * s, 9 * s, s, goldD);
        // grip
        g.rect(cx - s, cy - s, 3 * s, 5 * s, 0xFF7A5232);
        g.rect(cx - s, cy - s, s, 5 * s, 0xFFA97C4A);
        // pommel
        g.rect(cx - 2 * s, cy + 4 * s, 5 * s, 2 * s, gold);
        // strike arc
        int arc = down ? 0xFFFFFFFF : 0xFFF7DE8A;
        for (int i = 0; i < 5; i++) g.rect(cx + (4 + i) * s, cy - (7 - i) * s, s, s, arc);
        for (int i = 0; i < 3; i++) g.rect(cx - (5 + i) * s, cy - (4 + i) * s, s, s, arc);
    }

    public static void papyrus(Px g, float cx, float cy, float t) {
        int b = (int) (Math.sin(t * 3) * 1);
        r(g, cx - 5, cy - 7 + b, 10, 12, 0xFFE8D7A8);
        r(g, cx - 5, cy - 7 + b, 10, 1, 0xFFC9B383);
        r(g, cx - 5, cy + 4 + b, 10, 1, 0xFFC9B383);
        r(g, cx - 4, cy - 5 + b, 8, 1, 0xFF8A6A3A);
        r(g, cx - 4, cy - 3 + b, 6, 1, 0xFF8A6A3A);
        r(g, cx - 4, cy - 1 + b, 7, 1, 0xFF8A6A3A);
        ra(g, cx - 8, cy - 10 + b, 16, 18, 0xFFF0D060, 40);
    }

    public static void khopeshPickup(Px g, float cx, float cy, float t) {
        int b = (int) (Math.sin(t * 3) * 1);
        r(g, cx - 1, cy - 2 + b, 2, 8, BR);
        r(g, cx - 1, cy - 9 + b, 2, 7, GOLD_L);
        r(g, cx + 1, cy - 8 + b, 2, 5, GOLD);
        r(g, cx + 3, cy - 5 + b, 1, 3, GOLD);
        ra(g, cx - 6, cy - 12 + b, 12, 18, 0xFFF7DE8A, 40);
    }

    /** torch flame, drawn in world space at the given top point */
    public static void torch(Px g, float cx, float cy, float t) {
        r(g, cx - 1, cy, 2, 8, BR);
        int f = (int) (Math.sin(t * 12 + cx) * 1);
        r(g, cx - 2, cy - 5 + f, 4, 6, 0xFFE8621E);
        r(g, cx - 1, cy - 7 + f, 2, 4, 0xFFF5A623);
        r(g, cx - 1, cy - 6 + f, 1, 2, 0xFFFFE07A);
        ra(g, cx - 6, cy - 10 + f, 12, 14, 0xFFF5A623, 45);
    }

    public static void jar(Px g, float x, float y, int col) {
        r(g, x + 1, y + 2, 8, 12, col);
        r(g, x + 2, y, 6, 3, Px.mul(col, 1.25f));
        r(g, x + 3, y - 2, 4, 2, GOLD_D);
        r(g, x + 2, y + 5, 1, 1, OUT2);
        r(g, x + 7, y + 5, 1, 1, OUT2);
        r(g, x + 2, y + 9, 6, 1, Px.mul(col, 0.8f));
    }

    public static void sarcophagus(Px g, float x, float y, int col) {
        r(g, x, y, 14, 26, col);
        r(g, x + 1, y + 1, 12, 24, Px.mul(col, 1.18f));
        r(g, x + 3, y + 3, 8, 8, Px.mul(col, 0.86f));
        r(g, x + 4, y + 6, 2, 2, GOLD);
        r(g, x + 8, y + 6, 2, 2, GOLD);
        r(g, x + 4, y + 13, 6, 1, GOLD_D);
        r(g, x + 5, y + 16, 4, 5, Px.mul(col, 0.8f));
    }

    public static void column(Px g, float x, float y, int h, int col) {
        r(g, x, y, 12, h, col);
        r(g, x, y, 3, h, Px.mul(col, 1.15f));
        r(g, x + 9, y, 3, h, Px.mul(col, 0.82f));
        for (int i = 0; i < h; i += 10) r(g, x, y + i, 12, 1, Px.mul(col, 0.7f));
        r(g, x - 2, y - 4, 16, 4, Px.mul(col, 1.1f));
    }

    public static void rock(Px g, float x, float y, float w, float h, int col) {
        r(g, x + 1, y, w - 2, h, col);
        r(g, x, y + 2, w, h - 4, col);
        r(g, x + 2, y, w - 6, 2, Px.mul(col, 1.2f));
        r(g, x + 3, y + h - 3, 3, 3, Px.mul(col, 0.75f));
    }
}
