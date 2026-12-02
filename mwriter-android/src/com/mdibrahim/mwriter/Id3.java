package com.mdibrahim.mwriter;

import android.content.ContentResolver;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/** Minimal ID3v2 reader/writer for MP3 files: title, artist, lyrics and cover. */
public class Id3 {
    static class Frame { String id; byte[] raw; }

    static class Info {
        int ver;            // 0 = no tag
        int tagEnd;         // number of bytes the old tag occupies at the start of the file
        String title = "", artist = "", lyrics = "";
        byte[] cover;
        String coverMime = "image/jpeg";
        List<Frame> frames = new ArrayList<>();
    }

    static class Edit {
        String title, artist, lyrics;   // null = keep
        int coverMode;                  // 0 keep, 1 replace, 2 remove
        byte[] cover;
        String newName;                 // null = keep file name
    }

    static final Charset L1 = Charset.forName("ISO-8859-1");

    static int syncsafe(byte[] b, int o) { return ((b[o] & 0x7f) << 21) | ((b[o + 1] & 0x7f) << 14) | ((b[o + 2] & 0x7f) << 7) | (b[o + 3] & 0x7f); }
    static int be32(byte[] b, int o) { return ((b[o] & 0xff) << 24) | ((b[o + 1] & 0xff) << 16) | ((b[o + 2] & 0xff) << 8) | (b[o + 3] & 0xff); }

    static int readFully(InputStream in, byte[] buf, int len) throws IOException {
        int n = 0;
        while (n < len) { int r = in.read(buf, n, len - n); if (r < 0) break; n += r; }
        return n;
    }

    /** Reads only the tag at the start of the file. */
    static Info readTag(ContentResolver cr, Uri u) throws IOException {
        InputStream in = cr.openInputStream(u);
        if (in == null) throw new IOException("Cannot open file");
        try {
            byte[] h = new byte[10];
            if (readFully(in, h, 10) < 10 || h[0] != 'I' || h[1] != 'D' || h[2] != '3') return new Info();
            int ver = h[3] & 0xff;
            int size = syncsafe(h, 6);
            if (size < 0 || size > 60 * 1024 * 1024) return new Info();
            byte[] all = new byte[10 + size];
            System.arraycopy(h, 0, all, 0, 10);
            byte[] body = new byte[size];
            int n = readFully(in, body, size);
            System.arraycopy(body, 0, all, 10, n);
            return parseTag(all, ver, size);
        } finally { try { in.close(); } catch (IOException ignored) {} }
    }

    static Info parseTag(byte[] d, int ver, int size) {
        Info info = new Info();
        info.ver = ver;
        int flags = d[5] & 0xff;
        boolean footer = ver == 4 && (flags & 0x10) != 0;
        info.tagEnd = 10 + size + (footer ? 10 : 0);
        int end = 10 + size;
        int pos = 10;
        if (ver != 2 && ver != 3 && ver != 4) { return info; }
        if ((flags & 0x40) != 0 && ver >= 3 && d.length >= 14) {
            if (ver == 3) pos = 10 + 4 + be32(d, 10); else pos = 10 + syncsafe(d, 10);
        }
        int hdr = ver == 2 ? 6 : 10;
        boolean best = false;
        while (pos + hdr <= end) {
            if (d[pos] == 0) break;
            String id; int fsz; int fflags1 = 0, fflags2 = 0;
            if (ver == 2) {
                id = new String(d, pos, 3, L1);
                fsz = ((d[pos + 3] & 0xff) << 16) | ((d[pos + 4] & 0xff) << 8) | (d[pos + 5] & 0xff);
            } else {
                id = new String(d, pos, 4, L1);
                fsz = ver == 4 ? syncsafe(d, pos + 4) : be32(d, pos + 4);
                fflags1 = d[pos + 8] & 0xff; fflags2 = d[pos + 9] & 0xff;
            }
            if (fsz < 0 || pos + hdr + fsz > end) break;
            int bo = pos + hdr, bl = fsz;
            if (ver == 4 && (fflags2 & 0x01) != 0 && bl > 4) { bo += 4; bl -= 4; }
            if (ver != 2) {
                Frame f = new Frame();
                f.id = id;
                f.raw = new byte[hdr + fsz];
                System.arraycopy(d, pos, f.raw, 0, hdr + fsz);
                info.frames.add(f);
            }
            try {
                if (id.equals("TIT2") || id.equals("TT2")) info.title = decodeText(d, bo, bl);
                else if (id.equals("TPE1") || id.equals("TP1")) info.artist = decodeText(d, bo, bl);
                else if (id.equals("USLT") || id.equals("ULT")) { if (info.lyrics.isEmpty()) info.lyrics = decodeLyrics(d, bo, bl); }
                else if (id.equals("APIC") || id.equals("PIC")) {
                    int[] r = decodePic(d, bo, bl, ver == 2);
                    if (r != null) {
                        boolean isFront = r[2] == 3;
                        if (info.cover == null || (isFront && !best)) {
                            info.cover = new byte[r[1]];
                            System.arraycopy(d, r[0], info.cover, 0, r[1]);
                            info.coverMime = r[3] == 1 ? "image/png" : "image/jpeg";
                            best = isFront;
                        }
                    }
                }
            } catch (Exception ignored) {}
            pos += hdr + fsz;
        }
        return info;
    }

    static Charset cs(int enc) {
        switch (enc) {
            case 1: return Charset.forName("UTF-16");
            case 2: return Charset.forName("UTF-16BE");
            case 3: return Charset.forName("UTF-8");
            default: return L1;
        }
    }

    static String cleanEnd(String s) {
        int i = s.indexOf('\0');
        if (i >= 0) s = s.substring(0, i);
        return s.replace("\uFEFF", "");
    }

    static String decodeText(byte[] d, int o, int l) {
        if (l < 1) return "";
        int enc = d[o] & 0xff;
        return cleanEnd(new String(d, o + 1, l - 1, cs(enc))).trim();
    }

    static int termLen(int enc) { return (enc == 1 || enc == 2) ? 2 : 1; }

    /** Finds the end of a null-terminated string starting at p (inclusive of terminator). Returns index after terminator. */
    static int skipTerm(byte[] d, int p, int end, int enc) {
        if (termLen(enc) == 2) {
            while (p + 1 < end) { if (d[p] == 0 && d[p + 1] == 0) return p + 2; p += 2; }
            return end;
        }
        while (p < end) { if (d[p] == 0) return p + 1; p++; }
        return end;
    }

    static String decodeLyrics(byte[] d, int o, int l) {
        if (l < 5) return "";
        int enc = d[o] & 0xff;
        int p = o + 4;
        int end = o + l;
        p = skipTerm(d, p, end, enc);
        String s = new String(d, p, Math.max(0, end - p), cs(enc));
        return s.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r', '\n').replaceAll("\0+$", "");
    }

    /** returns {dataOffset, dataLength, pictureType, isPng} */
    static int[] decodePic(byte[] d, int o, int l, boolean v22) {
        if (l < 6) return null;
        int enc = d[o] & 0xff;
        int p = o + 1, end = o + l;
        boolean png;
        if (v22) { png = new String(d, p, 3, L1).equalsIgnoreCase("PNG"); p += 3; }
        else {
            int q = p;
            while (q < end && d[q] != 0) q++;
            String mime = new String(d, p, q - p, L1).toLowerCase();
            png = mime.contains("png");
            p = q + 1;
        }
        if (p >= end) return null;
        int type = d[p] & 0xff;
        p++;
        p = skipTerm(d, p, end, enc);
        if (p >= end) return null;
        return new int[]{p, end - p, type, png ? 1 : 0};
    }

    // ---------------- writing ----------------

    static byte[] utf16(String s) {
        byte[] t = s.getBytes(Charset.forName("UTF-16LE"));
        byte[] r = new byte[t.length + 2];
        r[0] = (byte) 0xff; r[1] = (byte) 0xfe;
        System.arraycopy(t, 0, r, 2, t.length);
        return r;
    }

    static byte[] frame(String id, byte[] body, int ver) {
        byte[] f = new byte[10 + body.length];
        for (int i = 0; i < 4; i++) f[i] = (byte) id.charAt(i);
        int n = body.length;
        if (ver == 4) { f[4] = (byte) ((n >> 21) & 0x7f); f[5] = (byte) ((n >> 14) & 0x7f); f[6] = (byte) ((n >> 7) & 0x7f); f[7] = (byte) (n & 0x7f); }
        else { f[4] = (byte) (n >> 24); f[5] = (byte) (n >> 16); f[6] = (byte) (n >> 8); f[7] = (byte) n; }
        System.arraycopy(body, 0, f, 10, n);
        return f;
    }

    static byte[] textFrame(String id, String text, int ver) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(1);
        b.write(utf16(text));
        return frame(id, b.toByteArray(), ver);
    }

    static byte[] lyricsFrame(String text, int ver) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(1);
        b.write("eng".getBytes(L1));
        b.write(new byte[]{(byte) 0xff, (byte) 0xfe, 0, 0});
        b.write(utf16(text));
        return frame("USLT", b.toByteArray(), ver);
    }

    static byte[] coverFrame(byte[] img, String mime, int ver) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(0);
        b.write(mime.getBytes(L1));
        b.write(0);
        b.write(3);
        b.write(0);
        b.write(img);
        return frame("APIC", b.toByteArray(), ver);
    }

    static void write(ContentResolver cr, Uri u, File cacheDir, Edit e) throws IOException {
        Info info = readTag(cr, u);
        int ver = (info.ver == 3 || info.ver == 4) ? info.ver : 3;
        boolean sameVer = info.ver == ver;

        // 1. copy the audio part to a temp file first, so a failure cannot damage the song
        File tmp = new File(cacheDir, "audio.tmp");
        InputStream in = cr.openInputStream(u);
        if (in == null) throw new IOException("Cannot open file");
        long skip = info.ver == 0 ? 0 : info.tagEnd;
        try {
            long left = skip;
            byte[] buf = new byte[65536];
            while (left > 0) {
                long s = in.skip(left);
                if (s <= 0) { int r = in.read(buf, 0, (int) Math.min(buf.length, left)); if (r < 0) throw new IOException("File ended early"); s = r; }
                left -= s;
            }
            FileOutputStream fo = new FileOutputStream(tmp);
            try {
                int r;
                while ((r = in.read(buf)) != -1) fo.write(buf, 0, r);
            } finally { fo.close(); }
        } finally { try { in.close(); } catch (IOException ignored) {} }

        // 2. build new tag
        String title = e.title != null ? e.title : info.title;
        String artist = e.artist != null ? e.artist : info.artist;
        String lyrics = e.lyrics != null ? e.lyrics : info.lyrics;
        ByteArrayOutputStream fr = new ByteArrayOutputStream();
        if (sameVer) {
            for (Frame f : info.frames) {
                String id = f.id;
                if (id.equals("TIT2") || id.equals("TPE1") || id.equals("USLT")) continue;
                if (id.equals("APIC") && e.coverMode != 0) continue;
                fr.write(f.raw);
            }
        }
        if (!title.isEmpty()) fr.write(textFrame("TIT2", title, ver));
        if (!artist.isEmpty()) fr.write(textFrame("TPE1", artist, ver));
        if (!lyrics.isEmpty()) fr.write(lyricsFrame(lyrics, ver));
        if (e.coverMode == 1 && e.cover != null) fr.write(coverFrame(e.cover, "image/jpeg", ver));
        else if (e.coverMode == 0 && !sameVer && info.cover != null) fr.write(coverFrame(info.cover, info.coverMime, ver));
        byte[] frames = fr.toByteArray();
        byte[] head = new byte[10];
        head[0] = 'I'; head[1] = 'D'; head[2] = '3'; head[3] = (byte) ver; head[4] = 0; head[5] = 0;
        int n = frames.length;
        head[6] = (byte) ((n >> 21) & 0x7f); head[7] = (byte) ((n >> 14) & 0x7f); head[8] = (byte) ((n >> 7) & 0x7f); head[9] = (byte) (n & 0x7f);

        // 3. write tag + audio back
        OutputStream out = cr.openOutputStream(u, "wt");
        if (out == null) throw new IOException("Cannot write file");
        try {
            out.write(head);
            out.write(frames);
            FileInputStream fi = new FileInputStream(tmp);
            try {
                byte[] buf = new byte[65536];
                int r;
                while ((r = fi.read(buf)) != -1) out.write(buf, 0, r);
            } finally { fi.close(); }
            out.flush();
        } finally { out.close(); tmp.delete(); }
    }
}
