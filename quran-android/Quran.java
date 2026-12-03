package com.mdibrahim.quran;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.ArrayList;

/** The text: loaded verbatim from assets/quran.txt (Tanzil Project, Uthmani, Hafs). Nothing is edited. */
final class Quran {
    static String[][] ayah = new String[114][0];   // ayah[surah][n], surah 0-based
    static boolean[] basm = new boolean[114];       // Tanzil puts the basmala in front of ayah 1; it is split off for display
    static String sha = "";
    static int lineCount = 0;
    static boolean loaded = false;
    static int rawStart[] = new int[114];            // start index of each surah in the raw line list
    static ArrayList<String> raw = new ArrayList<String>();

    static void load(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int r;
        while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
        byte[] bytes = bos.toByteArray();
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(bytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b & 0xff));
        sha = sb.toString();
        String text = new String(bytes, "UTF-8");
        raw.clear();
        for (String l : text.split("\n")) {
            if (l.endsWith("\r")) l = l.substring(0, l.length() - 1);
            if (l.isEmpty() || l.startsWith("#")) continue;
            raw.add(l);
        }
        lineCount = raw.size();
        int i = 0;
        for (int s = 0; s < 114; s++) {
            int n = Meta.COUNTS[s];
            rawStart[s] = i;
            String[] a = new String[n];
            for (int k = 0; k < n; k++) a[k] = i + k < lineCount ? raw.get(i + k) : "";
            i += n;
            ayah[s] = a;
        }
        for (int s = 1; s < 114; s++) {
            if (s == 8 || ayah[s].length == 0) continue;
            String[] w = ayah[s][0].split(" ", 5);
            if (w.length >= 5 && skel(w[0] + w[1] + w[2] + w[3]).equals(skel(ayah[0][0].split(" ", 5)[0] + ayah[0][0].split(" ", 5)[1] + ayah[0][0].split(" ", 5)[2] + ayah[0][0].split(" ", 5)[3]))) {
                basm[s] = true;
                ayah[s][0] = w[4];
            }
        }
        loaded = true;
    }

    /** letters only: drops marks, tatweel, unifies alef wasla */
    static String skel(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 0x0610 && c <= 0x061A) || (c >= 0x064B && c <= 0x065F) || c == 0x0670 || (c >= 0x06D6 && c <= 0x06ED) || c == 0x0640 || c == ' ') continue;
            if (c == 0x0671) c = 0x0627;
            b.append(c);
        }
        return b.toString();
    }

    static String basmala() { return ayah[0].length > 0 ? ayah[0][0] : ""; }

    static final class Report {
        int total, surahs, surahsOk, boundaryOk;
        boolean shaOk, totalOk;
        boolean allOk() { return shaOk && totalOk && surahs == 114 && surahsOk == 114 && boundaryOk == 114; }
    }

    /** integrity: file hash, 6236 ayahs, 114 surahs with Tanzil's ayah counts, and every surah really starts where it should */
    static Report check() {
        Report r = new Report();
        r.total = lineCount;
        r.totalOk = lineCount == Meta.TOTAL;
        r.shaOk = sha.equals(Meta.TEXT_SHA256);
        String bs = skel(basmala());
        // independent partition proof: in the raw file the lines that BEGIN with the basmala must be exactly
        // the first lines of surahs 2..8 and 10..114 (and line 0 = surah 1), so the per-surah counts cut the file at the real surah starts
        int starts = 0, startsAtBoundary = 0;
        boolean[] isStart = new boolean[Math.max(lineCount, 1)];
        for (int s = 0; s < 114; s++) if (rawStart[s] < lineCount) isStart[rawStart[s]] = true;
        for (int i = 0; i < lineCount; i++) {
            String[] w = raw.get(i).split(" ", 5);
            boolean b = w.length >= 4 && skel(w[0] + w[1] + w[2] + w[3]).equals(bs);
            if (b) { starts++; if (isStart[i] && i != rawStart[8]) startsAtBoundary++; }
        }
        boolean partition = starts == 113 && startsAtBoundary == 113 && rawStart[8] < lineCount && !raw.get(rawStart[8]).startsWith("\u0628\u0650\u0633\u0652\u0645\u0650");
        int sum = 0;
        for (int s = 0; s < 114; s++) {
            r.surahs++;
            boolean cnt = ayah[s].length == Meta.COUNTS[s];
            if (cnt) r.surahsOk++;
            sum += ayah[s].length;
            boolean first = s == 0 ? ayah[0].length == 7 : (s == 8 ? !basm[8] : basm[s]);
            boolean content = true;
            for (int k = 0; k < ayah[s].length && content; k++) {
                int ri = rawStart[s] + k;
                if (ri >= lineCount) { content = false; break; }
                String line = raw.get(ri);
                content = (k == 0 && basm[s]) ? line.endsWith(ayah[s][0]) : line.equals(ayah[s][k]);
            }
            if (first && content && partition) r.boundaryOk++;
        }
        if (sum != Meta.TOTAL) r.totalOk = false;
        return r;
    }
}
