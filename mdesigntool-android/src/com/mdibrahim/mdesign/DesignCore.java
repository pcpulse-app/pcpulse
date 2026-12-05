package com.mdibrahim.mdesign;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java readers for Photoshop (.psd) and Illustrator (.ai) files.
 * No android imports, so it runs on a desktop JVM for testing.
 *
 * PSD: reads the merged composite image (raw or RLE packed, 8-bit, RGB/greyscale/CMYK)
 * and falls back to the JPEG thumbnail Photoshop stores in the file's image resources.
 * AI: reports whether the file is PDF-compatible, which is what modern Illustrator writes.
 */
public final class DesignCore {

    private DesignCore() {}

    public static final String MODE_UNSUPPORTED_DEPTH = "Only 8-bit PSD files can be previewed on the phone.";

    public static class Psd {
        public boolean ok;
        public String error;
        public int width, height, channels, depth, colorMode;
        public int compression;
        public int[] argb;          // null when only the thumbnail could be read
        public byte[] thumbnail;    // JPEG bytes from the file, if present
        public int thumbWidth, thumbHeight;
        public boolean fromThumbnail;
        public int bytesTotal;
    }

    public static boolean isPsd(byte[] d) {
        return d != null && d.length > 26 && d[0] == '8' && d[1] == 'B' && d[2] == 'P' && d[3] == 'S';
    }

    public static boolean isPdf(byte[] d) {
        if (d == null) return false;
        int lim = Math.min(d.length - 4, 1024);
        for (int i = 0; i <= lim; i++) {
            if (d[i] == '%' && d[i + 1] == 'P' && d[i + 2] == 'D' && d[i + 3] == 'F') return true;
        }
        return false;
    }

    public static String modeName(int m) {
        switch (m) {
            case 0: return "Bitmap";
            case 1: return "Greyscale";
            case 2: return "Indexed";
            case 3: return "RGB";
            case 4: return "CMYK";
            case 7: return "Multichannel";
            case 8: return "Duotone";
            case 9: return "Lab";
            default: return "Mode " + m;
        }
    }

    public static String compressionName(int c) {
        switch (c) {
            case 0: return "uncompressed";
            case 1: return "RLE";
            case 2: return "ZIP";
            case 3: return "ZIP with prediction";
            default: return "compression " + c;
        }
    }

    /** Decode a PSD. Always fills the header fields when the file is a PSD. */
    public static Psd decodePsd(byte[] d) {
        Psd p = new Psd();
        p.bytesTotal = d == null ? 0 : d.length;
        if (!isPsd(d)) {
            p.error = "This is not a PSD file.";
            return p;
        }
        try {
            int version = u16(d, 4);
            if (version != 1) {
                p.error = "PSB (large document) files are not supported yet.";
                return p;
            }
            p.channels = u16(d, 12);
            p.height = u32(d, 14);
            p.width = u32(d, 18);
            p.depth = u16(d, 22);
            p.colorMode = u16(d, 24);

            int off = 26;
            int colorLen = u32(d, off);
            off += 4 + colorLen;

            int resLen = u32(d, off);
            int resStart = off + 4;
            int resEnd = resStart + resLen;
            readResources(d, resStart, resEnd, p);
            off = resEnd;

            int layerLen = u32(d, off);
            off += 4 + layerLen;

            if (p.depth != 8) {
                p.error = MODE_UNSUPPORTED_DEPTH;
                if (p.thumbnail != null) p.fromThumbnail = true;
                return p;
            }
            if (p.colorMode != 3 && p.colorMode != 1 && p.colorMode != 4) {
                p.error = modeName(p.colorMode) + " PSD files cannot be previewed on the phone.";
                if (p.thumbnail != null) p.fromThumbnail = true;
                return p;
            }
            if (off + 2 > d.length) {
                p.error = "This PSD is cut short.";
                if (p.thumbnail != null) p.fromThumbnail = true;
                return p;
            }
            p.compression = u16(d, off);
            off += 2;

            int planes = p.channels;
            byte[][] ch = new byte[planes][];
            int planeSize = p.width * p.height;

            if (p.compression == 0) {
                for (int c = 0; c < planes; c++) {
                    if (off + planeSize > d.length) throw new IllegalStateException("raw data ends early");
                    ch[c] = slice(d, off, planeSize);
                    off += planeSize;
                }
            } else if (p.compression == 1) {
                int[] counts = new int[planes * p.height];
                int need = planes * p.height * 2;
                if (off + need > d.length) throw new IllegalStateException("row table ends early");
                for (int i = 0; i < counts.length; i++) {
                    counts[i] = u16(d, off + i * 2);
                }
                off += need;
                for (int c = 0; c < planes; c++) {
                    byte[] plane = new byte[planeSize];
                    int row = 0;
                    for (int y = 0; y < p.height; y++) {
                        int n = counts[c * p.height + y];
                        if (off + n > d.length) throw new IllegalStateException("rle row ends early");
                        int got = unpackBits(d, off, n, plane, row, p.width);
                        off += n;
                        row += got;
                    }
                    ch[c] = plane;
                }
            } else {
                p.error = "This PSD uses " + compressionName(p.compression)
                    + " compression, which the phone preview cannot open.";
                if (p.thumbnail != null) p.fromThumbnail = true;
                return p;
            }

            int[] out = new int[planeSize];
            if (p.colorMode == 3) {
                byte[] r = ch[0], g = ch.length > 1 ? ch[1] : ch[0], b = ch.length > 2 ? ch[2] : ch[0];
                byte[] a = ch.length > 3 ? ch[3] : null;
                for (int i = 0; i < planeSize; i++) {
                    int alpha = a == null ? 255 : (a[i] & 0xFF);
                    out[i] = (alpha << 24) | ((r[i] & 0xFF) << 16) | ((g[i] & 0xFF) << 8) | (b[i] & 0xFF);
                }
            } else if (p.colorMode == 1) {
                byte[] g = ch[0];
                byte[] a = ch.length > 1 ? ch[1] : null;
                for (int i = 0; i < planeSize; i++) {
                    int v = g[i] & 0xFF;
                    int alpha = a == null ? 255 : (a[i] & 0xFF);
                    out[i] = (alpha << 24) | (v << 16) | (v << 8) | v;
                }
            } else {
                // PSD stores CMYK inverted (0 = full ink), so the stored byte is already
                // the "255 minus ink" value the subtractive formula needs.
                byte[] c0 = ch[0], c1 = ch[1], c2 = ch[2], c3 = ch[3];
                for (int i = 0; i < planeSize; i++) {
                    int k = c3[i] & 0xFF;
                    int r = ((c0[i] & 0xFF) * k) / 255;
                    int g = ((c1[i] & 0xFF) * k) / 255;
                    int b = ((c2[i] & 0xFF) * k) / 255;
                    out[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
                }
            }
            p.argb = out;
            p.ok = true;
            return p;
        } catch (Exception e) {
            p.error = "Could not read this PSD: " + e.getMessage();
            if (p.thumbnail != null) p.fromThumbnail = true;
            return p;
        }
    }

    /** Walk the image resource blocks and pull out the JPEG thumbnail Photoshop writes (1036/1033). */
    private static void readResources(byte[] d, int start, int end, Psd p) {
        int off = start;
        while (off + 12 <= end && off + 12 <= d.length) {
            if (!(d[off] == '8' && d[off + 1] == 'B' && d[off + 2] == 'I' && d[off + 3] == 'M')) break;
            int id = u16(d, off + 4);
            int nameLen = d[off + 6] & 0xFF;
            int nameTotal = nameLen + 1;
            if (nameTotal % 2 != 0) nameTotal++;
            int sizeOff = off + 6 + nameTotal;
            if (sizeOff + 4 > d.length) break;
            int size = u32(d, sizeOff);
            int dataOff = sizeOff + 4;
            if (size < 0 || dataOff + size > d.length) break;
            if ((id == 1036 || id == 1033) && size > 28 && p.thumbnail == null) {
                int[] t = readThumbHeader(d, dataOff, size);
                if (t != null) {
                    p.thumbnail = slice(d, dataOff + 28, size - 28);
                    p.thumbWidth = t[0];
                    p.thumbHeight = t[1];
                }
            }
            off = dataOff + size + (size % 2);
        }
    }

    /** Thumbnail header: format(4) width(4) height(4) rowBytes(4) total(4) compressed(4) bits(2) planes(2). */
    private static int[] readThumbHeader(byte[] d, int off, int size) {
        if (size < 28) return null;
        int format = u32(d, off);
        int w = u32(d, off + 4);
        int h = u32(d, off + 8);
        if (format != 1 || w <= 0 || h <= 0 || w > 4096 || h > 4096) return null;
        return new int[]{w, h};
    }

    /** PackBits decompression, writing up to rowMax bytes into out at rowStart. */
    static int unpackBits(byte[] src, int off, int len, byte[] out, int rowStart, int rowMax) {
        int i = off;
        int end = off + len;
        int o = rowStart;
        int written = 0;
        while (i < end && written < rowMax) {
            int n = src[i++];
            if (n >= 0) {
                int count = n + 1;
                for (int k = 0; k < count && i < end && written < rowMax; k++) {
                    out[o++] = src[i++];
                    written++;
                }
            } else if (n != -128) {
                int count = 1 - n;
                if (i >= end) break;
                byte v = src[i++];
                for (int k = 0; k < count && written < rowMax; k++) {
                    out[o++] = v;
                    written++;
                }
            }
        }
        while (written < rowMax) {
            out[o++] = 0;
            written++;
        }
        return written;
    }

    private static byte[] slice(byte[] d, int off, int len) {
        byte[] r = new byte[len];
        System.arraycopy(d, off, r, 0, len);
        return r;
    }

    private static int u16(byte[] d, int o) {
        return ((d[o] & 0xFF) << 8) | (d[o + 1] & 0xFF);
    }

    private static int u32(byte[] d, int o) {
        return ((d[o] & 0xFF) << 24) | ((d[o + 1] & 0xFF) << 16) | ((d[o + 2] & 0xFF) << 8) | (d[o + 3] & 0xFF);
    }

    public static String describe(Psd p) {
        List<String> bits = new ArrayList<String>();
        bits.add(p.width + " x " + p.height);
        bits.add(modeName(p.colorMode));
        bits.add(p.depth + "-bit");
        if (p.compression > 0) bits.add(compressionName(p.compression));
        return join(bits, ", ");
    }

    private static String join(List<String> parts, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(parts.get(i));
        }
        return sb.toString();
    }
}
