package com.mdibrahim.mwifi;

import android.graphics.Canvas;
import android.graphics.Typeface;
import java.util.ArrayList;

public class Ui {
    public interface Store { int getInt(String k, int d); void putInt(String k, int v); }
    public interface Host { void vibrate(int ms); void openUrl(String u); void copy(String label, String text); }
    public interface ScanListener { void progress(String phase, float p); void done(ArrayList<Dev> devs); void error(String msg); }
    public interface Backend {
        Own own();
        String gatewayIp();
        void scan(ScanListener l);
        void cancel();
    }

    public static class Own { public String ip, gate, ssid; public int rssi = -127, link = 0; }
    public static class Dev {
        public String ip, mac, vendor, host, type;
        public boolean self, gate;
        public int cat;
    }

    static final int BG = 0xFFFFFDF7, CARD = 0xFFF8F3E6, TEAL = 0xFF0E5A4F, TEAL_D = 0xFF093E37,
            GOLD = 0xFFC8A24A, GOLD_D = 0xFFA98734, INK = 0xFF22302B, GRAY = 0xFF7A857F, LINE = 0x1A0E5A4F,
            RED = 0xFFB3402F, WHITE = 0xFFFFFFFF, DIM = 0x99FFFFFF;
    static final float ROW = 68f, MARGIN = 18f;

    public final Px g = new Px();
    public int W = 0, H = 0;
    int insT = 0, insB = 0;
    float t;
    float introT = 0;

    Backend backend; Store store; Host host;
    Own own;
    ArrayList<Dev> devs = new ArrayList<Dev>();
    int phase = 0;                          // 0 idle, 1 scanning, 2 done, 3 error
    String phaseText = "", errorText = "";
    float prog = 0;
    float scroll = 0, vel = 0;
    float downX, downY, lastY; long lastT; boolean moved;
    int pressRow = -1; float pressT = 0;
    Dev sel;                                // open details sheet
    float sheetT = 0;                       // 0 closed .. 1 open
    boolean blockInfo = false;
    long lastScan = 0;

    public Ui(Store s, Host h) { store = s; host = h; }
    public void setBackend(Backend b) { backend = b; }

    public void setFonts(Typeface body, Typeface bodyBold, Typeface kufi, Typeface kufiReg, Typeface display) {
        g.naskh = body; g.naskhBold = bodyBold; g.kufi = kufi; g.kufiReg = kufiReg; g.amiri = display;
        g.txt.setTypeface(body == null ? Typeface.DEFAULT : body);
        g.txtK.setTypeface(kufi == null ? Typeface.DEFAULT_BOLD : kufi);
        g.txtA.setTypeface(display == null ? Typeface.DEFAULT : display);
    }

    public void resize(int w, int h) { W = w; H = h; }
    public void setInsets(int top, int bottom) { insT = top; insB = bottom; }
    float iT() { return insT / (g.zoom <= 0 ? 1f : g.zoom); }
    float iB() { return insB / (g.zoom <= 0 ? 1f : g.zoom); }
    static float clamp(float v, float a, float b) { return v < a ? a : (v > b ? b : v); }
    boolean inBox(float x, float y, float bx, float by, float bw, float bh) { return x >= bx && x <= bx + bw && y >= by && y <= by + bh; }

    static String ar(int n) {
        char[] d = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};
        String s = Integer.toString(n);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? d[c - '0'] : c);
        }
        return b.toString();
    }
    static String arF(float f) {
        String s = String.format(java.util.Locale.US, "%.0f", f);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? (char) ('٠' + c - '0') : c);
        }
        return b.toString();
    }

    public void restore() {
        phase = 0; devs.clear(); sel = null; sheetT = 0; blockInfo = false;
        refreshOwn();
    }

    public void save() {}

    public void refreshOwn() { if (backend != null) own = backend.own(); }

    // ---------------------------------------------------------------- scanning
    public void startScan() {
        if (phase == 1 || backend == null) return;
        phase = 1; prog = 0; phaseText = "…"; errorText = "";
        sel = null; blockInfo = false;
        refreshOwn();
        backend.scan(new ScanListener() {
            public void progress(String ph, float p) {
                synchronized (Ui.this) { if (ph != null && !ph.isEmpty()) phaseText = ph; prog = p; }
            }
            public void done(ArrayList<Dev> ds) {
                synchronized (Ui.this) {
                    devs = ds; phase = 2; prog = 1; lastScan = System.currentTimeMillis();
                    refreshOwn();
                }
            }
            public void error(String msg) {
                synchronized (Ui.this) { phase = 3; errorText = msg; }
            }
        });
    }

    public void stopScan() { if (backend != null) backend.cancel(); }

    // ---------------------------------------------------------------- layout metrics
    float heroH() { return iT() + 150; }
    float ownCardY() { return heroH() + 4; }
    float ownCardH() { return own != null ? (own.ssid != null ? 126 : 108) : 0; }
    float scanBtnY() { return ownCardY() + ownCardH() + 14; }
    float listHeadY() { return scanBtnY() + 64 + (phase == 1 ? 34 : 0); }
    float listY() { return listHeadY() + 40; }
    float contentH() {
        float h = listY();
        if (phase == 2) h += devs.size() * ROW + 120;
        else h += 120;
        return h + iB() + 40;
    }
    float maxScroll() { return Math.max(0, contentH() - Px.VH); }

    // ---------------------------------------------------------------- input
    public void touch(int action, float sx, float sy) {
        float z = g.zoom <= 0 ? 1f : g.zoom;
        float x = sx / z, y = sy / z;
        long now = System.currentTimeMillis();
        if (action == 0) {
            downX = x; downY = lastY = y; moved = false; vel = 0; lastT = now;
        } else if (action == 1) {
            float dy = y - lastY;
            if (Math.abs(y - downY) > 7) moved = true;
            if (moved && sheetT <= 0.01f) {
                scroll = clamp(scroll - dy, 0, maxScroll());
                float dt = Math.max(1, now - lastT) / 1000f;
                vel = -dy / dt;
            }
            lastY = y; lastT = now;
        } else if (action == 2) {
            if (!moved) tap(x, y);
            else if (System.currentTimeMillis() - lastT > 120) vel = 0;
        }
    }

    void tap(float x, float y) {
        if (sheetT > 0.5f && sel != null) { tapSheet(x, y); return; }
        float yy = y + scroll;
        // scan button
        if (inBox(x, yy, MARGIN, scanBtnY(), Px.VW - 2 * MARGIN, 50)) {
            if (phase != 1) { host.vibrate(10); startScan(); }
            return;
        }
        // device rows
        if (phase == 2 && yy >= listY()) {
            int i = (int) ((yy - listY()) / ROW);
            if (i >= 0 && i < devs.size()) {
                pressRow = i; pressT = 0.22f;
                sel = devs.get(i); blockInfo = false;
                host.vibrate(8);
            }
        }
    }

    void tapSheet(float x, float y) {
        float ph = sheetH();
        float top = Px.VH - ph;
        if (y < top) { sel = null; return; }                     // scrim tap closes
        float bx = MARGIN, bw = Px.VW - 2 * MARGIN;
        if (!blockInfo) {
            if (inBox(x, y, bx, top + ph - 132, bw, 44)) {
                if (!sel.gate && !sel.self) { blockInfo = true; host.vibrate(8); }
                return;
            }
            if (inBox(x, y, bx, top + ph - 74, bw, 44)) { sel = null; return; }
        } else {
            if (inBox(x, y, bx, top + ph - 156, bw, 44)) {
                String gw = backend != null ? backend.gatewayIp() : null;
                if (gw != null) host.openUrl("http://" + gw + "/");
                return;
            }
            if (inBox(x, y, bx, top + ph - 100, bw, 44)) {
                if (sel.mac != null) host.copy("MAC", sel.mac);
                return;
            }
            if (inBox(x, y, bx, top + ph - 46, bw, 40)) { blockInfo = false; return; }
        }
    }

    float sheetH() { return (blockInfo ? 470 : 400) + iB(); }

    public boolean onBack() {
        if (blockInfo) { blockInfo = false; return true; }
        if (sel != null) { sel = null; return true; }
        return false;
    }

    // ---------------------------------------------------------------- frame
    public void update(float dt) {
        t += dt;
        if (introT > 0) introT = Math.max(0, introT - dt);
        if (pressT > 0) pressT = Math.max(0, pressT - dt);
        if (Math.abs(vel) > 4 && sheetT <= 0.01f) {
            scroll = clamp(scroll + vel * dt, 0, maxScroll());
            vel *= Math.pow(0.02, dt);
            if (scroll == 0 || scroll == maxScroll()) vel = 0;
        } else vel = 0;
        float target = sel != null ? 1f : 0f;
        sheetT += (target - sheetT) * Math.min(1, dt * 10);
        if (sheetT < 0.01f && sel == null) sheetT = 0;
    }

    // ---------------------------------------------------------------- render
    public void render(Canvas c) {
        g.begin(c, W, H);
        g.rect(0, 0, Px.VW, Px.VH, BG);
        float sy = -scroll;

        drawHero(sy);
        drawOwnCard(sy);
        drawScanButton(sy);
        if (phase == 2) drawList(sy);
        else if (phase == 3) {
            g.ktextC("فيه مشكلة", Px.VW / 2f, listY() + 40, 17, RED);
            g.textC(errorText, Px.VW / 2f, listY() + 66, 15, GRAY);
        }
        drawFooter(sy);
        if (sheetT > 0.003f) drawSheet();
        g.end();
    }

    void drawHero(float sy) {
        float top = iT() + sy;
        float cx = Px.VW / 2f;
        // wifi arcs glyph
        float cy = top + 58;
        g.circle(cx, cy + 22, 6, TEAL);
        for (int i = 1; i <= 3; i++) {
            float r = 16 + i * 15;
            g.arc(cx, cy + 22, r, -155, 130, i == 3 ? GOLD : TEAL, 5f);
        }
        g.atextC("M wifi", cx, top + 118, 30, TEAL_D);
        g.ktextC("اعرف مين متصل بالراوتر", cx, top + 142, 15, GRAY);
    }

    void drawOwnCard(float sy) {
        if (own == null) return;
        float y = ownCardY() + sy;
        float ch = ownCardH() - 8;
        g.rrect(MARGIN, y, Px.VW - 2 * MARGIN, ch, 16, CARD);
        g.frame(MARGIN, y, Px.VW - 2 * MARGIN, ch, 16, LINE, 1.2f);
        g.ktextR(own.ssid != null ? "جهازك على شبكة " + own.ssid : "جهازك", Px.VW - MARGIN - 14, y + 24, 15, TEAL);
        g.atextR(own.ip, Px.VW - MARGIN - 14, y + 46, 15, INK);
        g.textR("عنوان IP", Px.VW - MARGIN - 96, y + 46, 12.5f, GRAY);
        if (own.rssi > -120) {
            String q = NetCore.signalQuality(own.rssi);
            g.textR("الإشارة " + q, Px.VW - MARGIN - 14, y + 68, 12.5f, GRAY);
            g.atextR(own.rssi + " dBm", Px.VW - MARGIN - 26 - g.width("الإشارة " + q, 12.5f), y + 68, 12.5f, GRAY);
            float d = NetCore.distFromRssi(own.rssi);
            g.textR("المسافة من الراوتر تقريبًا " + arF(d) + " متر", Px.VW - MARGIN - 14, y + 88, 12.5f, GRAY);
        }
        // small signal bars, left side
        int bars = own.rssi > -120 ? (own.rssi >= -50 ? 4 : own.rssi >= -60 ? 3 : own.rssi >= -70 ? 2 : 1) : 0;
        for (int i = 0; i < 4; i++) {
            float bh = 8 + i * 6;
            g.rrect(MARGIN + 16 + i * 11, y + 74 - bh, 7, bh, 2, i < bars ? TEAL : 0x22000000 + (TEAL & 0x00FFFFFF));
        }
    }

    void drawScanButton(float sy) {
        float y = scanBtnY() + sy;
        boolean busy = phase == 1;
        g.rrect(MARGIN, y, Px.VW - 2 * MARGIN, 50, 25, busy ? TEAL_D : TEAL);
        if (busy) {
            float cx = Px.VW - MARGIN - 34, cy = y + 25;
            g.ring(cx, cy, 11, DIM, 2.5f);
            g.arc(cx, cy, 11, (t * 240) % 360, 70, GOLD, 2.5f);
            g.ktextC(phaseText, Px.VW / 2f - 10, y + 31, 15, WHITE);
            // progress bar under
            g.rrect(MARGIN, y + 58, Px.VW - 2 * MARGIN, 5, 2.5f, 0x22000000 + (TEAL & 0x00FFFFFF));
            g.rrect(MARGIN, y + 58, (Px.VW - 2 * MARGIN) * clamp(prog, 0.03f, 1), 5, 2.5f, GOLD);
        } else {
            g.ktextC(phase == 2 ? "إعادة الفحص" : "فحص الشبكة", Px.VW / 2f, y + 31, 17, WHITE);
        }
    }

    void drawList(float sy) {
        float hy = listHeadY() + sy;
        int n = devs.size();
        g.ktextR(n == 0 ? "مفيش أجهزة ظاهرة" : "الأجهزة على الشبكة: " + ar(n), Px.VW - MARGIN, hy + 16, 16, TEAL_D);
        g.textR("النوع والماركة تخمين من عنوان MAC", Px.VW - MARGIN, hy + 34, 11, GRAY);
        float y = listY() + sy;
        for (int i = 0; i < n; i++) {
            Dev d = devs.get(i);
            float ry = y + i * ROW;
            if (ry + ROW < -10 || ry > Px.VH + 10) continue;
            int cardCol = (pressRow == i && pressT > 0) ? 0xFFEFE6D2 : CARD;
            g.rrect(MARGIN, ry, Px.VW - 2 * MARGIN, ROW - 8, 13, cardCol);
            g.frame(MARGIN, ry, Px.VW - 2 * MARGIN, ROW - 8, 13, LINE, 1f);
            drawDevIcon(MARGIN + 14 + 15, ry + (ROW - 8) / 2f, d);
            String title = d.self ? "جهازك" : (d.gate ? "الراوتر" : (d.vendor != null ? d.vendor : (d.host != null ? d.host : "جهاز مجهول")));
            g.textFitR(title, Px.VW - MARGIN - 46, ry + 26, 15, 200, INK);
            g.textFitR(d.type, Px.VW - MARGIN - 46, ry + 44, 12, 130, GRAY);
            g.atextR(d.ip, Px.VW - MARGIN - 46, ry + 58, 11.5f, GOLD_D);
        }
    }

    void drawDevIcon(float cx, float cy, Dev d) {
        int col = d.gate ? GOLD_D : TEAL;
        switch (d.cat) {
            case NetCore.CAT_PHONE:
                g.frame(cx - 7, cy - 12, 14, 24, 3, col, 2f);
                g.line(cx - 3, cy + 8, cx + 3, cy + 8, col, 2f);
                break;
            case NetCore.CAT_COMPUTER:
                g.frame(cx - 11, cy - 9, 22, 14, 2, col, 2f);
                g.line(cx - 7, cy + 9, cx + 7, cy + 9, col, 2.5f);
                break;
            case NetCore.CAT_TV:
                g.frame(cx - 12, cy - 8, 24, 15, 2, col, 2f);
                g.line(cx, cy + 7, cx, cy + 11, col, 2f);
                g.line(cx - 5, cy + 11, cx + 5, cy + 11, col, 2f);
                break;
            case NetCore.CAT_ROUTER:
                g.frame(cx - 12, cy - 2, 24, 11, 3, col, 2f);
                g.line(cx + 7, cy - 2, cx + 10, cy - 12, col, 2f);
                g.circle(cx + 10, cy - 13, 1.8f, col);
                g.circle(cx - 6, cy + 3.5f, 1.6f, col);
                g.circle(cx, cy + 3.5f, 1.6f, col);
                break;
            case NetCore.CAT_IOT:
                g.ring(cx, cy, 9, col, 2f);
                g.circle(cx, cy, 3, col);
                break;
            default:
                g.ring(cx, cy, 10, col, 2f);
                g.ktextC("؟", cx, cy + 5, 14, col);
        }
    }

    void drawFooter(float sy) {
        float fy = contentH() - iB() - 30 + sy;
        g.atextC("Designed by Mohamed Ibrahim © 2027", Px.VW / 2f, fy, 11, GRAY);
    }

    // ---------------------------------------------------------------- sheet
    void drawSheet() {
        float a = sheetT;
        g.p.setStyle(android.graphics.Paint.Style.FILL);
        g.p.setColor(0x66000000);
        g.p.setAlpha((int) (0x66 * a));
        g.c.drawRect(0, 0, Px.VW, Px.VH, g.p);
        g.p.setAlpha(255);
        float ph = sheetH();
        float top = Px.VH - ph * a;
        g.rrect(0, top, Px.VW, ph + 24, 22, BG);
        g.rrect(Px.VW / 2f - 22, top + 10, 44, 4.5f, 2.2f, 0x33000000);
        if (sel == null) return;
        float y = top + 34;
        if (!blockInfo) drawSheetInfo(y, ph); else drawSheetBlock(y, ph);
    }

    void drawSheetInfo(float y, float ph) {
        Dev d = sel;
        float rx = Px.VW - MARGIN - 6;
        String title = d.self ? "جهازك" : (d.gate ? "الراوتر" : (d.vendor != null ? d.vendor : "جهاز مجهول"));
        g.ktextR(title, rx, y + 6, 19, TEAL_D);
        y += 26;
        y = field(rx, y, "النوع (تخمين)", d.type, false);
        y = field(rx, y, "الماركة", d.vendor != null ? d.vendor : "غير معروفة", d.vendor != null && !d.vendor.startsWith("عنوان"));
        y = field(rx, y, "عنوان IP", d.ip, true);
        y = field(rx, y, "عنوان MAC", d.mac != null ? d.mac : "مش متاح", true);
        if (d.host != null) y = field(rx, y, "اسم الجهاز", d.host, true);
        if (d.mac != null && NetCore.locallyAdministered(d.mac) && d.vendor == null)
            { g.textR("الجهاز مخفي عنوانه الحقيقي (Private MAC)", rx, y + 16, 11.5f, GRAY); y += 22; }
        // block button
        float by = Px.VH - iB() - 132 + (ph * (1 - sheetT));
        g.rrect(MARGIN, by, Px.VW - 2 * MARGIN, 44, 22, d.gate || d.self ? 0xFF9AA39E : RED);
        g.ktextC("حظر الجهاز من الشبكة", Px.VW / 2f, by + 28, 16, WHITE);
        g.rrect(MARGIN, by + 58, Px.VW - 2 * MARGIN, 44, 22, 0x00000000);
        g.frame(MARGIN, by + 58, Px.VW - 2 * MARGIN, 44, 22, TEAL, 1.6f);
        g.ktextC("إغلاق", Px.VW / 2f, by + 58 + 28, 15, TEAL);
    }

    float field(float rx, float y, String label, String value, boolean latin) {
        g.textR(label, rx, y + 16, 12.5f, GRAY);
        if (latin) g.atextR(value, rx - g.width(label, 12.5f) - 14, y + 16, 14, INK);
        else g.textFitR(value, rx - g.width(label, 12.5f) - 14, y + 16, 14, INK, 170);
        g.line(MARGIN + 6, y + 28, rx, y + 28, LINE, 1f);
        return y + 34;
    }

    void drawSheetBlock(float y, float ph) {
        Dev d = sel;
        float rx = Px.VW - MARGIN - 6;
        g.ktextR("حظر " + (d.vendor != null ? d.vendor : d.ip), rx, y + 6, 18, TEAL_D);
        y += 30;
        String[] lines = g.wrap("الحظر النهائي مش بيحصل من تطبيق لوحده، أندرويد مش بيدي صلاحية طرد جهاز من الراوتر. الطريقة المضمونة: افتح صفحة الراوتر من الزرار اللي تحت، سجل دخولك، ودور على الجهاز ده بعنوان الـ MAC في قائمة الأجهزة المتصلة واعمله حظر (Block).", 13.5f, Px.VW - 2 * MARGIN - 12);
        for (String ln : lines) { g.textR(ln, rx, y + 14, 13.5f, INK); y += 21; }
        y += 8;
        if (d.mac != null) {
            g.textR("عنوان MAC:", rx, y + 14, 12.5f, GRAY);
            g.atextR(d.mac, rx - 92, y + 14, 14, GOLD_D);
            y += 26;
        }
        float by = Px.VH - iB() - 156 + (ph * (1 - sheetT));
        g.rrect(MARGIN, by, Px.VW - 2 * MARGIN, 44, 22, TEAL);
        g.ktextC("فتح صفحة الراوتر", Px.VW / 2f, by + 28, 16, WHITE);
        g.rrect(MARGIN, by + 56, Px.VW - 2 * MARGIN, 44, 22, 0x00000000);
        g.frame(MARGIN, by + 56, Px.VW - 2 * MARGIN, 44, 22, GOLD_D, 1.6f);
        g.ktextC("نسخ عنوان MAC", Px.VW / 2f, by + 56 + 28, 15, GOLD_D);
        g.ktextC("رجوع", Px.VW / 2f, by + 112 + 26, 14, GRAY);
    }
}
