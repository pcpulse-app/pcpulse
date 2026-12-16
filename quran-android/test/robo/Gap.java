package com.mdibrahim.quran;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.ArrayList;

/** Measures the drawn word gap and how full each line is, over surahs 1-20 at the default text size. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Gap {

    static final String DIR = "/home/sandbox/build/quran/assets/";

    static android.graphics.Typeface face(String n) { return android.graphics.Typeface.createFromFile(new File(DIR + n)); }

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
        u.resize(1080, 2400);
        u.setInsets(96, 72);
        return u;
    }

    @Test
    public void measure() throws Exception {
        byte[] txt = java.nio.file.Files.readAllBytes(new File(DIR + "quran.txt").toPath());
        Quran.load(new ByteArrayInputStream(txt));
        Ui u = ui();
        double sum = 0, mx = 0, mn = 9; int cnt = 0, wide = 0;
        double fillSum = 0; int lines = 0, shortLines = 0;
        for (int s = 0; s < 20; s++) {
            u.cur = s;
            u.layoutRead();
            float em = u.sz();
            float W0 = Px.VW - 2 * Ui.MARGIN;
            for (int q = 0; q < u.lnStart.length; q++) {
                int a = u.lnStart[q], b = u.lnEnd[q];
                float left = 1e9f, right = -1e9f;
                for (int k = a; k < b; k++) {
                    if (u.tokText.get(k).length() == 0) continue;
                    left = Math.min(left, u.tokR[k]);
                    right = Math.max(right, u.tokR[k] + u.tokW[k]);
                }
                if (right < left) continue;
                lines++;
                double fill = (right - left) / W0;
                fillSum += fill;
                if (fill < 0.85) shortLines++;
                for (int k = a; k + 1 < b; k++) {
                    String t1 = u.tokText.get(k), t2 = u.tokText.get(k + 1);
                    if (t1.length() == 0 || t2.length() == 0) continue;
                    if (u.tokNum[k] > 0 || u.tokNum[k + 1] > 0) continue;
                    if (u.markOnly(t1) || u.markOnly(t2)) continue;
                    double g = (u.tokR[k + 1] - (u.tokR[k] + u.tokW[k])) / em;
                    sum += g; cnt++; mn = Math.min(mn, g); mx = Math.max(mx, g);
                    if (g > 0.40) wide++;
                }
            }
        }
        System.out.printf("GAPS n=%d min=%.2fem max=%.2fem mean=%.2fem over0.40em=%d%n", cnt, mn, mx, sum / cnt, wide);
        System.out.printf("LINES n=%d meanFill=%.1f%% linesUnder85=%.1f%%%n", lines, 100 * fillSum / lines, 100.0 * shortLines / lines);
    }
}
