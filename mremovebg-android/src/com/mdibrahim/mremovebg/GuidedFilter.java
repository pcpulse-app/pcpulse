package com.mdibrahim.mremovebg;

/**
 * Edge-aware alpha refinement (He et al. guided filter), plain Java so it can be
 * checked on the desktop as well as on the phone. guide and p are row-major
 * w*h arrays; guide holds 3 interleaved channels (rgb, 0..1).
 */
public class GuidedFilter {

    /** Box mean with a (2r+1)^2 window, using a reused integral image. */
    private static void boxMean(float[] src, float[] dst, double[] ii, int w, int h, int r) {
        int W = w + 1;
        java.util.Arrays.fill(ii, 0.0);
        for (int y = 0; y < h; y++) {
            double rowSum = 0.0;
            int srcRow = y * w;
            int iiRow = (y + 1) * W;
            int prevRow = y * W;
            for (int x = 0; x < w; x++) {
                rowSum += src[srcRow + x];
                ii[iiRow + x + 1] = ii[prevRow + x + 1] + rowSum;
            }
        }
        for (int y = 0; y < h; y++) {
            int y0 = Math.max(0, y - r);
            int y1 = Math.min(h, y + r + 1);
            int row0 = y0 * W;
            int row1 = y1 * W;
            int outRow = y * w;
            for (int x = 0; x < w; x++) {
                int x0 = Math.max(0, x - r);
                int x1 = Math.min(w, x + r + 1);
                double s = ii[row1 + x1] - ii[row0 + x1] - ii[row1 + x0] + ii[row0 + x0];
                double n = (double) (y1 - y0) * (x1 - x0);
                dst[outRow + x] = (float) (s / n);
            }
        }
    }

    private static float smoothstep(float x, float lo, float hi) {
        float t = (x - lo) / (hi - lo);
        if (t < 0) t = 0;
        if (t > 1) t = 1;
        return t * t * (3 - 2 * t);
    }

    /**
     * @param guide  w*h*3 rgb in 0..1
     * @param mask   w*h alpha in 0..1
     * @return refined alpha in 0..1
     */
    public static float[] refine(float[] guide, float[] mask, int w, int h, int r, float eps) {
        int n = w * h;
        float[] out = new float[n];
        double[] ii = new double[(w + 1) * (h + 1)];

        float[] meanI0 = new float[n], meanI1 = new float[n], meanI2 = new float[n];
        float[] meanP = new float[n];
        float[] corrIp0 = new float[n], corrIp1 = new float[n], corrIp2 = new float[n];
        float[] corrIi0 = new float[n], corrIi1 = new float[n], corrIi2 = new float[n];
        float[] tmp = new float[n];

        for (int c = 0; c < 3; c++) {
            for (int i = 0; i < n; i++) tmp[i] = guide[i * 3 + c];
            float[] dst = c == 0 ? meanI0 : c == 1 ? meanI1 : meanI2;
            boxMean(tmp, dst, ii, w, h, r);
        }
        boxMean(mask, meanP, ii, w, h, r);

        for (int c = 0; c < 3; c++) {
            float[] dstIp = c == 0 ? corrIp0 : c == 1 ? corrIp1 : corrIp2;
            float[] dstIi = c == 0 ? corrIi0 : c == 1 ? corrIi1 : corrIi2;
            for (int i = 0; i < n; i++) {
                float ic = guide[i * 3 + c];
                tmp[i] = ic * mask[i];
            }
            boxMean(tmp, dstIp, ii, w, h, r);
            for (int i = 0; i < n; i++) {
                float ic = guide[i * 3 + c];
                tmp[i] = ic * ic;
            }
            boxMean(tmp, dstIi, ii, w, h, r);
        }

        float[] a0 = new float[n], a1 = new float[n], a2 = new float[n], b = new float[n];
        for (int i = 0; i < n; i++) {
            float m0 = meanI0[i], m1 = meanI1[i], m2 = meanI2[i];
            float mp = meanP[i];
            float v0 = corrIi0[i] - m0 * m0;
            float v1 = corrIi1[i] - m1 * m1;
            float v2 = corrIi2[i] - m2 * m2;
            float c0 = corrIp0[i] - m0 * mp;
            float c1 = corrIp1[i] - m1 * mp;
            float c2 = corrIp2[i] - m2 * mp;
            a0[i] = c0 / (v0 + eps);
            a1[i] = c1 / (v1 + eps);
            a2[i] = c2 / (v2 + eps);
            b[i] = mp - (a0[i] * m0 + a1[i] * m1 + a2[i] * m2);
        }

        float[] ma0 = new float[n], ma1 = new float[n], ma2 = new float[n], mb = new float[n];
        boxMean(a0, ma0, ii, w, h, r);
        boxMean(a1, ma1, ii, w, h, r);
        boxMean(a2, ma2, ii, w, h, r);
        boxMean(b, mb, ii, w, h, r);

        for (int i = 0; i < n; i++) {
            float q = ma0[i] * guide[i * 3] + ma1[i] * guide[i * 3 + 1] + ma2[i] * guide[i * 3 + 2] + mb[i];
            out[i] = q < 0 ? 0 : (q > 1 ? 1 : q);
        }
        return out;
    }

    /** min-max normalise, then pull the ramp towards 0/1 so soft halos firm up. */
    public static float[] normaliseLevels(float[] raw, float lo, float hi) {
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (float v : raw) {
            if (v < min) min = v;
            if (v > max) max = v;
        }
        float span = max - min;
        if (span <= 1e-8f) span = 1e-8f;
        float[] out = new float[raw.length];
        for (int i = 0; i < raw.length; i++) {
            out[i] = smoothstep((raw[i] - min) / span, lo, hi);
        }
        return out;
    }
}
