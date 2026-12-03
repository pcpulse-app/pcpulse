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
    static String titleOf(Dev d) {
        if (d.self) return "Your device";
        if (d.gate) return "Router";
        if (d.model != null) return d.model;
        if (d.vendor != null) return d.vendor;
        if (d.host != null) return d.host;
        return "Unknown device";
    }

    public static class Dev {
        public String ip, mac, vendor, host, model, type;
        public boolean self, gate;
        public int cat;
    }

    static final int BG = 0xFFFFFFFF, CARD = 0xFFF7F7F7, TEAL = 0xFFD32F2F, TEAL_D = 0xFF9A1F1F,
            GOLD = 0xFFD32F2F, GOLD_D = 0xFF9A1F1F, INK = 0xFF111111, GRAY = 0xFF5A5A5A, LINE = 0x1A000000,
            RED = 0xFFD32F2F, WHITE = 0xFFFFFFFF, DIM = 0x99FFFFFF;
    static final float ROW = 68f, MARGIN = 18f;

    public final Px g = new Px();
    public int W = 0, H = 0;
    int insT = 0, insB = 0;
    float t;

    Backend backend; Store store; Host host;
    Own own;
    ArrayList<Dev> devs = new ArrayList<Dev>();
    int phase = 0;                          // 0 idle, 1 scanning, 2 done, 3 error
    String phaseText = "", errorText = "";
    float prog = 0;
    float scroll = 0, vel = 0;
    float downX, downY, lastY; long lastT; boolean moved;
    int pressRow = -1; float pressT = 0;
    Dev sel;
    float sheetT = 0;
    boolean blockInfo = false;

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

    // one face for everything: Amiri carries both scripts
    void T(String s, float x, float y, float sz, int col) { g.atextL(s, x, y, sz, col); }
    void TC(String s, float cx, float y, float sz, int col) { g.atextC(s, cx, y, sz, col); }
    void TR(String s, float x, float y, float sz, int col) { g.atextR(s, x, y, sz, col); }
    void TF(String s, float x, float y, float sz, float maxW, int col) {
        float z = sz;
        while (z > 8f && g.awidth(s, z) > maxW) z -= 0.25f;
        g.atextL(s, x, y, z, col);
    }

    public void restore() { phase = 0; devs.clear(); sel = null; sheetT = 0; blockInfo = false; refreshOwn(); }
    public void save() {}
    public void refreshOwn() { if (backend != null) own = backend.own(); }

    public void startScan() {
        if (phase == 1 || backend == null) return;
        phase = 1; prog = 0; phaseText = "Starting…"; errorText = "";
        sel = null; blockInfo = false;
        refreshOwn();
        backend.scan(new ScanListener() {
            public void progress(String ph, float p) { synchronized (Ui.this) { if (ph != null && !ph.isEmpty()) phaseText = ph; prog = p; } }
            public void done(ArrayList<Dev> ds) { synchronized (Ui.this) { devs = ds; phase = 2; prog = 1; refreshOwn(); } }
            public void error(String msg) { synchronized (Ui.this) { phase = 3; errorText = msg; } }
        });
    }

    public void stopScan() { if (backend != null) backend.cancel(); }

    // ---------------------------------------------------------------- layout
    float heroH() { return iT() + 150; }
    float ownCardY() { return heroH() + 4; }
    float ownCardH() { return own != null ? (own.ssid != null ? 126 : 108) : 0; }
    float scanBtnY() { return ownCardY() + ownCardH() + 14; }
    float listHeadY() { return scanBtnY() + 64 + (phase == 1 ? 34 : 0); }
    float listY() { return listHeadY() + 40; }
    float contentH() {
        float h = listY();
        h += (phase == 2) ? devs.size() * ROW + 120 : 120;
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
        if (inBox(x, yy, MARGIN, scanBtnY(), Px.VW - 2 * MARGIN, 50)) {
            if (phase != 1) { host.vibrate(10); startScan(); }
            return;
        }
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
        if (y < top) { sel = null; return; }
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
                if (sel.mac != null) host.copy("MAC address", sel.mac);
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

    public void render(Canvas c) {
        g.begin(c, W, H);
        g.rect(0, 0, Px.VW, Px.VH, BG);
        float sy = -scroll;
        drawHero(sy);
        drawOwnCard(sy);
        drawScanButton(sy);
        if (phase == 2) drawList(sy);
        else if (phase == 3) {
            TC("Scan failed", Px.VW / 2f, listY() + 40, 17, RED);
            TC(errorText, Px.VW / 2f, listY() + 66, 15, GRAY);
        }
        drawFooter(sy);
        if (sheetT > 0.003f) drawSheet();
        g.end();
    }

    void drawHero(float sy) {
        float top = iT() + sy;
        float cx = Px.VW / 2f;
        float cy = top + 58;
        g.circle(cx, cy + 22, 6, TEAL);
        for (int i = 1; i <= 3; i++) {
            float r = 16 + i * 15;
            g.arc(cx, cy + 22, r, -155, 130, i == 3 ? GOLD : TEAL, 5f);
        }
        TC("M wifi", cx, top + 118, 30, INK);
        TC("See who's on your router", cx, top + 142, 14, GRAY);
    }

    void drawOwnCard(float sy) {
        if (own == null) return;
        float y = ownCardY() + sy;
        float ch = ownCardH() - 8;
        float lx = MARGIN + 14;
        float rx = Px.VW - MARGIN - 14;
        g.rrect(MARGIN, y, Px.VW - 2 * MARGIN, ch, 16, CARD);
        g.frame(MARGIN, y, Px.VW - 2 * MARGIN, ch, 16, LINE, 1.2f);
        TF(own.ssid != null ? "Your device on " + own.ssid : "Your device", lx, y + 24, 15, Px.VW - 2 * MARGIN - 60, INK);
        // label left, value right on the same line
        T("IP address", lx, y + 46, 12.5f, GRAY);
        TR(own.ip, rx, y + 46, 14, INK);
        if (own.rssi > -120) {
            T("Signal", lx, y + 68, 12.5f, GRAY);
            TR(NetCore.signalQuality(own.rssi), rx, y + 68, 13, INK);
            float d = NetCore.distFromRssi(own.rssi);
            T("Distance to router", lx, y + 88, 12.5f, GRAY);
            TR("~ " + Math.round(d) + " m", rx, y + 88, 13, INK);
        }
    }

    void drawScanButton(float sy) {
        float y = scanBtnY() + sy;
        boolean busy = phase == 1;
        g.rrect(MARGIN, y, Px.VW - 2 * MARGIN, 50, 25, busy ? TEAL_D : TEAL);
        if (busy) {
            float cx = MARGIN + 34, cy = y + 25;
            g.ring(cx, cy, 11, DIM, 2.5f);
            g.arc(cx, cy, 11, (t * 240) % 360, 70, WHITE, 2.5f);
            TC(phaseText, Px.VW / 2f + 12, y + 31, 15, WHITE);
            g.rrect(MARGIN, y + 58, Px.VW - 2 * MARGIN, 5, 2.5f, 0x22000000 + (TEAL & 0x00FFFFFF));
            g.rrect(MARGIN, y + 58, (Px.VW - 2 * MARGIN) * clamp(prog, 0.03f, 1), 5, 2.5f, RED);
        } else {
            TC(phase == 2 ? "Scan again" : "Scan network", Px.VW / 2f, y + 31, 17, WHITE);
        }
    }

    void drawList(float sy) {
        float hy = listHeadY() + sy;
        int n = devs.size();
        TF(n == 0 ? "No devices found" : "Devices on network: " + n, MARGIN, hy + 16, 16, Px.VW - 2 * MARGIN, INK);
        T("Type, brand and model are guesses, not read from the device", MARGIN, hy + 34, 11, GRAY);
        float y = listY() + sy;
        for (int i = 0; i < n; i++) {
            Dev d = devs.get(i);
            float ry = y + i * ROW;
            if (ry + ROW < -10 || ry > Px.VH + 10) continue;
            int cardCol = (pressRow == i && pressT > 0) ? 0xFFEDEBEB : CARD;
            g.rrect(MARGIN, ry, Px.VW - 2 * MARGIN, ROW - 8, 13, cardCol);
            g.frame(MARGIN, ry, Px.VW - 2 * MARGIN, ROW - 8, 13, LINE, 1f);
            drawDevIcon(MARGIN + 15 + 15, ry + (ROW - 8) / 2f, d);
            float tx = MARGIN + 15 + 38;
            float maxW = Px.VW - tx - MARGIN - 12;
            String title = titleOf(d);
            TF(title, tx, ry + 24, 15, maxW, INK);
            TF(d.self && d.model != null ? d.model : (d.gate ? "Your router" : d.type), tx, ry + 41, 12, maxW, GRAY);
            TR(d.ip, Px.VW - MARGIN - 12, ry + 56, 11.5f, INK);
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
                TC("?", cx, cy + 5, 14, col);
        }
    }

    void drawFooter(float sy) {
        float fy = contentH() - iB() - 30 + sy;
        TC("Designed by Mohamed Ibrahim © 2027", Px.VW / 2f, fy, 11.5f, GRAY);
    }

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
        float lx = MARGIN + 6;
        String title = titleOf(d);
        TF(title, lx, y + 6, 19, Px.VW - 2 * MARGIN - 12, INK);
        y += 26;
        y = field(lx, y, "Type (guess)", d.type);
        if (d.model != null) y = field(lx, y, "Model (guess)", d.model);
        y = field(lx, y, "Brand", d.vendor != null ? d.vendor : "Unknown");
        y = field(lx, y, "IP address", d.ip);
        y = field(lx, y, "MAC address", d.mac != null ? d.mac : "Not available");
        if (d.host != null) y = field(lx, y, "Device name", d.host);
        if (d.mac != null && NetCore.locallyAdministered(d.mac) && d.vendor == null) {
            T("This device hides its real address (private MAC)", lx, y + 16, 11.5f, GRAY);
            y += 22;
        }
        float by = Px.VH - iB() - 132 + (ph * (1 - sheetT));
        g.rrect(MARGIN, by, Px.VW - 2 * MARGIN, 44, 22, d.gate || d.self ? 0xFF9AA39E : RED);
        TC("Block this device", Px.VW / 2f, by + 28, 16, WHITE);
        g.rrect(MARGIN, by + 58, Px.VW - 2 * MARGIN, 44, 22, 0x00000000);
        g.frame(MARGIN, by + 58, Px.VW - 2 * MARGIN, 44, 22, TEAL, 1.6f);
        TC("Close", Px.VW / 2f, by + 58 + 28, 15, TEAL);
    }

    String[] wrapA(String s, float size, float maxW) {
        String[] words = s.split(" ");
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        for (String w : words) {
            String cand = cur.length() == 0 ? w : cur + " " + w;
            if (g.awidth(cand, size) <= maxW || cur.length() == 0) { cur.setLength(0); cur.append(cand); }
            else { out.add(cur.toString()); cur.setLength(0); cur.append(w); }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out.toArray(new String[0]);
    }

    float field(float lx, float y, String label, String value) {
        T(label, lx, y + 16, 12.5f, GRAY);
        TR(value, Px.VW - MARGIN - 6, y + 16, 14, INK);
        g.line(lx, y + 28, Px.VW - MARGIN - 6, y + 28, LINE, 1f);
        return y + 34;
    }

    void drawSheetBlock(float y, float ph) {
        Dev d = sel;
        float lx = MARGIN + 6;
        TF("Block " + (d.vendor != null ? d.vendor : d.ip), lx, y + 6, 18, Px.VW - 2 * MARGIN - 12, INK);
        y += 30;
        String[] lines = wrapA("A phone can't kick a device off the network by itself. Real blocking happens in the router. Open the router page below, sign in, find this device by its MAC address in the connected devices list and block it there.", 13.5f, Px.VW - 2 * MARGIN - 12);
        for (String ln : lines) { T(ln, lx, y + 14, 13.5f, INK); y += 21; }
        y += 8;
        if (d.mac != null) {
            T("MAC address", lx, y + 14, 12.5f, GRAY);
            TR(d.mac, Px.VW - MARGIN - 6, y + 14, 14, INK);
            y += 26;
        }
        float by = Px.VH - iB() - 156 + (ph * (1 - sheetT));
        g.rrect(MARGIN, by, Px.VW - 2 * MARGIN, 44, 22, TEAL);
        TC("Open router page", Px.VW / 2f, by + 28, 16, WHITE);
        g.rrect(MARGIN, by + 56, Px.VW - 2 * MARGIN, 44, 22, 0x00000000);
        g.frame(MARGIN, by + 56, Px.VW - 2 * MARGIN, 44, 22, GOLD_D, 1.6f);
        TC("Copy MAC address", Px.VW / 2f, by + 56 + 28, 15, GOLD_D);
        TC("Back", Px.VW / 2f, by + 112 + 26, 14, GRAY);
    }
}
