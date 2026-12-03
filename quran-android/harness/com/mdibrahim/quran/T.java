package com.mdibrahim.quran;

import android.graphics.Typeface;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** desktop checks: layout keeps every word and every ayah marker; integrity check detects tampering */
public class T {
    static Ui ui() throws Exception {
        Ui u = new Ui(new Ui.Store() { public int getInt(String k, int d) { return d; } public void putInt(String k, int v) { } },
                      new Ui.Host() { public void vibrate(int ms) { } public void openUrl(String x) { } });
        u.setFonts(new Typeface(FontLoader.load("sans_ar.ttf")), new Typeface(FontLoader.load("sans_ar_bold.ttf")), new Typeface(FontLoader.load("kufi.ttf")), new Typeface(FontLoader.load("kufi_reg.ttf")), new Typeface(FontLoader.load("amiri_bold.ttf")), new Typeface(FontLoader.load("AmiriQuran.ttf")));
        u.restore(); u.resize(1080, 2400); u.setInsets(96, 72);
        u.g.zoom = 3f;
        return u;
    }
    public static void main(String[] a) throws Exception {
        byte[] orig = Files.readAllBytes(Paths.get("/home/sandbox/build/quran/assets/quran.txt"));
        Quran.load(new ByteArrayInputStream(orig));
        Quran.Report r = Quran.check();
        System.out.println("original: total=" + r.total + " surahsOk=" + r.surahsOk + " boundary=" + r.boundaryOk + " sha=" + r.shaOk + " allOk=" + r.allOk());
        Ui u = ui();
        int bad = 0;
        for (int fi : new int[]{0, 2, 5}) {
            u.fontIdx = fi;
            for (int s = 0; s < 114; s++) {
                u.cur = s; u.layoutRead();
                StringBuilder got = new StringBuilder(), want = new StringBuilder();
                int markers = 0, seq = 0; boolean order = true;
                for (int k = 0; k < u.tokText.size(); k++) {
                    if (u.tokNum[k] > 0) { markers++; if (u.tokNum[k] != ++seq) order = false; }
                    else { if (got.length() > 0) got.append(' '); got.append(u.tokText.get(k)); }
                }
                for (String t : Quran.ayah[s]) { if (want.length() > 0) want.append(' '); want.append(t); }
                if (!got.toString().equals(want.toString()) || markers != Meta.COUNTS[s] || !order) { bad++; System.out.println("LAYOUT MISMATCH surah " + (s + 1) + " font " + fi); }
            }
        }
        System.out.println("layout check (114 surahs x 3 sizes): mismatches=" + bad);
        // tamper 1: change one letter
        String txt = new String(orig, "UTF-8");
        int idx = txt.indexOf("ٱلْحَمْدُ");
        byte[] t1 = (txt.substring(0, idx) + "ٱلْحَمْدَ" + txt.substring(idx + 9)).getBytes("UTF-8");
        Quran.load(new ByteArrayInputStream(t1)); r = Quran.check();
        System.out.println("one diacritic changed: sha=" + r.shaOk + " allOk=" + r.allOk());
        // tamper 2: drop one ayah line
        List<String> lines = new ArrayList<String>(Arrays.asList(txt.split("\n")));
        for (int i = 0; i < lines.size(); i++) if (!lines.get(i).startsWith("#") && lines.get(i).startsWith("مَٰلِكِ")) { lines.remove(i); break; }
        Quran.load(new ByteArrayInputStream(String.join("\n", lines).getBytes("UTF-8"))); r = Quran.check();
        System.out.println("one ayah removed: total=" + r.total + " totalOk=" + r.totalOk + " boundary=" + r.boundaryOk + " allOk=" + r.allOk());
    }
}
