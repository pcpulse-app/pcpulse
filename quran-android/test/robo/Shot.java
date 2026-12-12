package com.mdibrahim.quran;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Renders the real Ui code on the real Android graphics stack (Skia + HarfBuzz) to PNG files. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Shot {

    static final int W = 1080, H = 2400;

    static final String DIR = "/home/sandbox/build/quran/assets/";

    static byte[] asset(String name) throws Exception {
        InputStream in = new java.io.FileInputStream(DIR + name);
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[65536];
        int r;
        while ((r = in.read(b)) != -1) bos.write(b, 0, r);
        in.close();
        return bos.toByteArray();
    }

    static Typeface face(String name) {
        return Typeface.createFromFile(new File(DIR + name));
    }

    static Ui ui(boolean dark) throws Exception { return ui(dark, -1, 0); }

    static Ui ui(boolean dark, int rs, int ra) throws Exception {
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
        if (rs >= 0) { db.put("rs", rs); db.put("ra", ra); }
        u.restore();
        u.setDark(dark);
        u.resize(W, H);
        u.setInsets(96, 72);
        return u;
    }

    static void settle(Ui u) { for (int i = 0; i < 40; i++) u.update(1f / 60f); }

    static void shot(Ui u, String name) throws Exception {
        settle(u);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        synchronized (u) { u.render(c); }
        File f = new File("/tmp/shots/" + name + ".png");
        f.getParentFile().mkdirs();
        FileOutputStream out = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("wrote " + f + " " + f.length());
    }

    @Test
    public void render() throws Exception {
        Quran.load(new ByteArrayInputStream(asset("quran.txt")));
        Quran.Report rep = Quran.check();
        System.out.println("INTEGRITY total=" + rep.total + " surahs=" + rep.surahs + " surahsOk=" + rep.surahsOk
                + " boundary=" + rep.boundaryOk + " sha=" + rep.shaOk + " allOk=" + rep.allOk());

        Ui light = ui(false);
        shot(light, "home-light");
        light.openSurah(1, 1);
        shot(light, "read-baqara-light");
        light.openSurah(17, 1);
        shot(light, "read-kahf-light");
        light.openSurah(0, 1);
        shot(light, "read-fatiha-light");
        light.setDark(true);
        shot(light, "read-fatiha-dark");
        light.openSurah(1, 1);
        shot(light, "read-baqara-dark");

        Ui dark = ui(true);
        shot(dark, "home-dark");
        dark.openSurah(17, 1);
        shot(dark, "read-kahf-dark");
        dark.runCheck();
        dark.go(Ui.CHECK, 1);
        shot(dark, "check-dark");

        // theme switch: tap the pill on home and the button in the reader
        Ui th = ui(false, 1, 5);
        shot(th, "home-resume-light");
        boolean before = th.isDark();
        th.touch(0, 320 * 3, 60 * 3);
        th.touch(2, 320 * 3, 60 * 3);
        System.out.println("TAP home pill: dark " + before + " -> " + th.isDark());
        shot(th, "home-resume-dark");
        th.openSurah(17, 1);
        settle(th);
        boolean b2 = th.isDark();
        th.touch(0, 270 * 3, 59 * 3);
        th.touch(2, 270 * 3, 59 * 3);
        System.out.println("TAP reader button: dark " + b2 + " -> " + th.isDark());
        shot(th, "read-kahf-light");

        Ui jz = ui(true, -1, 0);
        jz.tab = 1;
        shot(jz, "home-juz-dark");

        // layout keeps every word and every ayah marker at three text sizes
        Ui u = ui(false);
        int bad = 0;
        for (int fi : new int[]{0, 2, 5}) {
            u.fontIdx = fi;
            for (int s = 0; s < 114; s++) {
                u.cur = s;
                u.layoutRead();
                StringBuilder got = new StringBuilder(), want = new StringBuilder();
                int markers = 0, seq = 0;
                boolean order = true;
                for (int k = 0; k < u.tokText.size(); k++) {
                    if (u.tokNum[k] > 0) { markers++; if (u.tokNum[k] != ++seq) order = false; }
                    else { if (got.length() > 0) got.append(' '); got.append(u.tokText.get(k)); }
                }
                for (String t : Quran.ayah[s]) { if (want.length() > 0) want.append(' '); want.append(t); }
                if (!got.toString().equals(want.toString()) || markers != Meta.COUNTS[s] || !order) {
                    bad++;
                    System.out.println("LAYOUT MISMATCH surah " + (s + 1) + " size " + fi);
                }
            }
        }
        System.out.println("LAYOUT 114 surahs x 3 sizes: mismatches=" + bad);
    }
}
