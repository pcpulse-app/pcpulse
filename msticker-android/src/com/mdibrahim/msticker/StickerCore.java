package com.mdibrahim.msticker;

/*
 * Turns any photo into a WhatsApp-ready sticker: 512x512, transparent, with an
 * optional white sticker border. Pure int[] maths so it can be run and looked at
 * on a desktop JVM before it goes into the app.
 */
public final class StickerCore {

    /** Fit the whole image inside the canvas, transparent padding around it. */
    public static final int MODE_FIT = 0;
    /** Fill the canvas by cropping the long side. */
    public static final int MODE_FILL = 1;

    /**
     * @param src   ARGB pixels of the source image
     * @param size  square canvas size in pixels (WhatsApp wants 512)
     * @param mode  MODE_FIT or MODE_FILL
     * @param marginPx space kept around the artwork for the border, 0 for none
     */
    public static int[] square(int[] src, int w, int h, int size, int mode, int marginPx) {
        int[] out = new int[size * size];
        int inner = Math.max(1, size - marginPx * 2);
        double scale = mode == MODE_FILL
                ? Math.max(inner / (double) w, inner / (double) h)
                : Math.min(inner / (double) w, inner / (double) h);
        int dw = Math.max(1, (int) Math.round(w * scale));
        int dh = Math.max(1, (int) Math.round(h * scale));
        int offX = (size - dw) / 2;
        int offY = (size - dh) / 2;

        for (int y = 0; y < dh; y++) {
            int ty = y + offY;
            if (ty < 0 || ty >= size) continue;
            double sy = (y + 0.5) / scale - 0.5;
            for (int x = 0; x < dw; x++) {
                int tx = x + offX;
                if (tx < 0 || tx >= size) continue;
                double sx = (x + 0.5) / scale - 0.5;
                out[ty * size + tx] = sample(src, w, h, sx, sy);
            }
        }
        return out;
    }

    static int sample(int[] src, int w, int h, double sx, double sy) {
        if (sx < 0) sx = 0;
        if (sy < 0) sy = 0;
        if (sx > w - 1) sx = w - 1;
        if (sy > h - 1) sy = h - 1;
        int x0 = (int) Math.floor(sx), y0 = (int) Math.floor(sy);
        int x1 = Math.min(w - 1, x0 + 1), y1 = Math.min(h - 1, y0 + 1);
        double fx = sx - x0, fy = sy - y0;
        int p00 = src[y0 * w + x0], p01 = src[y0 * w + x1], p10 = src[y1 * w + x0], p11 = src[y1 * w + x1];
        int a = mix(mix((p00 >>> 24), (p01 >>> 24), fx), mix((p10 >>> 24), (p11 >>> 24), fx), fy);
        int r = mix(mix((p00 >> 16) & 0xff, (p01 >> 16) & 0xff, fx), mix((p10 >> 16) & 0xff, (p11 >> 16) & 0xff, fx), fy);
        int g = mix(mix((p00 >> 8) & 0xff, (p01 >> 8) & 0xff, fx), mix((p10 >> 8) & 0xff, (p11 >> 8) & 0xff, fx), fy);
        int b = mix(mix(p00 & 0xff, p01 & 0xff, fx), mix(p10 & 0xff, p11 & 0xff, fx), fy);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static int mix(int a, int b, double t) { return (int) Math.round(a + (b - a) * t); }

    /**
     * Draws a white border around the artwork by growing its silhouette.
     * The sticker is first shrunk so the border fits inside the canvas.
     */
    public static int[] withBorder(int[] sticker, int size, int borderPx, int color) {
        if (borderPx <= 0) return sticker;
        int[] shrunk = resize(sticker, size, size, size - borderPx * 2);
        int[] canvas = new int[size * size];
        int off = borderPx;
        for (int y = 0; y < size - borderPx * 2; y++) {
            System.arraycopy(shrunk, y * (size - borderPx * 2), canvas, (y + off) * size + off, size - borderPx * 2);
        }
        // silhouette = anything with alpha
        boolean[] mask = new boolean[size * size];
        for (int i = 0; i < mask.length; i++) mask[i] = ((canvas[i] >>> 24) > 8);
        boolean[] grown = grow(mask, size, borderPx);
        int[] out = canvas.clone();
        int cr = (color >> 16) & 0xff, cg = (color >> 8) & 0xff, cb = color & 0xff;
        for (int i = 0; i < out.length; i++) {
            if (grown[i] && !mask[i]) out[i] = (255 << 24) | (cr << 16) | (cg << 8) | cb;
        }
        // soften the border edge a touch so it does not look jagged
        return softenEdges(out, size, mask);
    }

    static boolean[] grow(boolean[] mask, int size, int r) {
        boolean[] out = new boolean[mask.length];
        // two separable passes: horizontal then vertical
        boolean[] tmp = new boolean[mask.length];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean any = false;
                for (int d = -r; d <= r && !any; d++) {
                    int xx = x + d;
                    if (xx >= 0 && xx < size && mask[y * size + xx]) any = true;
                }
                tmp[y * size + x] = any;
            }
        }
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean any = false;
                for (int d = -r; d <= r && !any; d++) {
                    int yy = y + d;
                    if (yy >= 0 && yy < size && tmp[yy * size + x]) any = true;
                }
                out[y * size + x] = any;
            }
        }
        return out;
    }

    static int[] softenEdges(int[] img, int size, boolean[] original) {
        int[] out = img.clone();
        for (int y = 1; y < size - 1; y++) {
            for (int x = 1; x < size - 1; x++) {
                int i = y * size + x;
                if (original[i]) continue;
                if (((img[i] >>> 24) == 0)) continue;
                int neighbours = 0;
                for (int dy = -1; dy <= 1; dy++)
                    for (int dx = -1; dx <= 1; dx++)
                        if (original[(y + dy) * size + (x + dx)]) neighbours++;
                if (neighbours > 0) {
                    int a = 255 - neighbours * 40;
                    if (a < 40) a = 40;
                    out[i] = (a << 24) | (img[i] & 0x00ffffff);
                }
            }
        }
        return out;
    }

    static int[] resize(int[] src, int sw, int sh, int target) {
        int[] out = new int[target * target];
        double scale = Math.min(target / (double) sw, target / (double) sh);
        int dw = Math.max(1, (int) Math.round(sw * scale));
        int dh = Math.max(1, (int) Math.round(sh * scale));
        int offX = (target - dw) / 2, offY = (target - dh) / 2;
        for (int y = 0; y < dh; y++) {
            for (int x = 0; x < dw; x++) {
                double sx = (x + 0.5) / scale - 0.5;
                double sy = (y + 0.5) / scale - 0.5;
                out[(y + offY) * target + (x + offX)] = sample(src, sw, sh, sx, sy);
            }
        }
        return out;
    }
}
