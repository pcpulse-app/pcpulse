package com.mdibrahim.mcpdf;
/*
 * M Cpdf - pure Java document-scan core (no android.* imports so it can be
 * exercised on a desktop JVM against real photos).
 *   detect()  : find the sheet's four corners
 *   warp()    : perspective-correct to a rectangle
 *   enhance() : colour / grey / black-and-white clean-up
 */
public final class CpdfCore {

    public static final class Quad {
        public final float[] x = new float[4];
        public final float[] y = new float[4];
        public Quad() {}
        public Quad(float[] xs, float[] ys) { System.arraycopy(xs,0,x,0,4); System.arraycopy(ys,0,y,0,4); }
        public float[] flat() { return new float[]{x[0],y[0],x[1],y[1],x[2],y[2],x[3],y[3]}; }
        public String toString() {
            StringBuilder sb = new StringBuilder();
            for (int i=0;i<4;i++) sb.append(String.format("(%.1f,%.1f) ", x[i], y[i]));
            return sb.toString().trim();
        }
    }

    // ---------------------------------------------------------------- detect

    /** Returns the sheet corners in original-image pixels, or null if nothing convincing was found. */
    public static boolean scoreDebug = false;
    static int dbgPar=0, dbgOob=0, dbgArea=0, dbgConv=0, dbgAngle=0, dbgPaper=0, dbgOk=0;
    public static String lastMethod = "";
    public static int lastPeaks = 0;
    public static double lastScore = 0;

    public static Quad detect(int[] argb, int w, int h) {
        lastMethod = ""; lastPeaks = 0; lastScore = 0;
        Quad q = detectSheet(argb, w, h);
        if (q != null) { if (lastMethod.isEmpty()) lastMethod = "blob"; return q; }
        lastMethod = "none";
        return null;
    }

    // ------------------------------------------------------------- line based

    /**
     * Hough lines -> four dominant lines -> best convex quad.
     * Robust against glossy highlights and busy backgrounds, which a
     * brightness threshold alone gets wrong.
     */
    public static Quad detectLines(int[] argb, int w, int h) {
        int maxDim = 480;
        int scale = Math.max(1, Math.max(w, h) / maxDim);
        int sw = Math.max(16, w / scale), sh = Math.max(16, h / scale);
        int[] small = boxAverage(argb, w, h, sw, sh, scale);
        int n = sw * sh;
        int[] lum = new int[n];
        int[] sat = new int[n];
        for (int i = 0; i < n; i++) {
            int p = small[i];
            int r = (p >> 16) & 0xff, g = (p >> 8) & 0xff, b = p & 0xff;
            lum[i] = (r * 77 + g * 151 + b * 28) >> 8;
            int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
            sat[i] = mx == 0 ? 0 : (mx - mn) * 255 / mx;
        }
        int[] blur = boxBlur(lum, sw, sh, 1);

        // Sobel magnitude
        int[] mag = new int[n];
        long sum = 0;
        for (int y = 1; y < sh - 1; y++) {
            for (int x = 1; x < sw - 1; x++) {
                int i = y * sw + x;
                int gx = (blur[i - sw + 1] + 2 * blur[i + 1] + blur[i + sw + 1])
                       - (blur[i - sw - 1] + 2 * blur[i - 1] + blur[i + sw - 1]);
                int gy = (blur[i + sw - 1] + 2 * blur[i + sw] + blur[i + sw + 1])
                       - (blur[i - sw - 1] + 2 * blur[i - sw] + blur[i - sw + 1]);
                int m = (int) Math.min(255, Math.sqrt(gx * gx + gy * gy));
                mag[i] = m;
                sum += m;
            }
        }
        int mean = (int) (sum / Math.max(1, (sh - 2) * (sw - 2)));
        int th = Math.max(24, mean * 2);

        dbgPar = dbgOob = dbgArea = dbgConv = dbgAngle = dbgPaper = dbgOk = 0;
        int diag = (int) Math.ceil(Math.sqrt(sw * sw + sh * sh));
        int rhoN = 2 * diag + 1;
        int[][] acc = new int[180][rhoN];
        double[] cosT = new double[180], sinT = new double[180];
        for (int t = 0; t < 180; t++) {
            cosT[t] = Math.cos(Math.toRadians(t));
            sinT[t] = Math.sin(Math.toRadians(t));
        }
        for (int y = 1; y < sh - 1; y++) {
            for (int x = 1; x < sw - 1; x++) {
                if (mag[y * sw + x] < th) continue;
                for (int t = 0; t < 180; t++) {
                    int rho = (int) Math.round(x * cosT[t] + y * sinT[t]) + diag;
                    if (rho >= 0 && rho < rhoN) acc[t][rho]++;
                }
            }
        }

        // peaks with suppression
        int want = 14;
        double[] peakA = new double[want], peakB = new double[want], peakC = new double[want];
        double[] peakAng = new double[want];
        int[] peakV = new int[want];
        int found = 0;
        for (int pass = 0; pass < want; pass++) {
            int bv = 0, bt = -1, br = -1;
            for (int t = 0; t < 180; t++)
                for (int r = 0; r < rhoN; r++)
                    if (acc[t][r] > bv) { bv = acc[t][r]; bt = t; br = r; }
            if (bt < 0 || bv < Math.max(18, sw / 5)) break;
            peakA[found] = cosT[bt]; peakB[found] = sinT[bt]; peakC[found] = br - diag; peakV[found] = bv;
            peakAng[found] = bt;
            found++;
            for (int t = Math.max(0, bt - 3); t <= Math.min(179, bt + 3); t++)
                for (int r = Math.max(0, br - 8); r <= Math.min(rhoN - 1, br + 8); r++) acc[t][r] = 0;
        }
        lastPeaks = found;
        if (scoreDebug) {
            for (int i = 0; i < found; i++)
                System.out.printf("  peak %2d theta=%.0f rho=%.0f votes=%d%n", i, peakAng[i], peakC[i], peakV[i]);
        }
        if (found < 4) return null;

        double bestScore = -1;
        Quad best = null;
        for (int a = 0; a < found; a++)
        for (int b = a + 1; b < found; b++)
        for (int c = b + 1; c < found; c++)
        for (int d = c + 1; d < found; d++) {
            int[] sel = {a, b, c, d};
            final double[] ang = peakAng;
            Integer[] ord = {0, 1, 2, 3};
            java.util.Arrays.sort(ord, (p1, q1) -> Double.compare(ang[sel[p1]], ang[sel[q1]]));
            double[][] lines = new double[4][];
            for (int i = 0; i < 4; i++) {
                int k = sel[ord[i]];
                lines[i] = new double[]{peakA[k], peakB[k], peakC[k]};
            }
            double[] cx = new double[4], cy = new double[4];
            boolean ok = true;
            for (int i = 0; i < 4 && ok; i++) {
                double[] l1 = lines[i], l2 = lines[(i + 1) % 4];
                double det = l1[0] * l2[1] - l1[1] * l2[0];
                if (Math.abs(det) < 0.12) { ok = false; dbgPar++; break; }   // near parallel
                cx[i] = (l1[2] * l2[1] - l1[1] * l2[2]) / det;
                cy[i] = (l1[0] * l2[2] - l1[2] * l2[0]) / det;
            }
            if (!ok) continue;
            for (int i = 0; i < 4; i++)
                if (cx[i] < -6 || cy[i] < -6 || cx[i] > sw + 6 || cy[i] > sh + 6) { ok = false; dbgOob++; break; }
            if (!ok) continue;
            Quad q = orderQuad(cx, cy);
            if (q == null) continue;
            double area = polyArea(q);
            if (area < 0.10 * sw * sh) { dbgArea++; continue; }
            if (!isConvex(q)) { dbgConv++; continue; }
            if (!saneAngles(q)) { dbgAngle++; continue; }
            double paper = paperScore(small, sw, sh, q);
            if (paper < 0.45) { dbgPaper++; continue; }
            dbgOk++;
            double support = (peakV[a] + peakV[b] + peakV[c] + peakV[d]) / (double) (4 * (sw + sh));
            double score = Math.sqrt(area / (sw * (double) sh)) * paper * (0.6 + Math.min(1.2, support));
            if (scoreDebug && score > 0.15) System.out.printf("    cand area=%.2f paper=%.2f support=%.2f score=%.2f%n",
                    area / (sw * (double) sh), paper, support, score);
            if (score > bestScore) { bestScore = score; best = q; lastScore = score; }
        }
        if (scoreDebug) System.out.println("  par=" + dbgPar + " oob=" + dbgOob + " area=" + dbgArea
            + " conv=" + dbgConv + " angle=" + dbgAngle + " paper=" + dbgPaper + " ok=" + dbgOk);
        if (best == null) return null;

        for (int i = 0; i < 4; i++) { best.x[i] *= scale; best.y[i] *= scale; }
        clampQuad(best, w, h);
        return inset(best, 0.008);
    }

    /** Order four points as TL, TR, BR, BL around their centroid. */
    static Quad orderQuad(double[] xs, double[] ys) {
        double mx = 0, my = 0;
        for (int i = 0; i < 4; i++) { mx += xs[i]; my += ys[i]; }
        mx /= 4; my /= 4;
        Integer[] idx = {0, 1, 2, 3};
        final double[] fx = xs, fy = ys, fmx = {mx}, fmy = {my};
        java.util.Arrays.sort(idx, (p, q) -> Double.compare(
            Math.atan2(fy[p] - fmy[0], fx[p] - fmx[0]), Math.atan2(fy[q] - fmy[0], fx[q] - fmx[0])));
        // atan2 from -pi: first is top-left-ish, then TR, BR, BL
        float[] qx = new float[4], qy = new float[4];
        for (int i = 0; i < 4; i++) { qx[i] = (float) xs[idx[i]]; qy[i] = (float) ys[idx[i]]; }
        Quad q = new Quad(qx, qy);
        // rotate so the corner nearest the origin-ish diagonal is first
        int bestStart = 0; double bestVal = Double.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            double v = q.x[i] + q.y[i];
            if (v < bestVal) { bestVal = v; bestStart = i; }
        }
        if (bestStart == 0) return q;
        float[] rx = new float[4], ry = new float[4];
        for (int i = 0; i < 4; i++) { rx[i] = q.x[(i + bestStart) % 4]; ry[i] = q.y[(i + bestStart) % 4]; }
        return new Quad(rx, ry);
    }

    /** Fraction of interior samples that look like paper: bright and close to neutral. */
    static double paperScore(int[] rgb, int w, int h, Quad q) {
        int good = 0, total = 0;
        for (int gy = 1; gy < 8; gy++) {
            for (int gx = 1; gx < 8; gx++) {
                double u = gx / 8.0, v = gy / 8.0;
                double x = bilinearQ(q.x, u, v), y = bilinearQ(q.y, u, v);
                int xi = (int) x, yi = (int) y;
                if (xi < 0 || yi < 0 || xi >= w || yi >= h) continue;
                int p = rgb[yi * w + xi];
                int r = (p >> 16) & 0xff, g = (p >> 8) & 0xff, b = p & 0xff;
                int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
                int s = mx == 0 ? 0 : (mx - mn) * 255 / mx;
                int l = (r * 77 + g * 151 + b * 28) >> 8;
                total++;
                if (l > 135 && (s < 40 || l > 205)) good++;
            }
        }
        return total == 0 ? 0 : good / (double) total;
    }

    static double bilinearQ(float[] v, double u, double vv) {
        double top = v[0] + (v[1] - v[0]) * u;
        double bot = v[3] + (v[2] - v[3]) * u;
        return top + (bot - top) * vv;
    }

    // ------------------------------------------------------------ blob based

    /**
     * Sheet finder: several brightness thresholds, a quad candidate from each
     * large connected region, then the candidate that looks most like a sheet
     * (rectangular, uniform, brighter than its surroundings) wins.
     */
    static Quad detectSheet(int[] argb, int w, int h) {
        int maxDim = 640;
        int scale = Math.max(1, Math.max(w, h) / maxDim);
        int sw = Math.max(16, w / scale), sh = Math.max(16, h / scale);
        int[] small = boxAverage(argb, w, h, sw, sh, scale);
        int n = sw * sh;
        int[] lum = new int[n], paper = new int[n];
        for (int i = 0; i < n; i++) {
            int p = small[i];
            int r = (p >> 16) & 0xff, g = (p >> 8) & 0xff, b = p & 0xff;
            lum[i] = (r * 77 + g * 151 + b * 28) >> 8;
            int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
            int sat = mx == 0 ? 0 : (mx - mn) * 255 / mx;
            int v = lum[i] - sat * 7 / 10;
            paper[i] = v < 0 ? 0 : (v > 255 ? 255 : v);
        }
        int[] blur = boxBlur(paper, sw, sh, Math.max(2, Math.min(sw, sh) / 100));
        int o = otsu(blur, n);
        int[] ths = new int[9];
        for (int i = 0; i < 6; i++) ths[i] = Math.min(252, o + i * 8);
        ths[6] = percentileOf(blur, n, 0.80);
        ths[7] = percentileOf(blur, n, 0.88);
        ths[8] = percentileOf(blur, n, 0.93);

        int rad = Math.max(1, Math.min(sw, sh) / 160);
        Quad best = null;
        double bestScore = 0;
        for (int t : ths) {
            boolean[] mask = new boolean[n];
            int cnt = 0;
            for (int i = 0; i < n; i++) if (blur[i] > t) { mask[i] = true; cnt++; }
            if (cnt < n * 0.03 || cnt > n * 0.99) continue;
            mask = dilate(erode(mask, sw, sh, rad), sw, sh, rad);

            int[] comp = new int[n];
            int[] stack = new int[n];
            int label = 0;
            int[] sizeOf = new int[64];
            for (int i = 0; i < n; i++) {
                if (!mask[i] || comp[i] != 0) continue;
                if (label + 1 >= sizeOf.length) sizeOf = java.util.Arrays.copyOf(sizeOf, sizeOf.length * 2);
                label++;
                int sp = 0, area = 0;
                stack[sp++] = i; comp[i] = label;
                while (sp > 0) {
                    int p = stack[--sp];
                    area++;
                    int px = p % sw, py = p / sw;
                    if (px > 0)      { int q = p - 1;  if (mask[q] && comp[q] == 0) { comp[q] = label; stack[sp++] = q; } }
                    if (px < sw - 1) { int q = p + 1;  if (mask[q] && comp[q] == 0) { comp[q] = label; stack[sp++] = q; } }
                    if (py > 0)      { int q = p - sw; if (mask[q] && comp[q] == 0) { comp[q] = label; stack[sp++] = q; } }
                    if (py < sh - 1) { int q = p + sw; if (mask[q] && comp[q] == 0) { comp[q] = label; stack[sp++] = q; } }
                }
                sizeOf[label] = area;
            }
            // up to three largest regions
            for (int pick = 0; pick < 3; pick++) {
                int bestLab = -1, bestArea = 0;
                for (int l = 1; l <= label; l++)
                    if (sizeOf[l] > bestArea) { bestArea = sizeOf[l]; bestLab = l; }
                if (bestLab < 0) break;
                sizeOf[bestLab] = 0;
                if (bestArea < n * 0.06) continue;

                int cap = bestArea;
                int[] bx = new int[cap], by = new int[cap];
                int bc = 0;
                for (int y = 1; y < sh - 1 && bc < cap; y++) {
                    for (int x = 1; x < sw - 1 && bc < cap; x++) {
                        int i = y * sw + x;
                        if (comp[i] != bestLab) continue;
                        if (comp[i - 1] != bestLab || comp[i + 1] != bestLab
                                || comp[i - sw] != bestLab || comp[i + sw] != bestLab) {
                            bx[bc] = x; by[bc] = y; bc++;
                        }
                    }
                }
                if (bc < 40) continue;
                int[] hull = convexHull(bx, by, bc);
                if (hull.length < 4) continue;
                Quad q = quadFromHull(bx, by, hull);
                if (q == null) continue;
                fitSides(q, bx, by, bc, Math.max(2.0, Math.hypot(sw, sh) * 0.035));
                if (!isConvex(q) || !saneAngles(q)) continue;
                double sc = scoreSheet(q, lum, sw, sh);
                if (sc > bestScore) { bestScore = sc; best = q; }
            }
        }
        if (best == null || bestScore < 0.05) return null;
        best = snapSides(best, lum, sw, sh, 2);
        if (!isConvex(best) || !saneAngles(best)) return null;
        for (int i = 0; i < 4; i++) { best.x[i] *= scale; best.y[i] *= scale; }
        clampQuad(best, w, h);
        return inset(best, 0.008);
    }

    /** rectangular * contrast against surroundings * uniformity * size */
    static double scoreSheet(Quad q, int[] lum, int sw, int sh) {
        boolean[] inside = new boolean[sw * sh];
        int minY = (int) Math.max(0, Math.floor(minOf(q.y)));
        int maxY = (int) Math.min(sh - 1, Math.ceil(maxOf(q.y)));
        for (int y = minY; y <= maxY; y++) {
            double row = y + 0.5;
            double[] xs = new double[4];
            int k = 0;
            for (int i = 0; i < 4; i++) {
                int j = (i + 1) % 4;
                double y0 = q.y[i], y1 = q.y[j];
                if ((y0 <= row && y1 > row) || (y1 <= row && y0 > row)) {
                    double t = (row - y0) / (y1 - y0);
                    xs[k++] = q.x[i] + t * (q.x[j] - q.x[i]);
                }
            }
            if (k < 2) continue;
            double lo = Math.min(xs[0], xs[1]), hi = Math.max(xs[0], xs[1]);
            int x0 = (int) Math.max(0, Math.ceil(lo)), x1 = (int) Math.min(sw - 1, Math.floor(hi));
            for (int x = x0; x <= x1; x++) inside[y * sw + x] = true;
        }
        int area = 0;
        double sum = 0, sum2 = 0;
        for (int i = 0; i < inside.length; i++) if (inside[i]) { area++; sum += lum[i]; sum2 += (double) lum[i] * lum[i]; }
        if (area < 60) return -1;
        double meanIn = sum / area;
        double var = Math.max(0, sum2 / area - meanIn * meanIn);
        double std = Math.sqrt(var);
        double minx = minOf(q.x), maxx = maxOf(q.x), miny = minOf(q.y), maxy = maxOf(q.y);
        double bbox = Math.max(1, (maxx - minx) * (maxy - miny));
        double rect = Math.min(1.0, polyArea(q) / bbox);
        int ringSum = 0, ringCnt = 0;
        int ringR = Math.max(2, (int) (Math.min(sw, sh) * 0.02));
        for (int y = 0; y < sh; y++) {
            for (int x = 0; x < sw; x++) {
                if (inside[y * sw + x]) continue;
                boolean near = false;
                for (int dy = -ringR; dy <= ringR && !near; dy += ringR) {
                    int yy = y + dy; if (yy < 0 || yy >= sh) continue;
                    for (int dx = -ringR; dx <= ringR; dx += ringR) {
                        int xx = x + dx; if (xx < 0 || xx >= sw) continue;
                        if (inside[yy * sw + xx]) { near = true; break; }
                    }
                }
                if (near) { ringSum += lum[y * sw + x]; ringCnt++; }
            }
        }
        double meanOut = ringCnt > 0 ? ringSum / (double) ringCnt : 0;
        double contrast = Math.max(0, Math.min(1.5, (meanIn - meanOut) / 55.0));
        double unif = 1.0 - Math.min(1.0, std / 70.0);
        return rect * contrast * (0.45 + 0.55 * unif) * Math.pow(area / (double) (sw * sh), 0.35);
    }

    static double minOf(float[] v) { double m = v[0]; for (float f : v) m = Math.min(m, f); return m; }
    static double maxOf(float[] v) { double m = v[0]; for (float f : v) m = Math.max(m, f); return m; }

    static int percentileOf(int[] v, int n, double p) {
        int[] hist = new int[256];
        for (int i = 0; i < n; i++) hist[Math.min(255, Math.max(0, v[i]))]++;
        int target = (int) Math.round(n * p), acc = 0;
        for (int i = 0; i < 256; i++) { acc += hist[i]; if (acc >= target) return i; }
        return 255;
    }

    /** Slide each side onto the strongest nearby gradient ridge. */
    static Quad snapSides(Quad q, int[] lum, int sw, int sh, int iters) {
        int[] mag = sobel(lum, sw, sh);
        for (int it = 0; it < iters; it++) {
            double[][] lines = new double[4][];
            for (int i = 0; i < 4; i++) {
                int j = (i + 1) % 4;
                double ax = q.x[i], ay = q.y[i], bxx = q.x[j], byy = q.y[j];
                double dx = bxx - ax, dy = byy - ay;
                double len = Math.hypot(dx, dy);
                if (len < 8) { lines[i] = null; continue; }
                double ux = dx / len, uy = dy / len, nx = -uy, ny = ux;
                double span = len * 0.09;
                double bestOff = 0, bestVal = -1e9;
                for (double off = -span; off <= span + 0.01; off += 1.0) {
                    double acc = 0; int c = 0;
                    for (int s = 0; s < 24; s++) {
                        double t = 0.08 + 0.84 * s / 23.0;
                        int px = (int) (ax + dx * t + nx * off);
                        int py = (int) (ay + dy * t + ny * off);
                        if (px < 0 || py < 0 || px >= sw || py >= sh) continue;
                        acc += mag[py * sw + px]; c++;
                    }
                    if (c < 8) continue;
                    double v = acc / c - Math.abs(off) * 0.6;
                    if (v > bestVal) { bestVal = v; bestOff = off; }
                }
                lines[i] = new double[]{nx, ny, nx * ax + ny * ay + bestOff};
            }
            for (int i = 0; i < 4; i++) {
                double[] l1 = lines[(i + 3) % 4], l2 = lines[i];
                if (l1 == null || l2 == null) continue;
                double det = l1[0] * l2[1] - l1[1] * l2[0];
                if (Math.abs(det) < 1e-9) continue;
                double x = (l1[2] * l2[1] - l1[1] * l2[2]) / det;
                double y = (l1[0] * l2[2] - l1[2] * l2[0]) / det;
                double oldx = q.x[i], oldy = q.y[i];
                double sideLen = Math.hypot(q.x[(i + 1) % 4] - oldx, q.y[(i + 1) % 4] - oldy);
                if (Math.hypot(x - oldx, y - oldy) < sideLen * 0.35) { q.x[i] = (float) x; q.y[i] = (float) y; }
            }
        }
        return q;
    }

    static int[] sobel(int[] src, int w, int h) {
        int[] out = new int[w * h];
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                int i = y * w + x;
                int gx = (src[i - w + 1] + 2 * src[i + 1] + src[i + w + 1])
                       - (src[i - w - 1] + 2 * src[i - 1] + src[i + w - 1]);
                int gy = (src[i + w - 1] + 2 * src[i + w] + src[i + w + 1])
                       - (src[i - w - 1] + 2 * src[i - w] + src[i - w + 1]);
                out[i] = (int) Math.min(255, Math.hypot(gx, gy));
            }
        }
        return out;
    }

    /** Least-squares line per side from boundary points, then intersect neighbours. */
    static void fitSides(Quad q, int[] bx, int[] by, int cnt, double tol) {
        double[][] lines = new double[4][];
        for (int side = 0; side < 4; side++) {
            int a = side, b = (side + 1) % 4;
            double ax = q.x[a], ay = q.y[a], dx = q.x[b] - ax, dy = q.y[b] - ay;
            double len = Math.hypot(dx, dy);
            if (len < 4) return;
            double ux = dx / len, uy = dy / len;
            double sx = 0, sy = 0, sxx = 0, sxy = 0; int c = 0;
            for (int i = 0; i < cnt; i++) {
                double px = bx[i] - ax, py = by[i] - ay;
                double along = px * ux + py * uy;
                if (along < -tol || along > len + tol) continue;
                double perp = Math.abs(px * -uy + py * ux);
                if (perp > tol) continue;
                sx += along; sy += perp; sxx += along * along; sxy += along * perp; c++;
            }
            if (c < 8) return;
            double denom = c * sxx - sx * sx;
            if (Math.abs(denom) < 1e-6) return;
            double slope = (c * sxy - sx * sy) / denom;      // perp = slope*along + b
            double icpt = (sy - slope * sx) / c;
            // A x + B y = C  in image space
            double A = (-uy) - slope * ux, B = ux - slope * uy;
            double C = A * ax + B * ay + icpt;
            lines[side] = new double[]{A, B, C};
        }
        for (int i = 0; i < 4; i++) {
            double[] l1 = lines[(i + 3) % 4], l2 = lines[i];
            if (l1 == null || l2 == null) continue;
            double det = l1[0] * l2[1] - l1[1] * l2[0];
            if (Math.abs(det) < 1e-9) continue;
            double x = (l1[2] * l2[1] - l1[1] * l2[2]) / det;
            double y = (l1[0] * l2[2] - l1[2] * l2[0]) / det;
            double oldx = q.x[i], oldy = q.y[i];
            double sideLen = Math.hypot(q.x[(i + 1) % 4] - oldx, q.y[(i + 1) % 4] - oldy);
            if (Math.hypot(x - oldx, y - oldy) < sideLen * 0.3) { q.x[i] = (float) x; q.y[i] = (float) y; }
        }
    }

    static boolean[] erode(boolean[] m, int w, int h, int r) {
        boolean[] tmp = new boolean[m.length], out = new boolean[m.length];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                boolean ok = true;
                for (int d = -r; d <= r && ok; d++) {
                    int xx = x + d; if (xx < 0 || xx >= w || !m[y * w + xx]) ok = false;
                }
                tmp[y * w + x] = ok;
            }
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                boolean ok = true;
                for (int d = -r; d <= r && ok; d++) {
                    int yy = y + d; if (yy < 0 || yy >= h || !tmp[yy * w + x]) ok = false;
                }
                out[y * w + x] = ok;
            }
        return out;
    }

    static boolean[] dilate(boolean[] m, int w, int h, int r) {
        boolean[] tmp = new boolean[m.length], out = new boolean[m.length];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                boolean ok = false;
                for (int d = -r; d <= r && !ok; d++) {
                    int xx = x + d; if (xx >= 0 && xx < w && m[y * w + xx]) ok = true;
                }
                tmp[y * w + x] = ok;
            }
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                boolean ok = false;
                for (int d = -r; d <= r && !ok; d++) {
                    int yy = y + d; if (yy >= 0 && yy < h && tmp[yy * w + x]) ok = true;
                }
                out[y * w + x] = ok;
            }
        return out;
    }

    static int[] boxAverage(int[] argb, int w, int h, int sw, int sh, int scale) {
        int[] out = new int[sw * sh];
        for (int y = 0; y < sh; y++) {
            for (int x = 0; x < sw; x++) {
                int r = 0, g = 0, b = 0, c = 0;
                for (int dy = 0; dy < scale; dy++) {
                    int yy = y * scale + dy; if (yy >= h) break;
                    for (int dx = 0; dx < scale; dx++) {
                        int xx = x * scale + dx; if (xx >= w) break;
                        int p = argb[yy * w + xx];
                        r += (p >> 16) & 0xff; g += (p >> 8) & 0xff; b += p & 0xff; c++;
                    }
                }
                if (c == 0) c = 1;
                out[y * sw + x] = 0xff000000 | ((r / c) << 16) | ((g / c) << 8) | (b / c);
            }
        }
        return out;
    }

    static int[] boxBlur(int[] src, int w, int h, int r) {
        if (r < 1) return src.clone();
        int[] tmp = new int[src.length], out = new int[src.length];
        for (int y = 0; y < h; y++) {
            int sum = 0, cnt = 0;
            for (int x = -r; x <= r; x++) { int xx = Math.min(w - 1, Math.max(0, x)); sum += src[y * w + xx]; cnt++; }
            for (int x = 0; x < w; x++) {
                tmp[y * w + x] = sum / cnt;
                int add = Math.min(w - 1, x + r + 1), rem = Math.max(0, x - r);
                sum += src[y * w + add] - src[y * w + rem];
            }
        }
        for (int x = 0; x < w; x++) {
            int sum = 0, cnt = 0;
            for (int y = -r; y <= r; y++) { int yy = Math.min(h - 1, Math.max(0, y)); sum += tmp[yy * w + x]; cnt++; }
            for (int y = 0; y < h; y++) {
                out[y * w + x] = sum / cnt;
                int add = Math.min(h - 1, y + r + 1), rem = Math.max(0, y - r);
                sum += tmp[add * w + x] - tmp[rem * w + x];
            }
        }
        return out;
    }

    static int otsu(int[] v, int n) {
        int[] hist = new int[256];
        for (int i = 0; i < n; i++) hist[Math.min(255, Math.max(0, v[i]))]++;
        double total = n, sum = 0;
        for (int i = 0; i < 256; i++) sum += i * (double) hist[i];
        double sumB = 0, wB = 0, best = -1;
        int th = 128;
        for (int i = 0; i < 256; i++) {
            wB += hist[i];
            if (wB == 0) continue;
            double wF = total - wB;
            if (wF == 0) break;
            sumB += i * (double) hist[i];
            double mB = sumB / wB, mF = (sum - sumB) / wF;
            double between = wB * wF * (mB - mF) * (mB - mF);
            if (between > best) { best = between; th = i; }
        }
        return th;
    }

    static int[] convexHull(int[] px, int[] py, int n) {
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        final int[] fx = px, fy = py;
        java.util.Arrays.sort(idx, (a, b) -> fx[a] != fx[b] ? Integer.compare(fx[a], fx[b]) : Integer.compare(fy[a], fy[b]));
        int[] hull = new int[2 * n];
        int k = 0;
        for (int i = 0; i < n; i++) {
            int p = idx[i];
            while (k >= 2 && cross(px[hull[k-2]], py[hull[k-2]], px[hull[k-1]], py[hull[k-1]], px[p], py[p]) <= 0) k--;
            hull[k++] = p;
        }
        int lower = k + 1;
        for (int i = n - 2; i >= 0; i--) {
            int p = idx[i];
            while (k >= lower && cross(px[hull[k-2]], py[hull[k-2]], px[hull[k-1]], py[hull[k-1]], px[p], py[p]) <= 0) k--;
            hull[k++] = p;
        }
        int len = Math.max(0, k - 1);
        int[] out = new int[len];
        System.arraycopy(hull, 0, out, 0, len);
        return out;
    }

    static long cross(int ax, int ay, int bx, int by, int cx, int cy) {
        return (long) (bx - ax) * (cy - ay) - (long) (by - ay) * (cx - ax);
    }

    static Quad quadFromHull(int[] px, int[] py, int[] hull) {
        // standard rotated-rectangle guess: diagonal extremes
        int iTL = -1, iTR = -1, iBR = -1, iBL = -1;
        long minS = Long.MAX_VALUE, maxS = Long.MIN_VALUE, minD = Long.MAX_VALUE, maxD = Long.MIN_VALUE;
        for (int i : hull) {
            long sx = (long) px[i] + py[i], dy = (long) px[i] - py[i];
            if (sx < minS) { minS = sx; iTL = i; }
            if (sx > maxS) { maxS = sx; iBR = i; }
            if (dy > maxD) { maxD = dy; iTR = i; }
            if (dy < minD) { minD = dy; iBL = i; }
        }
        if (iTL < 0 || iTR < 0 || iBR < 0 || iBL < 0) return null;
        if (iTL == iTR || iTL == iBR || iTL == iBL || iTR == iBR || iTR == iBL || iBR == iBL) return null;
        return new Quad(
            new float[]{px[iTL], px[iTR], px[iBR], px[iBL]},
            new float[]{py[iTL], py[iTR], py[iBR], py[iBL]});
    }

    /** Fit a line to each side's hull points and intersect neighbours for sub-pixel corners. */
    static void refine(Quad q, int[] px, int[] py, int[] hull) {
        double[][] lines = new double[4][];
        for (int side = 0; side < 4; side++) {
            int a = side, b = (side + 1) % 4;
            double ax = q.x[a], ay = q.y[a], bx = q.x[b], by = q.y[b];
            double dx = bx - ax, dy = by - ay;
            double len = Math.hypot(dx, dy);
            if (len < 1e-6) return;
            double nx = -dy / len, ny = dx / len;
            double sumT = 0, sumO = 0, sumTT = 0, sumTO = 0; int c = 0;
            for (int i : hull) {
                double d = (px[i] - ax) * nx + (py[i] - ay) * ny;
                if (Math.abs(d) > len * 0.08) continue;
                double t = (px[i] - ax) * dx / len + (py[i] - ay) * dy / len;
                if (t < -len * 0.1 || t > len * 1.1) continue;
                sumT += t; sumO += d; sumTT += t * t; sumTO += t * d; c++;
            }
            if (c < 4) return;
            double denom = c * sumTT - sumT * sumT;
            if (Math.abs(denom) < 1e-9) return;
            double slope = (c * sumTO - sumT * sumO) / denom;
            double icpt = (sumO - slope * sumT) / c;
            // line in t/o form -> convert to A x + B y = C
            double ux = dx / len, uy = dy / len;
            double A = nx - slope * ux, B = ny - slope * uy;
            double C = A * ax + B * ay + icpt;
            lines[side] = new double[]{A, B, C};
        }
        for (int i = 0; i < 4; i++) {
            double[] l1 = lines[(i + 3) % 4], l2 = lines[i];
            if (l1 == null || l2 == null) continue;
            double det = l1[0] * l2[1] - l1[1] * l2[0];
            if (Math.abs(det) < 1e-9) continue;
            double x = (l1[2] * l2[1] - l1[1] * l2[2]) / det;
            double y = (l1[0] * l2[2] - l1[2] * l2[0]) / det;
            double oldx = q.x[i], oldy = q.y[i];
            double dist = Math.hypot(x - oldx, y - oldy);
            double side = Math.hypot(q.x[(i+1)%4] - oldx, q.y[(i+1)%4] - oldy);
            if (dist < side * 0.25) { q.x[i] = (float) x; q.y[i] = (float) y; }
        }
    }

    static boolean saneAngles(Quad q) {
        for (int i = 0; i < 4; i++) {
            int p = (i + 3) % 4, c = i, n = (i + 1) % 4;
            double ax = q.x[p] - q.x[c], ay = q.y[p] - q.y[c];
            double bx = q.x[n] - q.x[c], by = q.y[n] - q.y[c];
            double dot = ax * bx + ay * by;
            double m = Math.hypot(ax, ay) * Math.hypot(bx, by);
            if (m < 1e-6) return false;
            double cos = dot / m;
            if (cos > 0.72 || cos < -0.72) return false;   // corners between ~44 and ~136 degrees
        }
        return true;
    }

    static double polyArea(Quad q) {
        double s = 0;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            s += (double) q.x[i] * q.y[j] - (double) q.x[j] * q.y[i];
        }
        return Math.abs(s) / 2;
    }

    static boolean isConvex(Quad q) {
        int sign = 0;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4, k = (i + 2) % 4;
            double c = (q.x[j] - q.x[i]) * (q.y[k] - q.y[j]) - (q.y[j] - q.y[i]) * (q.x[k] - q.x[j]);
            if (Math.abs(c) < 1e-3) continue;
            int s = c > 0 ? 1 : -1;
            if (sign == 0) sign = s; else if (s != sign) return false;
        }
        return true;
    }

    /** Pull the corners slightly toward the centre so a sliver of table is not included. */
    static Quad inset(Quad q, double frac) {
        float cx = (q.x[0] + q.x[1] + q.x[2] + q.x[3]) / 4f;
        float cy = (q.y[0] + q.y[1] + q.y[2] + q.y[3]) / 4f;
        for (int i = 0; i < 4; i++) {
            q.x[i] = (float) (cx + (q.x[i] - cx) * (1 - frac));
            q.y[i] = (float) (cy + (q.y[i] - cy) * (1 - frac));
        }
        return q;
    }

    static void clampQuad(Quad q, int w, int h) {
        for (int i = 0; i < 4; i++) {
            q.x[i] = Math.max(0, Math.min(w - 1, q.x[i]));
            q.y[i] = Math.max(0, Math.min(h - 1, q.y[i]));
        }
    }

    // ------------------------------------------------------------------ warp

    /** Perspective-correct the quad into an upright rectangle. */
    public static int[] warp(int[] src, int w, int h, Quad q, int[] outSize) {
        double wTop = dist(q.x[0], q.y[0], q.x[1], q.y[1]);
        double wBot = dist(q.x[3], q.y[3], q.x[2], q.y[2]);
        double hLft = dist(q.x[0], q.y[0], q.x[3], q.y[3]);
        double hRgt = dist(q.x[1], q.y[1], q.x[2], q.y[2]);
        int ow = (int) Math.round(Math.max(wTop, wBot));
        int oh = (int) Math.round(Math.max(hLft, hRgt));
        ow = Math.max(16, Math.min(3000, ow));
        oh = Math.max(16, Math.min(4000, oh));
        outSize[0] = ow; outSize[1] = oh;

        double[] H = homography(
            new double[]{0, ow, ow, 0}, new double[]{0, 0, oh, oh},
            new double[]{q.x[0], q.x[1], q.x[2], q.x[3]},
            new double[]{q.y[0], q.y[1], q.y[2], q.y[3]});

        int[] out = new int[ow * oh];
        for (int y = 0; y < oh; y++) {
            for (int x = 0; x < ow; x++) {
                double den = H[6] * x + H[7] * y + H[8];
                double sx = (H[0] * x + H[1] * y + H[2]) / den;
                double sy = (H[3] * x + H[4] * y + H[5]) / den;
                out[y * ow + x] = bilinear(src, w, h, sx, sy);
            }
        }
        return out;
    }

    static double dist(float ax, float ay, float bx, float by) { return Math.hypot(bx - ax, by - ay); }

    static int bilinear(int[] src, int w, int h, double sx, double sy) {
        if (sx < 0 || sy < 0 || sx > w - 1 || sy > h - 1) return 0xffffffff;
        int x0 = (int) Math.floor(sx), y0 = (int) Math.floor(sy);
        int x1 = Math.min(w - 1, x0 + 1), y1 = Math.min(h - 1, y0 + 1);
        double fx = sx - x0, fy = sy - y0;
        int p00 = src[y0 * w + x0], p01 = src[y0 * w + x1], p10 = src[y1 * w + x0], p11 = src[y1 * w + x1];
        int r = mix(mix((p00>>16)&0xff,(p01>>16)&0xff,fx), mix((p10>>16)&0xff,(p11>>16)&0xff,fx), fy);
        int g = mix(mix((p00>>8)&0xff,(p01>>8)&0xff,fx), mix((p10>>8)&0xff,(p11>>8)&0xff,fx), fy);
        int b = mix(mix(p00&0xff,p01&0xff,fx), mix(p10&0xff,p11&0xff,fx), fy);
        return 0xff000000 | (r << 16) | (g << 8) | b;
    }

    static int mix(int a, int b, double t) { return (int) Math.round(a + (b - a) * t); }

    /** Homography mapping 4 src points to 4 dst points (8x8 linear solve). */
    static double[] homography(double[] sx, double[] sy, double[] dx, double[] dy) {
        double[][] A = new double[8][9];
        for (int i = 0; i < 4; i++) {
            A[i*2][0] = sx[i]; A[i*2][1] = sy[i]; A[i*2][2] = 1;
            A[i*2][6] = -dx[i]*sx[i]; A[i*2][7] = -dx[i]*sy[i]; A[i*2][8] = dx[i];
            A[i*2+1][3] = sx[i]; A[i*2+1][4] = sy[i]; A[i*2+1][5] = 1;
            A[i*2+1][6] = -dy[i]*sx[i]; A[i*2+1][7] = -dy[i]*sy[i]; A[i*2+1][8] = dy[i];
        }
        for (int col = 0; col < 8; col++) {
            int piv = col;
            for (int r = col + 1; r < 8; r++) if (Math.abs(A[r][col]) > Math.abs(A[piv][col])) piv = r;
            double[] tmp = A[col]; A[col] = A[piv]; A[piv] = tmp;
            double pv = A[col][col];
            if (Math.abs(pv) < 1e-12) return new double[]{1,0,0,0,1,0,0,0,1};
            for (int c = col; c < 9; c++) A[col][c] /= pv;
            for (int r = 0; r < 8; r++) {
                if (r == col) continue;
                double f = A[r][col];
                if (f == 0) continue;
                for (int c = col; c < 9; c++) A[r][c] -= f * A[col][c];
            }
        }
        double[] H = new double[9];
        for (int i = 0; i < 8; i++) H[i] = A[i][8];
        H[8] = 1;
        return H;
    }

    // -------------------------------------------------------------- enhance

    public static final int MODE_COLOUR = 0, MODE_GREY = 1, MODE_BW = 2;

    public static int[] enhance(int[] img, int w, int h, int mode) {
        int[] lum = new int[w * h];
        for (int i = 0; i < lum.length; i++) {
            int p = img[i];
            lum[i] = (((p >> 16) & 0xff) * 77 + ((p >> 8) & 0xff) * 151 + (p & 0xff) * 28) >> 8;
        }
        int r = Math.max(6, Math.min(w, h) / 8);
        int[] bg = boxBlur(boxBlur(lum, w, h, r), w, h, r);
        // guard against a bg of 0 in the darkest corners
        for (int i = 0; i < bg.length; i++) if (bg[i] < 24) bg[i] = 24;

        if (mode == MODE_COLOUR) {
            int[] out = new int[w * h];
            for (int i = 0; i < out.length; i++) {
                double f = 235.0 / bg[i];
                f = Math.min(3.2, Math.max(0.35, f));
                int p = img[i];
                int rr = clamp255((int) (((p >> 16) & 0xff) * f));
                int gg = clamp255((int) (((p >> 8) & 0xff) * f));
                int bb = clamp255((int) ((p & 0xff) * f));
                out[i] = 0xff000000 | (rr << 16) | (gg << 8) | bb;
            }
            autoLevels(out, 3);
            return out;
        }

        int[] flat = new int[w * h];
        for (int i = 0; i < flat.length; i++) {
            double f = 235.0 / bg[i];
            f = Math.min(3.2, Math.max(0.35, f));
            flat[i] = clamp255((int) (lum[i] * f));
        }
        autoLevels(flat, 1);

        if (mode == MODE_GREY) {
            int[] sharp = unsharp(flat, w, h);
            int[] out = new int[w * h];
            for (int i = 0; i < out.length; i++) { int v = clamp255(sharp[i]); out[i] = 0xff000000 | (v << 16) | (v << 8) | v; }
            return out;
        }

        // black & white: Sauvola-style local threshold on the flattened luminance
        int win = Math.max(9, (Math.min(w, h) / 24) | 1);
        int[] mean = boxBlur(flat, w, h, win / 2);
        int[] sq = new int[flat.length];
        for (int i = 0; i < flat.length; i++) { int v = flat[i]; sq[i] = v * v / 255; }
        int[] meanSq = boxBlur(sq, w, h, win / 2);
        int[] out = new int[w * h];
        for (int i = 0; i < out.length; i++) {
            double m = mean[i];
            double var = Math.max(0, meanSq[i] * 255.0 - m * m);
            double sd = Math.sqrt(var);
            double th = m * (1 + 0.28 * (sd / 128.0 - 1));
            int v = flat[i] > th ? 255 : 0;
            out[i] = 0xff000000 | (v << 16) | (v << 8) | v;
        }
        return out;
    }

    static int[] unsharp(int[] src, int w, int h) {
        int[] blur = boxBlur(src, w, h, Math.max(1, Math.min(w, h) / 400));
        int[] out = new int[src.length];
        for (int i = 0; i < out.length; i++) out[i] = clamp255((int) (src[i] * 1.35 - blur[i] * 0.35));
        return out;
    }

    static void autoLevels(int[] img, int channels) {
        int[] hist = new int[256];
        int n = img.length;
        if (channels == 1) {
            for (int p : img) hist[(p >> 16) & 0xff]++;
            int lo = percentile(hist, n, 0.004), hi = percentile(hist, n, 0.996);
            if (hi - lo < 12) return;
            int[] lut = lut(lo, hi);
            for (int i = 0; i < n; i++) { int v = lut[(img[i] >> 16) & 0xff]; img[i] = 0xff000000 | (v << 16) | (v << 8) | v; }
            return;
        }
        int[][] luts = new int[3][];
        for (int c = 0; c < 3; c++) {
            java.util.Arrays.fill(hist, 0);
            int shift = 16 - c * 8;
            for (int p : img) hist[(p >> shift) & 0xff]++;
            int lo = percentile(hist, n, 0.004), hi = percentile(hist, n, 0.996);
            luts[c] = (hi - lo < 12) ? null : lut(lo, hi);
        }
        for (int i = 0; i < n; i++) {
            int p = img[i];
            int r = (p >> 16) & 0xff, g = (p >> 8) & 0xff, b = p & 0xff;
            if (luts[0] != null) r = luts[0][r];
            if (luts[1] != null) g = luts[1][g];
            if (luts[2] != null) b = luts[2][b];
            img[i] = 0xff000000 | (r << 16) | (g << 8) | b;
        }
    }

    static int[] lut(int lo, int hi) {
        int[] l = new int[256];
        for (int i = 0; i < 256; i++) l[i] = clamp255((i - lo) * 255 / Math.max(1, hi - lo));
        return l;
    }

    static int percentile(int[] hist, int n, double p) {
        int target = (int) Math.round(n * p);
        int acc = 0;
        for (int i = 0; i < 256; i++) { acc += hist[i]; if (acc >= target) return i; }
        return 255;
    }

    static int clamp255(int v) { return v < 0 ? 0 : (v > 255 ? 255 : v); }
}
