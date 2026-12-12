package com.mdibrahim.quran;

import android.graphics.Typeface;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;

/** Measures what a drag and a flick actually do, on the real Android graphics stack. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Motion {

    static final int W = 1080, H = 2400, Z = 3;
    static final String DIR = "/home/sandbox/build/quran/assets/";

    static Ui ui() throws Exception {
        final java.util.HashMap<String, Integer> db = new java.util.HashMap<String, Integer>();
        Ui u = new Ui(new Ui.Store() {
            public int getInt(String k, int d) { Integer v = db.get(k); return v == null ? d : v; }
            public void putInt(String k, int v) { db.put(k, v); }
        }, new Ui.Host() {
            public void vibrate(int ms) { }
            public void openUrl(String x) { }
            public void bars(boolean dark) { }
        });
        u.setFonts(face("sans_ar.ttf"), face("sans_ar_bold.ttf"), face("kufi.ttf"),
                   face("kufi_reg.ttf"), face("amiri_bold.ttf"), face("QuranText.ttf"));
        u.restore();
        u.resize(W, H);
        u.setInsets(96, 72);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888);
        u.render(new android.graphics.Canvas(bmp));      // sets the zoom the app draws with
        for (int i = 0; i < 40; i++) u.update(1f / 60f);
        return u;
    }

    static Typeface face(String n) { return Typeface.createFromFile(new File(DIR + n)); }

    /** drag the finger up in small steps, then lift */
    static void swipe(Ui u, float totalUnits, int steps, long gapMs, int startYpx) throws Exception {
        u.touch(0, 540, startYpx);
        float per = totalUnits / steps;
        for (int i = 1; i <= steps; i++) {
            Thread.sleep(gapMs);
            u.touch(1, 540, startYpx - i * per * Z);
        }
        Thread.sleep(gapMs);
        u.touch(2, 540, startYpx - totalUnits * Z);
    }

    static float[] glide(Ui u, boolean home) {
        float start = home ? u.homeScroll : u.readScroll;
        int frames = 0;
        float moved = 0;
        while (u.vel != 0 && frames < 900) {
            float before = home ? u.homeScroll : u.readScroll;
            u.update(1f / 60f);
            moved += Math.abs((home ? u.homeScroll : u.readScroll) - before);
            frames++;
        }
        return new float[]{u.vel, moved, frames / 60f};
    }

    static void loadText() throws Exception {
        java.io.InputStream in = new java.io.FileInputStream(DIR + "quran.txt");
        Quran.load(in);
    }

    @Test
    public void spacing() throws Exception {
        loadText();
        Ui u = ui();
        u.cur = 1; u.layoutRead();
        float gmin = 999, gmax = 0, gsum = 0; long gn = 0;
        float wmin = 999, wmax = 0, wsum = 0; int lines = 0; int offRight = 0; int shortLines = 0; int tight = 0;
        for (int s2 = 0; s2 < 20; s2++) {
            u.cur = s2; u.layoutRead();
            for (int q = 0; q < u.lnStart.length; q++) {
                int a = u.lnStart[q], b = u.lnEnd[q];
                float w = (u.tokR[b - 1] + u.tokW[b - 1]) - u.tokR[a];
                wsum += w; lines++; wmin = Math.min(wmin, w); wmax = Math.max(wmax, w);
                if (q < u.lnStart.length - 1 && w < 323.5f) shortLines++;
                if (u.tokR[a] > 0.01f) offRight++;
                for (int k = a + 1; k < b; k++) {
                    if (u.tokNum[k] == 0) {
                        float g = u.tokR[k] - (u.tokR[k - 1] + u.tokW[k - 1]);
                        gsum += g; gn++; gmin = Math.min(gmin, g); gmax = Math.max(gmax, g);
                        if (g < u.sz() * 0.20f) tight++;
                    }
                }
            }
        }
        System.out.println("SPACING tight lines (gap < 0.20 em): " + tight + " of " + lines);
        System.out.println("SPACING flush lines: " + (lines - shortLines) + " of " + lines + " (short ones are last lines of a surah: " + shortLines + ")");
        System.out.println("SPACING surahs 1-20, size " + u.sz() + ": gap min " + String.format("%.2f", gmin)
            + " mean " + String.format("%.2f", gsum / gn) + " max " + String.format("%.2f", gmax) + " units"
            + " (em: " + String.format("%.2f", gmin / u.sz()) + "/" + String.format("%.2f", gsum / gn / u.sz())
            + "/" + String.format("%.2f", gmax / u.sz()) + "); line width min " + Math.round(wmin) + " mean "
            + Math.round(wsum / lines) + " max " + Math.round(wmax) + " of 324; lines not right-aligned: " + offRight);
    }

    @Test
    public void worst() throws Exception {
        loadText();
        Ui u = ui();
        for (int s2 = 0; s2 < 20; s2++) {
            u.cur = s2; u.layoutRead();
            for (int q = 0; q < u.lnStart.length; q++) {
                int a = u.lnStart[q], b = u.lnEnd[q];
                for (int k = a + 1; k < b; k++) {
                    if (u.tokNum[k] == 0) {
                        float g = u.tokR[k] - (u.tokR[k - 1] + u.tokW[k - 1]);
                        if (g > u.sz() * 1.0f) {
                            float w = (u.tokR[b - 1] + u.tokW[b - 1]) - u.tokR[a];
                            System.out.println("WORST surah " + (s2+1) + " line " + q + "/" + u.lnStart.length
                                + " tokens " + (b - a) + " gap " + Math.round(g) + " width " + Math.round(w) + " last=" + (q == u.lnStart.length - 1));
                        }
                    }
                }
            }
        }
    }

    @Test
    public void lines() throws Exception {
        loadText();
        Ui u = ui();
        u.cur = 1; u.layoutRead();
        System.out.println("LINES count=" + u.lnStart.length + " W0=" + (Px.VW - 2 * 18f));
        for (int q = 0; q < u.lnStart.length && q < 6; q++) {
            int a = u.lnStart[q], b = u.lnEnd[q];
            float w = (u.tokR[b - 1] + u.tokW[b - 1]) - u.tokR[a];
            System.out.println("LINES " + q + " tokens=" + (b - a) + " width=" + Math.round(w) + " lastGap=" + String.format("%.2f", u.tokR[b-1] - (u.tokR[b-2] + u.tokW[b-2])));
        }
    }

    @Test
    public void sizes() throws Exception {
        loadText();
        Ui u = ui();
        for (int fi = 0; fi < 6; fi++) {
            u.fontIdx = fi;
            float gsum = 0; long gn = 0; float gmax = 0; int lines = 0;
            for (int s2 = 0; s2 < 10; s2++) {
                u.cur = s2; u.layoutRead();
                lines += u.lnStart.length;
                for (int q = 0; q < u.lnStart.length; q++) {
                    int a = u.lnStart[q], b = u.lnEnd[q];
                    for (int k = a + 1; k < b; k++) {
                        if (u.tokNum[k] == 0) {
                            float g = u.tokR[k] - (u.tokR[k - 1] + u.tokW[k - 1]);
                            gsum += g; gn++; gmax = Math.max(gmax, g);
                        }
                    }
                }
            }
            System.out.println("SIZES " + u.sz() + " units (" + Math.round(u.sz() * 3) + " px): mean gap "
                + String.format("%.2f", gsum / gn / u.sz()) + " em, max " + String.format("%.2f", gmax / u.sz())
                + " em, lines in surahs 1-10: " + lines);
        }
    }

    @Test
    public void layoutTime() throws Exception {
        loadText();
        Ui u = ui();
        long t0 = System.nanoTime();
        for (int rep = 0; rep < 5; rep++) { u.cur = 1; u.layoutRead(); }
        System.out.println("TIME layout Al-Baqara: " + Math.round((System.nanoTime() - t0) / 5000000.0) + " ms per layout");
        t0 = System.nanoTime();
        for (int rep = 0; rep < 5; rep++) { u.cur = 113; u.layoutRead(); }
        System.out.println("TIME layout An-Nas: " + Math.round((System.nanoTime() - t0) / 5000000.0) + " ms per layout");
    }

    @Test
    public void measure() throws Exception {
        loadText();
        Ui a = ui();
        swipe(a, 320, 8, 8, 1600);           // fast flick: 320 units in ~64 ms
        float v0 = a.vel;
        float[] g = glide(a, true);
        System.out.println("FLICK  start velocity " + Math.round(v0) + " units/s -> glide " + Math.round(g[1])
                + " units (" + String.format("%.2f", g[1] / (a.maxHome() > 0 ? 1 : 1)) + " units), settles in "
                + String.format("%.2f", g[2]) + " s; surah row height " + Ui.ROW + " units");

        Ui b = ui();
        swipe(b, 90, 6, 30, 1600);           // ordinary drag: 90 units in ~180 ms
        float v1 = b.vel;
        float[] g2 = glide(b, true);
        System.out.println("DRAG   start velocity " + Math.round(v1) + " units/s -> glide " + Math.round(g2[1])
                + " units, settles in " + String.format("%.2f", g2[2]) + " s");

        Ui c = ui();
        swipe(c, 40, 8, 40, 1600);           // slow drag, lifted while still moving slowly
        float v2 = c.vel;
        float[] g3 = glide(c, true);
        System.out.println("SLOW   start velocity " + Math.round(v2) + " units/s -> glide " + Math.round(g3[1])
                + " units, settles in " + String.format("%.2f", g3[2]) + " s");

        Ui d = ui();
        swipe(d, 60, 6, 10, 1600);           // drag, hold still, then lift: no fling
        Thread.sleep(220);
        d.touch(1, 540, 1600 - 60 * Z);
        d.touch(2, 540, 1600 - 60 * Z);
        System.out.println("HOLD   velocity after holding still " + Math.round(d.vel) + " (should be 0)");

        Ui e = ui();
        swipe(e, 200, 6, 8, 1600);           // tap while the list is still flying
        int before = e.screen;
        float flying = e.vel;
        e.touch(0, 540, 900);
        e.touch(2, 540, 900);
        System.out.println("TAP-IN-FLING velocity " + Math.round(flying) + " -> tap stops it (vel " + Math.round(e.vel)
                + "), screen still " + e.screen + " (was " + before + ", HOME=0)");

        Ui g0 = ui();                         // a plain tap on a row still opens the surah
        g0.touch(0, 540, 420 * Z);
        g0.touch(2, 540, 420 * Z);
        System.out.println("TAP    plain tap on the third row -> screen " + g0.screen + " (READ=1), surah index " + g0.cur + " (Al-Imran=2)");

        Ui f = ui();                          // fling the reader text too
        f.openSurah(1, 1);
        for (int i = 0; i < 40; i++) f.update(1f / 60f);
        System.out.println("DBG screen=" + f.screen + " zoom=" + f.g.zoom + " VH=" + Px.VH + " maxRead=" + Math.round(f.maxRead()) + " readScroll=" + f.readScroll);
        swipe(f, 320, 8, 8, 1600);
        System.out.println("DBG after swipe readScroll=" + f.readScroll + " vel=" + f.vel);
        float[] g4 = glide(f, false);
        System.out.println("READER flick -> glide " + Math.round(g4[1]) + " units, settles in "
                + String.format("%.2f", g4[2]) + " s");
    }
}
