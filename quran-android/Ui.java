package com.mdibrahim.quran;

import android.graphics.Canvas;
import android.graphics.Typeface;
import java.util.ArrayList;

public class Ui {
    public interface Store { int getInt(String k, int d); void putInt(String k, int v); }
    public interface Host { void vibrate(int ms); void openUrl(String u); void bars(boolean dark); }

    static final int HOME = 0, READ = 1, CHECK = 2;
    static final float ROW = 62f, BAR = 54f, MARGIN = 18f;
    static final float[] SIZES = {20f, 22f, 24f, 27f, 30f, 34f};

    public final Px g = new Px();
    public int W = 0, H = 0;
    int insT = 0, insB = 0;                       // system bar / cutout insets, device px
    float t;
    public int screen = HOME, prevScreen = HOME;
    float anim = 1f; int dir = 1;
    float introT = 0;
    int tab = 0;                                  // 0 surahs, 1 juz
    int cur = 0, fontIdx = 2;
    float homeScroll = 0, readScroll = 0, vel = 0, checkScroll = 0;
    float downX, downY, lastY; long lastT; boolean moved, stopFling;
    // finger samples over the last ~90 ms, the way Android's VelocityTracker reads a drag
    static final float MAXV = 2200f, DECAY = 0.30f;
    final float[] vsY = new float[10]; final long[] vsT = new long[10];
    int vsN = 0, vsI = 0;
    float pressY = -1, pressT = 0; int pressRow = -1;
    int resumeSurah = -1, resumeAyah = 0;
    boolean dark = false;
    Quran.Report report;
    float checkT = 0;

    // reader layout
    ArrayList<String> tokText = new ArrayList<String>();
    float[] tokR = new float[0], tokW = new float[0];
    int[] tokNum = new int[0];
    int[] lnStart = new int[0], lnEnd = new int[0], lnAyah = new int[0];
    float lineH, headH, contentH;
    float[] ayahY = new float[0];

    Store store; Host host;

    public Ui(Store s, Host h) { store = s; host = h; }

    public void setFonts(Typeface body, Typeface bodyBold, Typeface kufi, Typeface kufiReg, Typeface display, Typeface quran) {
        g.naskh = body; g.naskhBold = bodyBold; g.kufi = kufi; g.kufiReg = kufiReg; g.amiri = display; g.quranFace = quran;
        g.txt.setTypeface(body == null ? Typeface.DEFAULT : body);
        g.txtK.setTypeface(kufi == null ? Typeface.DEFAULT_BOLD : kufi);
        g.txtA.setTypeface(display == null ? Typeface.DEFAULT : display);
        g.txtQ.setTypeface(quran == null ? Typeface.DEFAULT : quran);
    }

    public void resize(int w, int h) { W = w; H = h; }
    public void setInsets(int top, int bottom) { insT = top; insB = bottom; }
    float iT() { return insT / (g.zoom <= 0 ? 1f : g.zoom); }
    float iB() { return insB / (g.zoom <= 0 ? 1f : g.zoom); }

    // ---------------------------------------------------------------- state
    public void save() {
        store.putInt("font", fontIdx);
        if (screen == READ || resumeSurah >= 0) {
            if (screen == READ) { resumeSurah = cur; resumeAyah = topAyah(); }
            store.putInt("rs", resumeSurah); store.putInt("ra", resumeAyah);
        }
    }

    public void restore() {
        dark = store.getInt("dark", 0) == 1;
        Art.apply(dark);
        fontIdx = Math.max(0, Math.min(SIZES.length - 1, store.getInt("font", 2)));
        resumeSurah = store.getInt("rs", -1);
        resumeAyah = store.getInt("ra", 0);
        if (resumeSurah < 0 || resumeSurah > 113) resumeSurah = -1;
        screen = HOME; prevScreen = HOME; anim = 1;
    }

    public boolean isDark() { return dark; }

    /** light / dark: the palette changes, nothing else */
    public void setDark(boolean d) {
        dark = d;
        Art.apply(d);
        store.putInt("dark", d ? 1 : 0);
        if (host != null) host.bars(d);
    }

    static String ar(int n) {
        char[] d = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};
        String s = Integer.toString(n);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) b.append(d[s.charAt(i) - '0']);
        return b.toString();
    }

    static String juzName(int j) { return "الجزء " + ar(j); }

    int juzOf(int surah, int ayah) {
        int j = 1;
        for (int k = 0; k < 30; k++)
            if (Meta.JUZ_SURAH[k] - 1 < surah || (Meta.JUZ_SURAH[k] - 1 == surah && Meta.JUZ_AYAH[k] <= ayah)) j = k + 1;
        return j;
    }

    // ---------------------------------------------------------------- navigation
    void go(int to, int d) {
        if (to == screen) return;
        prevScreen = screen; screen = to; dir = d; anim = 0; vel = 0;
        if (to == HOME) introT = 0.35f;
    }

    void openSurah(int s, int ayah) {
        cur = s;
        readScroll = 0; vel = 0;
        layoutRead();
        if (ayah > 1 && ayah <= ayahY.length) readScroll = clamp(ayahY[ayah - 1] - 8, 0, maxRead());
        go(READ, 1);
        save();
    }

    void back() {
        if (screen == READ) { save(); go(HOME, -1); }
        else if (screen == CHECK) go(HOME, -1);
    }

    public boolean onBack() {
        if (screen != HOME) { back(); return true; }
        return false;
    }

    int topAyah() {
        float y = readScroll + 6;
        int a = 1;
        for (int i = 0; i < lnStart.length; i++) {
            float ly = headH + i * lineH;
            if (ly + lineH > y) { a = Math.max(1, lnAyah[i]); break; }
        }
        return a;
    }

    // ---------------------------------------------------------------- reader layout
    float sz() { return SIZES[fontIdx]; }

    boolean markOnly(String w) {
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (!((c >= 0x06D6 && c <= 0x06DC) || c == 0x06DE || c == 0x06E9)) return false;
        }
        return w.length() > 0;
    }

    void layoutRead() {
        float size = sz();
        float W0 = Px.VW - 2 * MARGIN;
        float nat0 = clamp(g.qwidth(" ", size), size * 0.18f, size * 0.26f);  // the font's own word space
        float sp = size * 0.10f;   // the space the breaker assumes; the drawn gap is whatever fills the column
        float mg = size * 0.09f;   // between a word and a mark that belongs to it
        float mk = Math.max(22f, size * 1.02f);
        lineH = size * 2.05f;
        String[] ay = Quran.ayah[cur];
        // units: a unit is one or two tokens that must stay together
        ArrayList<String> txt = new ArrayList<String>();
        ArrayList<Float> w = new ArrayList<Float>();
        ArrayList<Integer> num = new ArrayList<Integer>();
        ArrayList<Integer> unitOf = new ArrayList<Integer>();
        ArrayList<Integer> ayOf = new ArrayList<Integer>();
        int unit = 0;
        for (int a = 0; a < ay.length; a++) {
            String[] words = ay[a].split(" ");
            ArrayList<String> ws = new ArrayList<String>();
            String pendingBefore = "";
            for (String x : words) {
                if (x.isEmpty()) continue;
                if (x.equals("\u06DE")) { pendingBefore = x + " "; continue; }       // rub el hizb sign: goes in front of the next word
                if (markOnly(x) && !ws.isEmpty()) { ws.set(ws.size() - 1, ws.get(ws.size() - 1) + " " + x); continue; }
                ws.add(pendingBefore + x); pendingBefore = "";
            }
            for (int k = 0; k < ws.size(); k++) {
                txt.add(ws.get(k)); w.add(g.qwidth(ws.get(k), size)); num.add(0); ayOf.add(a + 1);
                unitOf.add(k == ws.size() - 1 ? unit : unit++);
                if (k == ws.size() - 1) {
                    txt.add(""); w.add(mk); num.add(a + 1); ayOf.add(a + 1); unitOf.add(unit); unit++;
                }
            }
        }
        int n = txt.size();
        float[] tr = new float[n], tw = new float[n];
        int[] tn = new int[n];
        ArrayList<int[]> lines = new ArrayList<int[]>();
        ArrayList<Integer> lAyah = new ArrayList<Integer>();

        // one width per unit (a unit is a word with any mark that belongs to it, or an ayah medallion)
        int U = unit;
        float[] uW = new float[U];
        int[] uS = new int[U], uE = new int[U], uA = new int[U];
        for (int k = 0; k < n; k++) {
            int u = unitOf.get(k);
            if (k == 0 || unitOf.get(k - 1) != u) uS[u] = k; else uW[u] += mg;
            uW[u] += w.get(k); uE[u] = k + 1; uA[u] = ayOf.get(k);
        }
        // line breaks chosen so the word space that fills the column comes out about the same on every
        // line (and no line is left with two or three words to stretch across the whole width)
        float[] best = new float[U + 1];
        int[] from = new int[U + 1];
        best[0] = 0;
        for (int e = 1; e <= U; e++) {
            best[e] = Float.MAX_VALUE;
            float sum = 0;
            for (int s = e - 1; s >= 0 && e - s <= 40; s--) {
                if (best[s] == Float.MAX_VALUE) continue;
                sum += uW[s];
                int cnt = e - s;
                float nat = sum + sp * (cnt - 1);
                if (nat > W0 && cnt > 1) break;
                float gap = cnt > 1 ? Math.max(0, (W0 - nat) / (cnt - 1)) : 0;
                float cost;
                if (e == U) cost = 0;                                  // the last line may end where the text ends
                else if (cnt < 2) cost = 500;                          // one word cannot fill a line
                else {
                    float d = gap - size * 0.40f;
                    cost = (d * d) / (sp * sp);
                    if (cnt < 4) cost += 25f;                       // avoid a line with only two or three words
                    if (gap > size * 1.0f) cost += 200f;            // and never leave a gaping one
                }
                if (best[s] + cost < best[e]) { best[e] = best[s] + cost; from[e] = s; }
            }
        }
        ArrayList<int[]> brk = new ArrayList<int[]>();
        for (int e = U; e > 0; e = from[e]) brk.add(new int[]{from[e], e});
        java.util.Collections.reverse(brk);
        int L = brk.size();
        int[] ls = new int[L], le = new int[L];
        for (int q = 0; q < L; q++) { ls[q] = brk.get(q)[0]; le[q] = brk.get(q)[1]; }

        // every line is stretched to the column, so the right and left edges line up from line to line
        for (int q = 0; q < L; q++) {
            float sum = 0;
            for (int u = ls[q]; u < le[q]; u++) sum += uW[u];
            int units = le[q] - ls[q];
            // the last line of the surah ends where the text ends; every other line is stretched to the column
            float gap = (q == L - 1 || units < 2) ? nat0 : Math.max(0, (W0 - sum) / (units - 1));
            float x = 0;
            for (int u = ls[q]; u < le[q]; u++) {
                for (int k = uS[u]; k < uE[u]; k++) {
                    if (k > uS[u]) x += mg;
                    tr[k] = x; tw[k] = w.get(k); tn[k] = num.get(k);
                    x += w.get(k);
                }
                if (u < le[q] - 1) x += gap;
            }
            lines.add(new int[]{uS[ls[q]], uE[le[q] - 1]});
            lAyah.add(uA[ls[q]]);
        }
        tokText = txt; tokR = tr; tokW = tw; tokNum = tn;
        lnStart = new int[L]; lnEnd = new int[L]; lnAyah = new int[L];
        for (int q = 0; q < L; q++) { lnStart[q] = lines.get(q)[0]; lnEnd[q] = lines.get(q)[1]; lnAyah[q] = lAyah.get(q); }
        headH = 12 + 108 + (basmHeader(cur) ? 74 : 20);
        contentH = headH + L * lineH + 150;
        ayahY = new float[ay.length];
        boolean[] seen = new boolean[ay.length];
        for (int q = 0; q < L; q++) {
            for (int k = lnStart[q]; k < lnEnd[q]; k++) {
                // an ayah starts on the line holding its first token
            }
        }
        int tokIdx = 0;
        for (int q = 0; q < L; q++) {
            for (int k = lnStart[q]; k < lnEnd[q]; k++) {
                int a = ayOf.get(k) - 1;
                if (!seen[a]) { seen[a] = true; ayahY[a] = headH + q * lineH; }
            }
        }
    }

    boolean basmHeader(int s) { return s != 0 && s != 8; }

    float maxRead() { return Math.max(0, contentH + iB() - (Px.VH - iT() - BAR)); }
    float maxHome() { return Math.max(0, homeH() + iB() - Px.VH); }
    static float clamp(float v, float a, float b) { return v < a ? a : (v > b ? b : v); }

    float heroH() { return iT() + 168; }
    float homeTop() {          // y where the list rows start (in scroll space)
        return heroH() + (resumeSurah >= 0 ? 92 : 16) + 52;
    }
    float homeH() {
        int n = tab == 0 ? 114 : 30;
        return homeTop() + n * ROW + 190;
    }

    // ---------------------------------------------------------------- input
    public void touch(int action, float sx, float sy) {
        float z = g.zoom <= 0 ? 1f : g.zoom;
        float x = sx / z, y = sy / z;
        long now = System.nanoTime() / 1000000L;
        if (anim < 0.55f) return;
        if (action == 0) {
            stopFling = vel != 0;                 // a tap that stops a fling must not open anything
            downX = x; downY = lastY = y; moved = false; vel = 0; lastT = now;
            vsN = 0; vsI = 0; sample(y, now);
        } else if (action == 1) {
            float dy = y - lastY;
            if (Math.abs(y - downY) > 7) moved = true;
            if (moved) {
                if (screen == HOME) homeScroll = clamp(homeScroll - dy, 0, maxHome());
                else if (screen == READ) readScroll = clamp(readScroll - dy, 0, maxRead());
                else if (screen == CHECK) checkScroll = clamp(checkScroll - dy, 0, 120);
            }
            lastY = y; lastT = now;
            sample(y, now);
        } else if (action == 2) {
            if (!moved) { vel = 0; if (!stopFling) tap(x, y); }
            else vel = fling();
            stopFling = false;
        }
    }

    void sample(float y, long t) {
        vsY[vsI] = y; vsT[vsI] = t; vsI = (vsI + 1) % vsY.length;
        if (vsN < vsY.length) vsN++;
    }

    /** the finger's speed over the last 90 ms as a scroll velocity: up to MAXV, and 0 if it had already stopped */
    float fling() {
        if (vsN < 2) return 0;
        int newest = (vsI - 1 + vsY.length) % vsY.length;
        long tNew = vsT[newest];
        if (System.nanoTime() / 1000000L - tNew > 100) return 0;   // held still, then lifted
        int oldest = newest;
        for (int k = 1; k < vsN; k++) {
            int idx = (newest - k + vsY.length) % vsY.length;
            if (tNew - vsT[idx] > 90) break;
            oldest = idx;
        }
        long dt = tNew - vsT[oldest];
        if (dt < 16) return 0;                                      // too short to judge
        float v = (vsY[oldest] - vsY[newest]) / (dt / 1000f);        // finger moving up scrolls forward
        return clamp(v, -MAXV, MAXV);
    }

    void tap(float x, float y) {
        if (screen == HOME) tapHome(x, y);
        else if (screen == READ) tapRead(x, y);
        else if (screen == CHECK) { if (y < iT() + BAR) back(); else if (inBox(x, y, Px.VW / 2f - 80, checkBtnY(), 160, 38)) { runCheck(); } }
    }

    boolean inBox(float x, float y, float bx, float by, float bw, float bh) { return x >= bx && x <= bx + bw && y >= by && y <= by + bh; }

    float chkY = 0;
    float checkBtnY() { return chkY; }

    void tapHome(float x, float y) {
        float top = iT();
        if (y < top) return;
        float yy = y + homeScroll;
        float h0 = heroH();
        if (yy >= top + 10 && yy <= top + 46 && x >= 282 && x <= 360) { setDark(!dark); host.vibrate(6); return; }
        if (resumeSurah >= 0 && yy >= h0 + 8 && yy <= h0 + 80) { openSurah(resumeSurah, resumeAyah); return; }
        float tabY = homeTop() - 52;
        if (yy >= tabY && yy <= tabY + 40) {
            int nt = x > Px.VW / 2f ? 0 : 1;
            if (nt != tab) { tab = nt; introT = 0.3f; clampHome(); host.vibrate(6); }
            return;
        }
        float ry = yy - homeTop();
        int n = tab == 0 ? 114 : 30;
        if (ry >= 0 && ry < n * ROW) {
            int i = (int) (ry / ROW);
            pressRow = i; pressT = 0.22f;
            if (tab == 0) openSurah(i, 1);
            else openSurah(Meta.JUZ_SURAH[i] - 1, Meta.JUZ_AYAH[i]);
            return;
        }
        float fy = homeTop() + n * ROW;
        if (yy >= fy + 62 && yy <= fy + 100) { runCheck(); go(CHECK, 1); return; }
        if (yy >= fy + 140 && yy <= fy + 176) { host.openUrl("https://tanzil.net"); }
    }

    void clampHome() { homeScroll = clamp(homeScroll, 0, maxHome()); }

    void tapRead(float x, float y) {
        float top = iT();
        if (y < top + BAR) {
            if (x > Px.VW - 64) back();
            else if (x >= 248 && x <= 292) { setDark(!dark); host.vibrate(6); }
            else if (x < 52 && x > 6) { if (fontIdx > 0) { fontIdx--; relayout(); host.vibrate(6); } }
            else if (x >= 52 && x < 98) { if (fontIdx < SIZES.length - 1) { fontIdx++; relayout(); host.vibrate(6); } }
            return;
        }
        float cy = y - (top + BAR) + readScroll;
        float endY = headH + lnStart.length * lineH;
        if (cy >= endY + 28 && cy <= endY + 72) {
            if (x > Px.VW / 2f) { if (cur > 0) openSurah(cur - 1, 1); }
            else { if (cur < 113) openSurah(cur + 1, 1); }
        }
    }

    void relayout() {
        int a = topAyah();
        save();
        layoutRead();
        if (a > 1 && a <= ayahY.length) readScroll = clamp(ayahY[a - 1] - 8, 0, maxRead());
        else readScroll = 0;
    }

    void runCheck() { report = Quran.check(); checkT = 0; }

    // ---------------------------------------------------------------- update
    public void update(float dt) {
        if (dt > 0.1f) dt = 0.1f;
        t += dt;
        if (anim < 1f) anim = Math.min(1f, anim + dt / 0.34f);
        if (introT > 0) introT = Math.max(0, introT - dt);
        if (pressT > 0) pressT = Math.max(0, pressT - dt);
        checkT += dt;
        if (vel != 0) {
            if (screen == HOME) homeScroll = clamp(homeScroll + vel * dt, 0, maxHome());
            else if (screen == READ) readScroll = clamp(readScroll + vel * dt, 0, maxRead());
            vel *= Math.exp(-dt / DECAY);
            if (Math.abs(vel) < 20) vel = 0;
            if (screen == HOME && (homeScroll <= 0 || homeScroll >= maxHome())) vel = 0;
            if (screen == READ && (readScroll <= 0 || readScroll >= maxRead())) vel = 0;
        }
    }

    // ---------------------------------------------------------------- render
    static float ease(float p) { float q = 1 - p; return 1 - q * q * q; }

    /** smooth start and smooth stop, for the screen change */
    static float ease2(float p) { return p * p * (3 - 2 * p); }

    public void render(Canvas c) {
        if (W == 0) return;
        g.begin(c, W, H);
        g.rect(0, 0, Px.VW, Px.VH, Art.WHITE);
        if (anim >= 1f) {
            drawScreen(screen);
        } else {
            float e = ease2(anim);
            float vw = Px.VW;
            if (dir > 0) {
                c.save(); c.translate(vw * 0.15f * e, 0); drawScreen(prevScreen); c.restore();
                g.rect(0, 0, Px.VW, Px.VH, ((int) (0x22 * (1 - e)) << 24) | 0x0E5A4F);
                float dx = -(1 - e) * vw;
                c.save(); c.translate(dx, 0); g.rect(0, 0, Px.VW, Px.VH, Art.WHITE); drawScreen(screen);
                g.rect(Px.VW - 1, 0, 8, Px.VH, 0x12000000); c.restore();
            } else {
                c.save(); c.translate(-vw * 0.15f * (1 - e), 0); drawScreen(screen); c.restore();
                float dx = -e * vw;
                c.save(); c.translate(dx, 0); drawScreen(prevScreen); g.rect(Px.VW - 1, 0, 8, Px.VH, 0x12000000); c.restore();
            }
        }
        g.end();
    }

    void drawScreen(int s) {
        g.rect(0, 0, Px.VW, Px.VH, Art.WHITE);
        if (s == HOME) drawHome(); else if (s == READ) drawRead(); else drawCheck();
    }

    void rot(float cx, float cy, float deg, Runnable r) {
        g.c.save(); g.c.translate(cx, cy); g.c.rotate(deg); g.c.translate(-cx, -cy); r.run(); g.c.restore();
    }

    // ---------------------------------------------------------------- home
    void drawHome() {
        float top = iT();
        g.c.save();
        g.c.clipRect(0, 0, Px.VW, Px.VH);
        float sy = -homeScroll;
        // hero
        float hh = heroH();
        g.rect(0, sy, Px.VW, hh, Art.CREAM);
        Art.pattern(g, 0, sy, Px.VW, hh, 0x14C8A24A, 44);
        final float cx = Px.VW / 2f;
        final float starY = sy + top + 30;
        rot(cx, starY, t * 12f, () -> g.star(cx, starY, 9, 8, 0.45f, Art.GOLD));
        rot(cx, starY, -t * 8f, () -> g.star(cx, starY, 14, 8, 0.45f, Art.GOLD_L));
        Art.arch(g, cx, sy + top + 20, 210, 110, Art.GOLD_L, 1.6f);
        g.atextC("القرآن الكريم", cx, sy + top + 92, 38, Art.TEAL);
        g.textC("برواية حفص عن عاصم — الرسم العثماني", cx, sy + top + 122, 11, Art.MUTED);
        Art.divider(g, cx, sy + top + 144, 200);
        themePill(284, sy + top + 12);
        g.rect(0, sy + hh - 1, Px.VW, 1, Art.LINE);
        float y = sy + hh;
        if (resumeSurah >= 0) {
            float cy = y + 8;
            g.rrect(16, cy + 1.5f, Px.VW - 32, 72, 16, Art.SHADOW);
            g.rrect(16, cy, Px.VW - 32, 72, 16, Art.CARD_FILL);
            Art.pattern(g, 16, cy, 120, 72, 0x16FFFFFF, 30);
            g.ktextR("تابع القراءة", Px.VW - 36, cy + 28, 12, Art.GOLD);
            g.ktextR("سورة " + Meta.NAMES[resumeSurah], Px.VW - 36, cy + 54, 19, Art.ON_CARD);
            g.textC("الآية " + ar(resumeAyah), 76, cy + 42, 12, Art.ON_CARD);
            g.star(40, cy + 36, 6, 8, 0.45f, Art.GOLD);
        }
        float ty = homeTop() - 52 + sy;
        // segmented tabs
        float tx = 16, tw = Px.VW - 32;
        g.rrect(tx, ty, tw, 40, 20, Art.CREAM);
        float half = tw / 2f;
        g.rrect(tx + 3 + (tab == 0 ? half : 0), ty + 3, half - 3, 34, 17, Art.CARD_FILL);
        g.ktextC("السور", tx + half + half / 2f, ty + 25, 14, tab == 0 ? Art.ON_CARD : Art.TEAL);
        g.ktextC("الأجزاء", tx + half / 2f, ty + 25, 14, tab == 1 ? Art.ON_CARD : Art.TEAL);

        int n = tab == 0 ? 114 : 30;
        float base = sy + homeTop();
        for (int i = 0; i < n; i++) {
            float ry = base + i * ROW;
            if (ry + ROW < top || ry > Px.VH) continue;
            float dx = 0;
            if (introT > 0) {
                float e = clamp((0.35f - introT) / 0.35f * 1.6f - Math.min(i, 14) * 0.07f, 0, 1);
                dx = (1 - ease(e)) * 46;
            }
            g.c.save(); g.c.translate(dx, 0);
            boolean odd = i % 2 == 1;
            g.rect(0, ry, Px.VW, ROW, odd ? Art.PAPER : Art.WHITE);
            if (pressRow == i && pressT > 0) g.rect(0, ry, Px.VW, ROW, ((int) (0x30 * pressT / 0.22f) << 24) | 0xC8A24A);
            g.line(76, ry + ROW - 0.5f, Px.VW - 12, ry + ROW - 0.5f, Art.LINE, 0.8f);
            if (tab == 0) {
                Art.badge(g, Px.VW - 34, ry + ROW / 2, 16f, ar(i + 1), true);
                g.ktextR(Meta.NAMES[i], Px.VW - 62, ry + 28, 18, Art.INK);
                g.textR((Meta.MEDINAN[i] ? "مدنية" : "مكية") + " — " + ar(Meta.COUNTS[i]) + " آية", Px.VW - 62, ry + 48, 10.5f, Art.MUTED);
                g.ktextC(ar(juzOf(i, 0)), 52, ry + 36, 12, Art.GOLD_D);
                g.textC("الجزء", 52, ry + 20, 8.5f, Art.MUTED);
            } else {
                Art.badge(g, Px.VW - 34, ry + ROW / 2, 16f, ar(i + 1), true);
                g.ktextR(juzName(i + 1), Px.VW - 62, ry + 28, 18, Art.INK);
                g.textR("تبدأ من سورة " + Meta.NAMES[Meta.JUZ_SURAH[i] - 1] + " — آية " + ar(Meta.JUZ_AYAH[i]), Px.VW - 62, ry + 48, 10.5f, Art.MUTED);
            }
            g.line(30, ry + ROW / 2 - 5, 25, ry + ROW / 2, Art.GOLD_D, 1.6f);
            g.line(25, ry + ROW / 2, 30, ry + ROW / 2 + 5, Art.GOLD_D, 1.6f);
            g.c.restore();
        }
        // footer
        float fy = base + n * ROW;
        Art.divider(g, cx, fy + 26, 160);
        g.rrect(cx - 96, fy + 62, 192, 38, 19, Art.TEAL_PALE);
        g.frame(cx - 96, fy + 62, 192, 38, 19, Art.TEAL_L, 1.2f);
        g.ktextC("التحقق من سلامة النص", cx, fy + 86, 13, Art.TEAL);
        g.atextC("Designed by Mohamed Ibrahim \u00A9 2027", cx, fy + 126, 10.5f, Art.MUTED);
        g.atextC("Quran text: Tanzil Project (tanzil.net)", cx, fy + 158, 10.5f, Art.TEAL_L);
        g.c.restore();
        // status bar area stays calm
        g.rect(0, 0, Px.VW, top, Art.CREAM);
    }

    // ---------------------------------------------------------------- reader
    void drawRead() {
        float top = iT();
        float bh = top + BAR;
        float vy0 = bh;
        // content
        g.c.save();
        g.c.clipRect(0, vy0, Px.VW, Px.VH);
        float sy = vy0 - readScroll;
        // banner
        float bx = MARGIN, bw = Px.VW - 2 * MARGIN, by = sy + 12;
        g.rrect(bx, by, bw, 94, 18, Art.PAPER);
        g.frame(bx, by, bw, 94, 18, Art.GOLD_L, 1.6f);
        g.frame(bx + 5, by + 5, bw - 10, 84, 14, 0x66C8A24A, 0.9f);
        Art.pattern(g, bx + 8, by + 8, bw - 16, 78, 0x0EC8A24A, 30);
        float cx = Px.VW / 2f;
        g.star(bx + 24, by + 47, 11, 8, 0.5f, Art.GOLD);
        g.star(bx + bw - 24, by + 47, 11, 8, 0.5f, Art.GOLD);
        g.star(bx + 24, by + 47, 5, 8, 0.5f, Art.PAPER);
        g.star(bx + bw - 24, by + 47, 5, 8, 0.5f, Art.PAPER);
        g.ktextC("سورة " + Meta.NAMES[cur], cx, by + 46, 27, Art.TEAL);
        g.textC((Meta.MEDINAN[cur] ? "مدنية" : "مكية") + " — " + ar(Meta.COUNTS[cur]) + " آية — " + juzName(juzOf(cur, 0)), cx, by + 72, 11, Art.MUTED);
        float y = by + 94 + 14;
        if (basmHeader(cur)) {
            g.qtextC(Quran.basmala(), cx, sy + 12 + 108 + 36, sz() + 4, Art.INK);
        }
        // text
        float size = sz();
        float right = Px.VW - MARGIN;
        for (int i = 0; i < lnStart.length; i++) {
            float ly = sy + headH + i * lineH;
            if (ly + lineH < vy0 || ly > Px.VH) continue;
            float base = ly + size * 1.3f;
            for (int k = lnStart[i]; k < lnEnd[i]; k++) {
                float xr = right - tokR[k];
                if (tokNum[k] == 0) g.qtextR(tokText.get(k), xr, base, size, Art.INK);
                else marker(xr - tokW[k] / 2f, base - size * 0.42f, tokW[k] / 2f, tokNum[k]);
            }
        }
        // end of surah: prev / next
        float ey = sy + headH + lnStart.length * lineH;
        Art.divider(g, cx, ey + 12, 150);
        pill(Px.VW / 2f + 8, ey + 28, 140, 40, "السورة السابقة", cur > 0);
        pill(Px.VW / 2f - 148, ey + 28, 140, 40, "السورة التالية", cur < 113);
        g.c.restore();
        // top bar
        g.rect(0, 0, Px.VW, bh, Art.CREAM);
        Art.pattern(g, 0, 0, Px.VW, bh, 0x12C8A24A, 44);
        g.rect(0, bh - 1, Px.VW, 1, Art.LINE);
        g.ktextFitC("سورة " + Meta.NAMES[cur], cx, top + 33, 18, Px.VW - 230, Art.TEAL);
        g.line(Px.VW - 28, top + 19, Px.VW - 20, top + 27, Art.GOLD_D, 2.2f);
        g.line(Px.VW - 20, top + 27, Px.VW - 28, top + 35, Art.GOLD_D, 2.2f);
        fontBtn(30, top + 27, false, fontIdx > 0);
        fontBtn(76, top + 27, true, fontIdx < SIZES.length - 1);
        themeBtn(270, top + 27);
        float prog = maxRead() > 0 ? readScroll / maxRead() : 0;
        g.rect(0, bh - 2.5f, Px.VW, 2.5f, Art.CREAM_D);
        g.rect(Px.VW * (1 - prog), bh - 2.5f, Px.VW * prog, 2.5f, Art.GOLD);
        g.rect(0, 0, Px.VW, top, Art.CREAM);
    }

    void fontBtn(float cx, float cy, boolean plus, boolean on) {
        g.circle(cx, cy, 18, on ? Art.TEAL_PALE : Art.BTN);
        g.ring(cx, cy, 18, on ? Art.TEAL_L : Art.LINE, 1.2f);
        int col = on ? Art.TEAL : Art.MUTED;
        g.line(cx - 7, cy, cx + 7, cy, col, 2.2f);
        if (plus) g.line(cx, cy - 7, cx, cy + 7, col, 2.2f);
    }

    // ---------------------------------------------------------------- light / dark switch
    void sun(float cx, float cy, float r, int col) {
        g.circle(cx, cy, r * 0.50f, col);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            float x1 = cx + (float) Math.cos(a) * r * 0.76f, y1 = cy + (float) Math.sin(a) * r * 0.76f;
            float x2 = cx + (float) Math.cos(a) * r * 1.06f, y2 = cy + (float) Math.sin(a) * r * 1.06f;
            g.line(x1, y1, x2, y2, col, Math.max(1.1f, r * 0.19f));
        }
    }

    void moon(float cx, float cy, float r, int col, int bg) {
        g.circle(cx, cy, r * 0.95f, col);
        g.circle(cx + r * 0.48f, cy - r * 0.28f, r * 0.88f, bg);
    }

    /** two halves, sun and moon: the lit half is the mode in use */
    void themePill(float x, float y) {
        float w = 72, h = 32, half = w / 2f;
        g.rrect(x, y, w, h, h / 2f, Art.TEAL_PALE);
        g.frame(x, y, w, h, h / 2f, Art.LINE, 1.2f);
        if (dark) g.rrect(x + half, y + 3, half - 3, h - 6, (h - 6) / 2f, Art.CARD_FILL);
        else g.rrect(x + 3, y + 3, half - 3, h - 6, (h - 6) / 2f, Art.CARD_FILL);
        sun(x + half / 2f, y + h / 2f, 7.5f, dark ? Art.MUTED : Art.ON_CARD);
        moon(x + half + half / 2f, y + h / 2f, 7.5f, dark ? Art.ON_CARD : Art.MUTED, dark ? Art.CARD_FILL : Art.TEAL_PALE);
    }

    void themeBtn(float cx, float cy) {
        g.circle(cx, cy, 17, Art.BTN);
        g.ring(cx, cy, 17, Art.LINE, 1.2f);
        if (dark) moon(cx, cy, 8f, Art.TEAL, Art.BTN);
        else sun(cx, cy, 8f, Art.TEAL);
    }

    void marker(float cx, float cy, float r0, int num) {
        float r = Math.min(r0, 13.5f);
        g.circle(cx, cy, r, Art.GOLD);
        g.circle(cx, cy, r - 1.5f, Art.PAPER);
        g.ring(cx, cy, r - 3.4f, Art.GOLD_L, 0.9f);
        String s = ar(num);
        float fs = s.length() >= 3 ? 8.2f : 10.5f;
        g.ktextC(s, cx, cy + fs * 0.36f, fs, Art.TEAL);
    }

    void pill(float x, float y, float w, float h, String label, boolean on) {
        g.rrect(x, y, w, h, h / 2, on ? Art.TEAL_PALE : Art.BTN);
        g.frame(x, y, w, h, h / 2, on ? Art.TEAL_L : Art.LINE, 1.2f);
        g.ktextC(label, x + w / 2, y + h / 2 + 5, 13, on ? Art.TEAL : Art.MUTED);
    }

    // ---------------------------------------------------------------- integrity screen
    void drawCheck() {
        float top = iT();
        Quran.Report r = report;
        float bh = top + BAR;
        float sy = bh - checkScroll;
        g.c.save();
        g.c.clipRect(0, bh, Px.VW, Px.VH);
        float cx = Px.VW / 2f;
        float y = sy + 16;
        boolean ok = r != null && r.allOk();
        float e = ease(clamp(checkT / 0.6f, 0, 1));
        g.circle(cx, y + 40, 38 * e + 0.01f, ok ? Art.TEAL_PALE : Art.RED_PALE);
        g.ring(cx, y + 40, 38 * e + 0.01f, ok ? Art.TEAL_L : Art.RED, 2.2f);
        if (ok && e > 0.5f) {
            g.line(cx - 15, y + 41, cx - 4, y + 52, Art.TEAL, 5f);
            g.line(cx - 4, y + 52, cx + 17, y + 28, Art.TEAL, 5f);
        }
        g.ktextC(ok ? "النص سليم ومطابق" : "يوجد اختلاف في النص", cx, y + 106, 20, ok ? Art.TEAL : Art.RED);
        float ry = y + 130;
        if (r != null) {
            ry = line(ry, "عدد الآيات", ar(r.total) + " من " + ar(Meta.TOTAL), r.totalOk);
            ry = line(ry, "عدد السور", ar(r.surahs) + " من ١١٤", r.surahs == 114);
            ry = line(ry, "عدد آيات كل سورة", ar(r.surahsOk) + " من ١١٤", r.surahsOk == 114);
            ry = line(ry, "بداية كل سورة في موضعها", ar(r.boundaryOk) + " من ١١٤", r.boundaryOk == 114);
            ry = line(ry, "بصمة ملف النص", r.shaOk ? "مطابقة" : "غير مطابقة", r.shaOk);
            g.atextC(Quran.sha.substring(0, 32), cx, ry + 16, 9.5f, Art.MUTED);
            g.atextC(Quran.sha.substring(32), cx, ry + 30, 9.5f, Art.MUTED);
            ry += 44;
        }
        g.textC("يقارن التطبيق نص المصحف المرفق ببصمة وأعداد مضمّنة وقت البناء.", cx, ry + 14, 10, Art.MUTED);
        g.textC("أي تغيير في الملف يظهر هنا.", cx, ry + 30, 10, Art.MUTED);
        float by = ry + 52;
        chkY = by;
        pill(cx - 80, by, 160, 38, "إعادة الفحص", true);
        g.c.restore();
        g.rect(0, 0, Px.VW, bh, Art.CREAM);
        Art.pattern(g, 0, 0, Px.VW, bh, 0x12C8A24A, 44);
        g.rect(0, bh - 1, Px.VW, 1, Art.LINE);
        g.ktextC("سلامة النص", cx, top + 33, 18, Art.TEAL);
        g.line(Px.VW - 28, top + 19, Px.VW - 20, top + 27, Art.GOLD_D, 2.2f);
        g.line(Px.VW - 20, top + 27, Px.VW - 28, top + 35, Art.GOLD_D, 2.2f);
        g.rect(0, 0, Px.VW, top, Art.CREAM);
    }

    float line(float y, String label, String val, boolean ok) {
        g.rrect(16, y, Px.VW - 32, 40, 12, Art.PAPER);
        g.frame(16, y, Px.VW - 32, 40, 12, Art.LINE, 1f);
        g.ktextR(label, Px.VW - 30, y + 25, 12.5f, Art.INK);
        g.ktextC(val, 80, y + 25, 12.5f, ok ? Art.TEAL : Art.RED);
        return y + 48;
    }
}
