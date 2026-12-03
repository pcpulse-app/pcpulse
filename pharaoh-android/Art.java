package com.mdibrahim.pharaoh;

import android.graphics.Bitmap;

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
    public static Bitmap[] HERO;   // idle, run, attack, jump (the user's own sprite sheet)
    public static Bitmap[] HERO_W; // same poses flattened to white, for the hurt flash

    public static void setHero(Bitmap idle, Bitmap run, Bitmap attack, Bitmap jump) {
        HERO = new Bitmap[]{idle, run, attack, jump};
        HERO_W = new Bitmap[4];
        for (int i = 0; i < 4; i++) {
            Bitmap s = HERO[i];
            if (s == null) return;
            int w = s.getWidth(), h = s.getHeight();
            Bitmap wh = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int c = s.getPixel(x, y);
                    int al = c >>> 24;
                    if (al != 0) wh.setPixel(x, y, (al << 24) | 0x00FBF7EC);
                }
            }
            HERO_W[i] = wh;
        }
    }

    // MONSTERS from the user's sheets: [type][pose 0=idle 1=walk 2=attack 3=dead]
    public static Bitmap[][] MON;
    public static Bitmap[][] MON_W;
    // level backdrop photos (index = theme/level), pre-darkened, drawn with parallax
    public static Bitmap[] BG;
    // the user's prop sheet: pickups, jar turret variants, decor, story panel
    public static Bitmap PROP_COIN, PROP_JEWEL, PROP_SCROLL, PROP_CHEST, PROP_SARC, PROP_PAPYRUS;

    public static void setProps(Bitmap coin, Bitmap jewel, Bitmap scroll, Bitmap chest, Bitmap sarc, Bitmap papyrus) {
        PROP_COIN = coin; PROP_JEWEL = jewel; PROP_SCROLL = scroll;
        PROP_CHEST = chest; PROP_SARC = sarc; PROP_PAPYRUS = papyrus;
    }

    static Bitmap whiteOf(Bitmap s) {
        if (s == null) return null;
        int w = s.getWidth(), h = s.getHeight();
        Bitmap wh = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int c = s.getPixel(x, y);
                int al = c >>> 24;
                if (al != 0) wh.setPixel(x, y, (al << 24) | 0x00FBF7EC);
            }
        return wh;
    }

    public static void setMonsters(Bitmap[][] m) {
        MON = m;
        MON_W = new Bitmap[m.length][];
        for (int i = 0; i < m.length; i++) {
            if (m[i] == null) continue;
            MON_W[i] = new Bitmap[m[i].length];
            for (int k = 0; k < m[i].length; k++) MON_W[i][k] = whiteOf(m[i][k]);
        }
    }

    public static void setBackgrounds(Bitmap[] b) { BG = b; }

    /** start-menu backdrop (480x270, exactly the virtual screen). Null falls back to the drawn desert scene. */
    public static Bitmap MENU_BG;
    public static void setMenuBg(Bitmap b) { MENU_BG = b; }

    /** his ending-scene art, full screen. Drop ending_scene.png into assets and it replaces the
     *  placeholder ending backdrop; the story panels and the tap prompt still draw on top of it. */
    public static Bitmap ENDING_ART;
    public static void setEndingArt(Bitmap b) { ENDING_ART = b; }

    /** end-of-level gate (105x95, transparent). Null falls back to the drawn door. */
    public static Bitmap GATE;
    public static void setGate(Bitmap b) { GATE = b; }
    public static Bitmap[] BOSS, BOSS_W;
    public static void setBoss(Bitmap[] b) {
        BOSS = b;
        BOSS_W = new Bitmap[b.length];
        for (int i = 0; i < b.length; i++) BOSS_W[i] = b[i] == null ? null : whiteOf(b[i]);
    }
    /** Anubis sprite: i = 0 idle R,1 idle L,2 walk L,3 walk R,4 claw L,5 claw R,6 dead R. Feet centre cx, ground by. */
    public static void bossSpr(Px g, float cx, float by, int i, boolean flash) {
        Bitmap b = (flash ? BOSS_W : BOSS)[i];
        g.spr(b, cx - b.getWidth() / 2f, by - b.getHeight(), b.getWidth(), b.getHeight(), false);
    }
    public static Bitmap[] BTN, BTN_D; // attack, jump, left, right (+ dimmed pressed versions)
    public static void setButtons(Bitmap[] b) {
        BTN = b;
        BTN_D = new Bitmap[b.length];
        for (int i = 0; i < b.length; i++) {
            Bitmap s = b[i];
            Bitmap d = Bitmap.createBitmap(s.getWidth(), s.getHeight(), Bitmap.Config.ARGB_8888);
            for (int y = 0; y < s.getHeight(); y++)
                for (int x = 0; x < s.getWidth(); x++) {
                    int c = s.getPixel(x, y);
                    int al = c >>> 24;
                    if (al == 0) continue;
                    int r = (int) (((c >> 16) & 255) * 0.68f), gg = (int) (((c >> 8) & 255) * 0.68f), bb = (int) ((c & 255) * 0.68f);
                    d.setPixel(x, y, (al << 24) | (r << 16) | (gg << 8) | bb);
                }
            BTN_D[i] = d;
        }
    }
    public static Bitmap PROP_TORCH;
    public static void setTorch(Bitmap b) { PROP_TORCH = b; }
    public static Bitmap PROP_SWORD;
    public static void setSword(Bitmap b) { PROP_SWORD = b; }
    public static Bitmap PROP_PILLAR; // the user's pillar, 22x48, base anchored at ground
    public static void setPillar(Bitmap b) { PROP_PILLAR = b; }
    public static Bitmap[] PROP_JARS; // the 4 canopic jar props, used only by the background decor (never by an enemy)
    public static void setJars(Bitmap[] b) { PROP_JARS = b; }
    public static Bitmap TREAS_S, TREAS_B; // the user's treasure chest: 14x8 for the small blob, 20x12 for the big one
    public static void setTreasure(Bitmap s, Bitmap b) { TREAS_S = s; TREAS_B = b; }
    public static Bitmap[] INTRO;
    public static void setIntro(Bitmap[] b) { INTRO = b; }

    /**
     * Hero drawn from the four PNG poses. cx = feet centre, by = ground line.
     * The PNGs are cut, cleaned and scaled from the user's sheet, all four share one canvas
     * size and one feet baseline so the hero never jumps between poses.
     */
    public static void hero(Px g, float cx, float by, int pose, float t, boolean flip, int flash) {
        if (HERO == null) return;
        int i;
        float bob = 0;
        if (pose == 1) {              // run: the sheet has one run frame, so the cycle is the step bounce
            i = 1;
            float step = t - (float) Math.floor(t);   // 0..1 through the step he is taking
            bob = step < 0.45f ? 0 : -1f;             // planted on contact, lifted through the pass
        } else if (pose == 4) {       // attack
            i = 2;
        } else if (pose == 2 || pose == 3) { // rising / falling
            i = 3;
            bob = pose == 2 ? -1f : 0;
        } else {                      // idle, and hurt (idle flashing white)
            i = 0;
        }
        Bitmap b = (flash > 0 ? HERO_W : HERO)[i];
        if (b == null) return;
        float w = b.getWidth(), h = b.getHeight();
        float x = cx - w / 2f;
        float y = by - (h - 2) + bob; // 2 rows of the canvas sit under the feet
        // the attack pose is drawn facing LEFT in the sheet (the rest face right): flip it the other way
        g.spr(b, x, y, w, h, i == 2 ? !flip : flip);
    }

    // =====================================================================
    // MONSTERS. type index matches Game.M_* constants.
    // x,y = bottom centre, w,h = box.
    // =====================================================================
    public static void mon(Px g, int type, float cx, float by, float w, float h, float t, boolean flip, int flash) {
        mon(g, type, cx, by, w, h, t, flip, flash, 0);
    }

    /** every behavior type resolves to one of the user's own sheets; no generated monster art remains.
     *  2 scorpion, 8 worm -> croc; 3 cobra, 10 statue -> priest; 5 vulture, 9 ghost, 11 fire spirit, 12 bat -> scarab;
     *  6 guard -> mummy; 7 jar turret -> its own sheet (the snake warrior) */
    public static final int[] SHEET = {0, 1, 13, 14, 4, 0, 1, 7, 13, 0, 14, 0, 0, 13, 14};
    public static int sheetType(int t) { return t >= 0 && t < SHEET.length ? SHEET[t] : t; }

    /** spare sheets ready to wire later (bat and friends). Only a preview harness fills this; the game leaves it null. */
    public static Bitmap[][] MON_EXTRA;
    public static void setMonsterExtra(int type, Bitmap[] poses) {
        if (MON_EXTRA == null) MON_EXTRA = new Bitmap[15][];
        if (type >= 0 && type < MON_EXTRA.length) MON_EXTRA[type] = poses;
    }

    public static void mon(Px g, int type, float cx, float by, float w, float h, float t, boolean flip, int flash, int pose) {
        mon(g, type, cx, by, w, h, t, flip, flash, pose, t);
    }

    /** gait: steps taken, counted from distance travelled. Drives the walk cycle so the feet stay on the ground. */
    public static void mon(Px g, int type, float cx, float by, float w, float h, float t, boolean flip, int flash, int pose, float gait) {
        if (MON_EXTRA != null && type >= 0 && type < MON_EXTRA.length && MON_EXTRA[type] != null) {
            int pi = Math.max(0, Math.min(3, pose));
            Bitmap b = MON_EXTRA[type][pi];
            if (b == null) b = MON_EXTRA[type][0];
            float bw = b.getWidth(), bh = b.getHeight();
            g.spr(b, cx - bw / 2f, by - (bh - 2), bw, bh, flip);
            return;
        }
        type = sheetType(type);
        // user's sprite sheets take over these types when loaded
        if (MON != null && type >= 0 && type < MON.length && MON[type] != null && MON[type][0] != null) {
            int pi = Math.max(0, Math.min(3, pose));
            // one walk frame in the sheet, so the cycle steps between the walk art (contact) and the
            // idle art (pass) on the gait clock, and lifts 1 px on the pass - a real step, not a flutter
            float bob = 0;
            if (pi == 1 && type != 7) {
                float step = gait - (float) Math.floor(gait);
                if (step >= 0.5f) { pi = 0; bob = -1f; }
            }
            Bitmap b = (flash > 0 && MON_W[type] != null ? MON_W[type] : MON[type])[pi];
            if (b == null) b = MON[type][0];
            float bw = b.getWidth(), bh = b.getHeight();
            g.spr(b, cx - bw / 2f, by - (bh - 2) + bob, bw, bh, flip);
            return;
        }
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
        final float SC = 0.45f; // in-level coins at 45% size (about 8px) (HUD icon unchanged)
        if (PROP_COIN != null) { // the user's Eye-of-Horus gold coin, spinning
            float w = PROP_COIN.getWidth() * SC, h = PROP_COIN.getHeight() * SC; // always the full round coin, no squash
            g.spr(PROP_COIN, cx - w / 2, cy - h / 2, w, h, false);
            return;
        }
        // round gold coin that spins: the face narrows as it turns edge-on
        float s = (float) Math.abs(Math.cos(t * 4));
        if (s < 0.25f) { // edge-on: a thin gold line
            r(g, cx - 1, cy - 2.5f, 2, 5, GOLD_D);
            r(g, cx, cy - 2.5f, 1, 5, GOLD_L);
            return;
        }
        int[] rows = {2, 5, 5, 5, 2};
        for (int i = 0; i < 5; i++) {
            int wRow = Math.max(2, Math.round(rows[i] * s));
            float y = cy - 2.5f + i;
            r(g, cx - wRow / 2f, y, wRow, 1, GOLD_D);                    // rim
            if (wRow > 2) r(g, cx - wRow / 2f + 1, y, wRow - 2, 1, GOLD); // face
        }
        if (s > 0.55f) { // shine, only while the face is readable
            r(g, cx - 2, cy - 2, 1, 1, GOLD_L);
            r(g, cx - 1, cy - 1, 1, 2, GOLD_L);
            r(g, cx - 2, cy - 1, 1, 1, GOLD_L);
        }
    }

    public static void jewel(Px g, float cx, float cy, float t) {
        if (PROP_JEWEL != null) { // the user's diamond
            float b = (float) Math.sin(t * 3);
            float w = PROP_JEWEL.getWidth() * 0.8f, h = PROP_JEWEL.getHeight() * 0.8f;
            g.spr(PROP_JEWEL, cx - w / 2, cy - 2 - h / 2 + b, w, h, false);
            return;
        }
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
        if (PROP_COIN != null) {
            float h = 6 * s, w = h * PROP_COIN.getWidth() / PROP_COIN.getHeight();
            g.spr(PROP_COIN, cx - w / 2, cy - h / 2, w, h, false);
            return;
        }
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
        if (PROP_JEWEL != null) {
            float h = 5 * s, w = h * PROP_JEWEL.getWidth() / PROP_JEWEL.getHeight();
            g.spr(PROP_JEWEL, cx - w / 2, cy - h / 2, w, h, false);
            return;
        }
        float w = 7 * s, h = 8 * s;
        float x = cx - w / 2, y = cy - h / 2;
        g.rect(x + 2 * s, y, 3 * s, s, 0xFF9BF0FF);
        g.rect(x + s, y + s, 5 * s, 2 * s, 0xFF5FD8F0);
        g.rect(x + 2 * s, y + 3 * s, 3 * s, 2 * s, 0xFF2FA8CC);
        g.rect(x + 3 * s, y + 5 * s, s, 2 * s, 0xFF1E7E9C);
        g.rect(x + 2 * s, y + s, s, s, 0xFFD8FBFF);
    }

    /** attack icon: khopesh sword with a bright edge and a strike arc */
    public static void swordIcon(Px g, float cx, float cy, float h, boolean down) {
        float w = h * PROP_SWORD.getWidth() / PROP_SWORD.getHeight();
        g.uiSpr(PROP_SWORD, cx - w / 2, cy - h / 2, w, h);
        if (down) g.uiA(cx - w / 2 - 2, cy - h / 2, w + 4, h, 0xFFF0D060, 50);
    }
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
        if (PROP_SCROLL != null) { // the user's closed scroll
            float b = (float) Math.sin(t * 3);
            float w = PROP_SCROLL.getWidth(), h = PROP_SCROLL.getHeight();
            g.spr(PROP_SCROLL, cx - w / 2, cy - 1 - h / 2 + b, w, h, false);
            ra(g, cx - 8, cy - 10 + b, 16, 18, 0xFFF0D060, 40);
            return;
        }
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
        if (PROP_SWORD != null) { // the user's sword
            float h = 18, w = h * PROP_SWORD.getWidth() / PROP_SWORD.getHeight();
            g.spr(PROP_SWORD, cx - w / 2, cy - 12 + b, w, h, false);
            return;
        }
        r(g, cx - 1, cy - 2 + b, 2, 8, BR);
        r(g, cx - 1, cy - 9 + b, 2, 7, GOLD_L);
        r(g, cx + 1, cy - 8 + b, 2, 5, GOLD);
        r(g, cx + 3, cy - 5 + b, 1, 3, GOLD);
        ra(g, cx - 6, cy - 12 + b, 12, 18, 0xFFF7DE8A, 40);
    }

    /** torch flame, drawn in world space at the given top point */
    /** the torch stands on cy: the sprite's bottom edge sits exactly on that line, so a torch placed on
     *  the ground line touches the floor and never floats. */
    public static void torch(Px g, float cx, float cy, float t) {
        if (PROP_TORCH != null) { // the user's torch, 16px tall in game
            float h = 16, w = h * PROP_TORCH.getWidth() / PROP_TORCH.getHeight();
            g.spr(PROP_TORCH, cx - w / 2, cy - h, w, h, false);
            return;
        }
        r(g, cx - 1, cy - 8, 2, 8, BR);
        int f = (int) (Math.sin(t * 12 + cx) * 1);
        r(g, cx - 2, cy - 13 + f, 4, 6, 0xFFE8621E);
        r(g, cx - 1, cy - 15 + f, 2, 4, 0xFFF5A623);
        r(g, cx - 1, cy - 14 + f, 1, 2, 0xFFFFE07A);
        ra(g, cx - 6, cy - 18 + f, 12, 14, 0xFFF5A623, 45);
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
