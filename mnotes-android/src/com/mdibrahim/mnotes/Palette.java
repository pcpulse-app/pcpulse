package com.mdibrahim.mnotes;

/** Every colour in the app lives here. Change a value and the whole app follows.
 *  Security palette: deep navy, teal, green. Both modes are fully specified, not one recoloured. */
public class Palette {
    public static boolean dark = true;

    // light (normal) mode - red notebook, warm gold hardware, paper
    static final int L_BG     = 0xFFF6F1EE;
    static final int L_SURF   = 0xFFFFFFFF;
    static final int L_SURF2  = 0xFFEFE5E0;
    static final int L_FIELD  = 0xFFFBF7F4;
    static final int L_INK    = 0xFF24100E;
    static final int L_SUB    = 0xFF7C625D;
    static final int L_BAR    = 0xFF7C1814;
    static final int L_ONBAR  = 0xFFFFF5F2;
    static final int L_ACCENT = 0xFFC42B2B;
    static final int L_GOLD   = 0xFF9C6B24;
    static final int L_SAFE   = 0xFF9C6B24;
    static final int L_DANGER = 0xFF8E1B14;
    static final int L_LINE   = 0xFFE6D9D3;
    static final int L_SHADE  = 0x14000000;

    // dark mode - the same notebook at night
    static final int D_BG     = 0xFF100A09;
    static final int D_SURF   = 0xFF1A100F;
    static final int D_SURF2  = 0xFF271715;
    static final int D_FIELD  = 0xFF221413;
    static final int D_INK    = 0xFFF7EEE9;
    static final int D_SUB    = 0xFFB79E97;
    static final int D_BAR    = 0xFF0A0605;
    static final int D_ONBAR  = 0xFFF7EEE9;
    static final int D_ACCENT = 0xFFE2483C;
    static final int D_GOLD   = 0xFFE8BE7E;
    static final int D_SAFE   = 0xFFE8BE7E;
    static final int D_DANGER = 0xFFFF6A5A;
    static final int D_LINE   = 0xFF33201C;
    static final int D_SHADE  = 0x33000000;

    public static int bg()     { return dark ? D_BG     : L_BG; }
    public static int surf()   { return dark ? D_SURF   : L_SURF; }
    public static int surf2()  { return dark ? D_SURF2  : L_SURF2; }
    public static int field()  { return dark ? D_FIELD  : L_FIELD; }
    public static int ink()    { return dark ? D_INK    : L_INK; }
    public static int sub()    { return dark ? D_SUB    : L_SUB; }
    public static int bar()    { return dark ? D_BAR    : L_BAR; }
    public static int onBar()  { return dark ? D_ONBAR  : L_ONBAR; }
    public static int accent() { return dark ? D_ACCENT : L_ACCENT; }
    public static int safe()   { return dark ? D_SAFE   : L_SAFE; }
    public static int gold()   { return dark ? D_GOLD   : L_GOLD; }
    public static int danger() { return dark ? D_DANGER : L_DANGER; }
    public static int line()   { return dark ? D_LINE   : L_LINE; }
    public static int shade()  { return dark ? D_SHADE  : L_SHADE; }

    public static int alpha(int color, float a) {
        int al = Math.max(0, Math.min(255, (int) (a * 255)));
        return (color & 0x00FFFFFF) | (al << 24);
    }
}
