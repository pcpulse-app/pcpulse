package com.mdibrahim.minvoice;

import android.graphics.Canvas;
import android.graphics.Typeface;

import java.util.ArrayList;

public class Ui {
    public interface Host {
        void vibrate(int ms);
        void text(String title, String value, boolean multiline, TextCb cb);
        void item(String desc, String qty, String unit, ItemCb cb);
        void date(long ms, DateCb cb);
        void sharePdf(Doc d, Biz b);
        void savePdf(Doc d, Biz b);
        void persist(String text);
        void toast(String s);
    }
    public interface TextCb { void on(String v); }
    public interface ItemCb { void on(String desc, String qty, String unit); }
    public interface DateCb { void on(long ms); }

    static final int BG = 0xFFFFFFFF, CARD = 0xFFF7F7F7, RED = 0xFFE42618, RED_D = 0xFF9E1A11,
            INK = 0xFF111111, GRAY = 0xFF6B6B6B, LINE = 0x1A000000, WHITE = 0xFFFFFFFF, TINT = 0xFFFDECEA;

    static final int HOME = 0, EDIT = 1, PREVIEW = 2, SETTINGS = 3;

    static final int ID_NONE = 0, ID_SETTINGS = 1, ID_NEW = 2, ID_BACK = 3, ID_SAVE = 4, ID_PREVIEW = 5,
            ID_SHARE = 6, ID_SAVEPDF = 7, ID_TYPE = 10, ID_NUMBER = 11, ID_DATE = 12, ID_CNAME = 13,
            ID_CPHONE = 14, ID_CADDR = 15, ID_ADDITEM = 16, ID_DISCOUNT = 17, ID_TAX = 18, ID_NOTES = 19,
            ID_SHEET_INV = 20, ID_SHEET_QUO = 21, ID_SHEET_CANCEL = 22, ID_DELETE = 23, ID_TOINV = 24,
            ID_PREVPAGE = 30, ID_NEXTPAGE = 31, ID_STATUS = 32,
            ID_DOC0 = 100, ID_ITEM0 = 200, ID_DEL0 = 300, ID_SET0 = 400;

    public android.graphics.Bitmap logo;
    public final Px g = new Px();
    final Pg page = new Pg();
    public int W = 0, H = 0;
    int insT = 0, insB = 0;
    float t;

    Host host;
    ArrayList<Doc> docs = new ArrayList<Doc>();
    Biz biz = new Biz();
    Doc cur;
    int curIndex = -1;
    int screen = HOME;
    int previewPage = 0;

    float scroll = 0, vel = 0, drawnMax = 0;
    float downX, downY, lastY; long lastT; boolean moved;
    int pressId = 0; float pressT = 0;
    float sheetT = 0;
    final ArrayList<float[]> hits = new ArrayList<float[]>();

    public Ui(Host h) { host = h; }

    public void setFonts(Typeface body, Typeface bold) {
        g.naskh = body; g.naskhBold = bold; g.amiri = bold;
        g.txt.setTypeface(body == null ? Typeface.DEFAULT : body);
        g.txtA.setTypeface(bold == null ? Typeface.DEFAULT_BOLD : bold);
        page.reg = body;
        page.bold = bold;
    }

    public void resize(int w, int h) { W = w; H = h; }
    public void setInsets(int top, int bottom) { insT = top; insB = bottom; }

    public void load(String text) { docs = Store.parse(text, biz); }

    float iT() { return insT / (g.zoom <= 0 ? 1f : g.zoom); }
    float iB() { return insB / (g.zoom <= 0 ? 1f : g.zoom); }

    // ---------------------------------------------------------------- text helpers
    void T(String s, float x, float y, float sz, int col) { g.atextL(s, x, y, sz, col); }
    void TR(String s, float x, float y, float sz, int col) { g.atextR(s, x, y, sz, col); }
    void TC(String s, float cx, float y, float sz, int col) { g.atextC(s, cx, y, sz, col); }
    void TF(String s, float x, float y, float sz, float maxW, int col) {
        float z = sz;
        while (z > 7f && g.awidth(s, z) > maxW) z -= 0.25f;
        g.atextL(s, x, y, z, col);
    }
    void TFR(String s, float x, float y, float sz, float maxW, int col) {
        float z = sz;
        while (z > 7f && g.awidth(s, z) > maxW) z -= 0.25f;
        g.atextR(s, x, y, z, col);
    }
    String[] wrap(String s, float sz, float maxW) {
        if (s == null) s = "";
        ArrayList<String> out = new ArrayList<String>();
        for (String para : s.split("\n")) {
            if (para.trim().isEmpty()) { out.add(""); continue; }
            StringBuilder line = new StringBuilder();
            for (String w : para.trim().split("\\s+")) {
                String cand = line.length() == 0 ? w : line + " " + w;
                if (g.awidth(cand, sz) <= maxW || line.length() == 0) {
                    line.setLength(0);
                    line.append(cand);
                } else {
                    out.add(line.toString());
                    line.setLength(0);
                    line.append(w);
                }
            }
            if (line.length() > 0) out.add(line.toString());
        }
        if (out.isEmpty()) out.add("");
        return out.toArray(new String[0]);
    }

    // ---------------------------------------------------------------- state
    public void save() { if (host != null) host.persist(Store.serialize(docs, biz)); }

    String nextNumber(int type) {
        int year = Integer.parseInt(new java.text.SimpleDateFormat("yyyy", java.util.Locale.US).format(new java.util.Date()));
        int n = type == Doc.QUOTE ? biz.nextQuote : biz.nextInvoice;
        String pre = type == Doc.QUOTE ? "QUO" : "INV";
        String pad = n < 10 ? "00" + n : (n < 100 ? "0" + n : "" + n);
        return pre + "-" + year + "-" + pad;
    }

    void newDoc(int type) {
        Doc d = new Doc();
        d.type = type;
        d.id = System.currentTimeMillis();
        d.number = nextNumber(type);
        d.taxPctX100 = 0;
        cur = d;
        curIndex = -1;
        screen = EDIT;
        scroll = 0; sheetT = 0;
    }

    void openDoc(int i) {
        if (i < 0 || i >= docs.size()) return;
        curIndex = i;
        cur = docs.get(i).copy();
        screen = EDIT;
        scroll = 0;
    }

    void commit() {
        if (cur == null) return;
        if (cur.items.isEmpty() && cur.clientName.trim().isEmpty()) {
            host.toast("Add a client name or an item first");
            return;
        }
        if (curIndex >= 0 && curIndex < docs.size()) {
            docs.set(curIndex, cur.copy());
        } else {
            docs.add(0, cur.copy());
            if (cur.type == Doc.QUOTE) biz.nextQuote++; else biz.nextInvoice++;
            curIndex = 0;
        }
        save();
        host.vibrate(12);
        screen = PREVIEW;
        previewPage = 0;
        scroll = 0;
    }

    void deleteDoc() {
        if (curIndex >= 0 && curIndex < docs.size()) {
            docs.remove(curIndex);
            save();
            host.toast("Deleted");
        }
        cur = null; curIndex = -1;
        screen = HOME; scroll = 0;
    }

    // ---------------------------------------------------------------- input
    public void touch(int action, float sx, float sy) {
        float z = g.zoom <= 0 ? 1f : g.zoom;
        float x = sx / z, y = sy / z;
        if (action == 0) {
            downX = x; downY = y; lastY = y; lastT = System.currentTimeMillis();
            moved = false; vel = 0;
            pressId = pick(x, y);
            pressT = 1f;
        } else if (action == 1) {
            float dy = y - lastY;
            if (Math.abs(y - downY) > 6 || Math.abs(x - downX) > 6) moved = true;
            if (moved) {
                scroll = clamp(scroll - dy, 0, maxScroll());
                pressId = 0;
                long now = System.currentTimeMillis();
                float dt = Math.max(1, now - lastT) / 1000f;
                vel = -dy / dt;
                lastT = now;
            }
            lastY = y;
        } else {
            if (!moved && pressId != 0) tap(pressId);
            pressId = 0;
            if (moved) pressT = 0;
        }
    }

    static float clamp(float v, float a, float b) { return v < a ? a : (v > b ? b : v); }

    void H(int id, float x, float y, float w, float h) { hits.add(new float[]{id, x, y, w, h}); }

    int pick(float x, float y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            float[] r = hits.get(i);
            if (x >= r[1] && x <= r[1] + r[3] && y >= r[2] && y <= r[2] + r[4]) return (int) r[0];
        }
        return 0;
    }

    void tap(int id) {
        if (sheetT > 0.02f) {
            if (id == ID_SHEET_INV) { newDoc(Doc.INVOICE); return; }
            if (id == ID_SHEET_QUO) { newDoc(Doc.QUOTE); return; }
            if (id != ID_NONE) sheetT = 0;
            return;
        }
        if (id >= ID_DOC0 && id < ID_DOC0 + 100) { openDoc(id - ID_DOC0); return; }
        if (id >= ID_ITEM0 && id < ID_ITEM0 + 100) { editItem(id - ID_ITEM0); return; }
        if (id >= ID_DEL0 && id < ID_DEL0 + 100) { delItem(id - ID_DEL0); return; }
        if (id >= ID_SET0 && id < ID_SET0 + 100) { editSetting(id - ID_SET0); return; }
        switch (id) {
            case ID_NEW: sheetT = 1f; break;
            case ID_SETTINGS: screen = SETTINGS; scroll = 0; break;
            case ID_BACK:
                if (screen == PREVIEW && curIndex >= 0) { screen = EDIT; scroll = 0; }
                else { screen = HOME; scroll = 0; cur = null; curIndex = -1; }
                break;
            case ID_TYPE:
                if (cur != null) { cur.type = cur.type == Doc.INVOICE ? Doc.QUOTE : Doc.INVOICE; cur.number = nextNumber(cur.type); }
                break;
            case ID_STATUS:
                if (cur != null) cur.status = (cur.status + 1) % 3;
                break;
            case ID_NUMBER:
                host.text("Document number", cur.number, false, v -> { if (v != null && !v.trim().isEmpty()) cur.number = v.trim(); });
                break;
            case ID_DATE:
                host.date(cur.dateMs, ms -> { if (ms > 0) cur.dateMs = ms; });
                break;
            case ID_CNAME:
                host.text("Client name", cur.clientName, false, v -> { if (v != null) cur.clientName = v; });
                break;
            case ID_CPHONE:
                host.text("Client phone", cur.clientPhone, false, v -> { if (v != null) cur.clientPhone = v; });
                break;
            case ID_CADDR:
                host.text("Client address", cur.clientAddress, true, v -> { if (v != null) cur.clientAddress = v; });
                break;
            case ID_NOTES:
                host.text("Notes on the " + (cur.isQuote() ? "quote" : "invoice"), cur.notes, true, v -> { if (v != null) cur.notes = v; });
                break;
            case ID_DISCOUNT:
                host.text("Discount amount in " + biz.currency, Doc.money(cur.discount), false, v -> {
                    long m = Doc.parseMoney(v);
                    if (m >= 0) cur.discount = m;
                    else host.toast("That is not a number");
                });
                break;
            case ID_TAX:
                host.text("VAT percent (0 for none)", trimNum(cur.taxPct()), false, v -> {
                    long m = Doc.parseMoney(v);
                    if (m >= 0) cur.taxPctX100 = (int) Math.min(100000, m);
                    else host.toast("That is not a number");
                });
                break;
            case ID_ADDITEM: addItem(); break;
            case ID_SAVE: commit(); break;
            case ID_PREVIEW: screen = PREVIEW; previewPage = 0; scroll = 0; break;
            case ID_SHARE: host.sharePdf(cur, biz); break;
            case ID_SAVEPDF: host.savePdf(cur, biz); break;
            case ID_DELETE: deleteDoc(); break;
            case ID_TOINV:
                if (cur != null) {
                    cur.type = Doc.INVOICE;
                    cur.number = nextNumber(Doc.INVOICE);
                    cur.status = Doc.DRAFT;
                    curIndex = -1;
                    host.toast("Now an invoice - save it to keep it");
                }
                break;
            case ID_PREVPAGE: if (previewPage > 0) previewPage--; break;
            case ID_NEXTPAGE: previewPage++; break;
        }
    }

    static String trimNum(float f) {
        if (f == Math.round(f)) return Integer.toString(Math.round(f));
        return String.format(java.util.Locale.US, "%.2f", f);
    }

    void addItem() {
        host.item("", "1", "", (d, q, u) -> {
            if (d == null) return;
            Doc.Item it = new Doc.Item();
            it.desc = d;
            long qm = Doc.parseQty(q);
            it.qtyMilli = qm > 0 ? qm : 1000;
            long up = Doc.parseMoney(u);
            it.unit = up > 0 ? up : 0;
            cur.items.add(it);
        });
    }

    void editItem(int i) {
        if (cur == null || i < 0 || i >= cur.items.size()) return;
        Doc.Item it = cur.items.get(i);
        host.item(it.desc, Doc.qtyStr(it.qtyMilli), Doc.money(it.unit), (d, q, u) -> {
            if (d == null) return;
            it.desc = d;
            long qm = Doc.parseQty(q);
            if (qm >= 0) it.qtyMilli = qm;
            long up = Doc.parseMoney(u);
            if (up >= 0) it.unit = up;
        });
    }

    void delItem(int i) {
        if (cur == null || i < 0 || i >= cur.items.size()) return;
        cur.items.remove(i);
        host.vibrate(8);
    }

    void editSetting(int i) {
        switch (i) {
            case 0: host.text("Business name", biz.name, false, v -> { if (v != null) biz.name = v; save(); }); break;
            case 1: host.text("Your phone", biz.phone, false, v -> { if (v != null) biz.phone = v; save(); }); break;
            case 2: host.text("Your email", biz.email, false, v -> { if (v != null) biz.email = v; save(); }); break;
            case 3: host.text("Your address", biz.address, true, v -> { if (v != null) biz.address = v; save(); }); break;
            case 4: host.text("Footer note (terms)", biz.footer, true, v -> { if (v != null) biz.footer = v; save(); }); break;
            case 5: host.text("Currency label", biz.currency, false, v -> { if (v != null && !v.trim().isEmpty()) biz.currency = v.trim(); save(); }); break;
            case 6: host.text("Next invoice number", Integer.toString(biz.nextInvoice), false, v -> {
                long n = Doc.parseMoney(v);
                if (n > 0) { biz.nextInvoice = (int) n; save(); }
            }); break;
            case 7: host.text("Next quote number", Integer.toString(biz.nextQuote), false, v -> {
                long n = Doc.parseMoney(v);
                if (n > 0) { biz.nextQuote = (int) n; save(); }
            }); break;
        }
    }

    public boolean onBack() {
        if (sheetT > 0.02f) { sheetT = 0; return true; }
        if (screen == PREVIEW && curIndex >= 0) { screen = EDIT; scroll = 0; return true; }
        if (screen != HOME) { screen = HOME; scroll = 0; cur = null; curIndex = -1; return true; }
        return false;
    }

    float maxScroll() { return Math.max(0, drawnMax + iB() + 70 - Px.VH); }

    // ---------------------------------------------------------------- update / render
    public void update(float dt) {
        t += dt;
        if (pressT > 0) pressT = Math.max(0, pressT - dt * 3f);
        if (sheetT > 0) sheetT = Math.min(1f, sheetT + dt * 6f);
        if (moved && Math.abs(vel) > 120) {
            scroll = clamp(scroll + vel * dt, 0, maxScroll());
            vel *= (1f - Math.min(1f, dt * 3.2f));
        }
        scroll = clamp(scroll, 0, maxScroll());
    }

    public void render(Canvas cv) {
        g.begin(cv, W, H);
        g.rect(0, 0, Px.VW, Px.VH, BG);
        hits.clear();
        drawnMax = 0;
        if (screen == HOME) drawHome();
        else if (screen == EDIT) drawEdit();
        else if (screen == PREVIEW) drawPreview();
        else drawSettings();
        if (sheetT > 0.02f) drawSheet();
        g.end();
    }

    // ---------------------------------------------------------------- home
    void drawHome() {
        float y = iT() + 16;
        g.rrect(18, y, 32, 32, 9, RED);
        if (logo != null) g.img(logo, 22.5f, y + 8, 23, 16.5f);
        else TC("M", 34, y + 23, 20, WHITE);
        T("M invoice", 60, y + 15, 16, INK);
        TF("Invoices and quotes for " + biz.name, 60, y + 29, 9.5f, Px.VW - 60 - 84, GRAY);
        g.rrect(Px.VW - 18 - 64, y + 4, 64, 24, 12, TINT);
        H(ID_SETTINGS, Px.VW - 18 - 64, y + 4, 64, 24);
        TC("Settings", Px.VW - 18 - 32, y + 20, 9.5f, RED);

        float listTop = y + 48;
        if (docs.isEmpty()) {
            T("Nothing yet", 18, listTop + 60, 13, INK);
            T("Tap the red button to make your first", 18, listTop + 80, 10, GRAY);
            T("invoice or price quote.", 18, listTop + 94, 10, GRAY);
            drawnMax = listTop + 120;
        } else {
            float cy = listTop - scroll;
            for (int i = 0; i < docs.size(); i++) {
                if (cy + 76 > 0 && cy < Px.VH) drawCard(docs.get(i), cy, i);
                cy += 84;
            }
            drawnMax = listTop + docs.size() * 84 - 8;
        }
        float by = Px.VH - iB() - 70;
        g.rect(0, by - 8, Px.VW, Px.VH - by + 70, BG);
        g.rrect(18, by, Px.VW - 36, 44, 22, pressId == ID_NEW && pressT > 0 ? RED_D : RED);
        H(ID_NEW, 18, by, Px.VW - 36, 44);
        TC("New invoice or quote", Px.VW / 2, by + 28, 13.5f, WHITE);
        TC("Designed by Mohamed Ibrahim \u00A9 2027", Px.VW / 2, Px.VH - iB() - 6, 8, GRAY);
    }

    void drawCard(Doc d, float y, int i) {
        g.rrect(18, y, Px.VW - 36, 72, 13, CARD);
        g.frame(18, y, Px.VW - 36, 72, 13, LINE, 1f);
        H(ID_DOC0 + i, 18, y, Px.VW - 36, 72);
        T(d.typeName(), 32, y + 19, 7.5f, RED);
        TR(d.statusName(), Px.VW - 32, y + 19, 7.5f, d.status == Doc.PAID ? RED : GRAY);
        TF(d.displayName(), 32, y + 40, 13, Px.VW - 150, INK);
        T(d.number + "  \u00B7  " + Doc.shortDate(d.dateMs), 32, y + 58, 9.5f, GRAY);
        TFR(Doc.money(d.total()), Px.VW - 32, y + 58, 12.5f, 110, INK);
    }

    // ---------------------------------------------------------------- sheet
    void drawSheet() {
        float e = sheetT * sheetT * (3 - 2 * sheetT);
        g.rect(0, 0, Px.VW, Px.VH, ((int) (0x99 * e) << 24));
        float h = 206, y = Px.VH - iB() - h * e;
        g.rrect(0, y, Px.VW, h + iB() + 40, 20, WHITE);
        g.rrect(Px.VW / 2 - 18, y + 8, 36, 4, 2, LINE);
        T("What are you making?", 20, y + 40, 13, INK);
        g.rrect(20, y + 56, Px.VW - 40, 44, 22, pressId == ID_SHEET_INV && pressT > 0 ? RED_D : RED);
        H(ID_SHEET_INV, 20, y + 56, Px.VW - 40, 44);
        TC("Invoice", Px.VW / 2, y + 84, 13.5f, WHITE);
        g.frame(20, y + 108, Px.VW - 40, 44, 22, RED, 1.4f);
        H(ID_SHEET_QUO, 20, y + 108, Px.VW - 40, 44);
        TC("Price quote", Px.VW / 2, y + 136, 13.5f, RED);
        H(ID_SHEET_CANCEL, 20, y + 162, Px.VW - 40, 34);
        TC("Cancel", Px.VW / 2, y + 184, 11, GRAY);
    }

    // ---------------------------------------------------------------- editor
    float field(float x, float y, float w, String label, String value, boolean empty, int id) {
        g.rrect(x, y, w, 44, 11, WHITE);
        g.frame(x, y, w, 44, 11, LINE, 1f);
        H(id, x, y, w, 44);
        T(label, x + 12, y + 17, 8, GRAY);
        TF(empty ? "\u2014" : value, x + 12, y + 34, 11.5f, w - 24, empty ? GRAY : INK);
        return y + 50;
    }

    void section(String title, float y) { T(title, 18, y, 8, GRAY); }

    void drawEdit() {
        if (cur == null) { screen = HOME; return; }
        float top = iT() + 12;
        g.rect(0, 0, Px.VW, top + 44, BG);
        T("\u2039", 20, top + 26, 24, RED);
        H(ID_BACK, 12, top + 6, 34, 34);
        T(cur.isQuote() ? "Quote" : "Invoice", 56, top + 24, 15, INK);
        TFR(cur.number, Px.VW - 18, top + 24, 10, 150, GRAY);
        g.line(0, top + 40, Px.VW, top + 40, LINE, 1f);

        float y = top + 58 - scroll;
        section("DOCUMENT", y);
        y += 8;
        y = field(18, y, Px.VW - 36, "TYPE  (tap to switch)", cur.typeName(), false, ID_TYPE);
        y = field(18, y, Px.VW - 36, "NUMBER", cur.number, cur.number.isEmpty(), ID_NUMBER);
        y = field(18, y, Px.VW - 36, "DATE", Doc.dateStr(cur.dateMs), false, ID_DATE);
        y = field(18, y, Px.VW - 36, "STATUS  (tap to change)", cur.statusName(), false, ID_STATUS);

        y += 12;
        section("CLIENT", y);
        y += 8;
        y = field(18, y, Px.VW - 36, "NAME", cur.clientName, cur.clientName.trim().isEmpty(), ID_CNAME);
        y = field(18, y, Px.VW - 36, "PHONE", cur.clientPhone, cur.clientPhone.trim().isEmpty(), ID_CPHONE);
        y = field(18, y, Px.VW - 36, "ADDRESS", cur.clientAddress.replace("\n", " "), cur.clientAddress.trim().isEmpty(), ID_CADDR);

        y += 12;
        section("ITEMS", y);
        y += 8;
        for (int i = 0; i < cur.items.size(); i++) {
            Doc.Item it = cur.items.get(i);
            g.rrect(18, y, Px.VW - 36, 54, 11, WHITE);
            g.frame(18, y, Px.VW - 36, 54, 11, LINE, 1f);
            H(ID_ITEM0 + i, 18, y, Px.VW - 66, 54);
            TF(it.desc.trim().isEmpty() ? "Item " + (i + 1) : it.desc.replace("\n", " "), 30, y + 22, 11.5f, Px.VW - 140, it.desc.trim().isEmpty() ? GRAY : INK);
            T(Doc.qtyStr(it.qtyMilli) + " \u00D7 " + Doc.money(it.unit), 30, y + 40, 9.5f, GRAY);
            TR(Doc.money(it.amount()), Px.VW - 52, y + 34, 11.5f, INK);
            TC("\u00D7", Px.VW - 33, y + 34, 15, RED);
            H(ID_DEL0 + i, Px.VW - 52, y + 14, 34, 30);
            y += 60;
        }
        g.frame(18, y, Px.VW - 36, 40, 11, RED, 1.2f);
        H(ID_ADDITEM, 18, y, Px.VW - 36, 40);
        TC("+ Add item", Px.VW / 2, y + 25, 11.5f, RED);
        y += 50;

        y += 12;
        section("ADJUSTMENTS", y);
        y += 8;
        y = field(18, y, Px.VW - 36, "DISCOUNT (" + biz.currency + ")", Doc.money(cur.discount), cur.discount == 0, ID_DISCOUNT);
        y = field(18, y, Px.VW - 36, "VAT PERCENT", trimNum(cur.taxPct()) + "%", cur.taxPctX100 == 0, ID_TAX);
        y = field(18, y, Px.VW - 36, "NOTES", cur.notes.replace("\n", " "), cur.notes.trim().isEmpty(), ID_NOTES);

        y += 12;
        g.rrect(18, y, Px.VW - 36, 96, 13, TINT);
        float ty = y + 12;
        g.line(30, ty, Px.VW - 30, ty, 0x22000000, 0.8f);
        T("Subtotal", 30, ty + 16, 10, GRAY); TR(Doc.money(cur.subtotal()), Px.VW - 30, ty + 16, 10, INK);
        if (cur.discountOf() > 0) { T("Discount", 30, ty + 34, 10, GRAY); TR("-" + Doc.money(cur.discountOf()), Px.VW - 30, ty + 34, 10, INK); }
        if (cur.taxPctX100 > 0) { T(cur.taxLabel(), 30, ty + 52, 10, GRAY); TR(Doc.money(cur.tax()), Px.VW - 30, ty + 52, 10, INK); }
        T("Total", 30, ty + 76, 12, INK); TR(Doc.moneyEg(cur.total()), Px.VW - 30, ty + 76, 12.5f, INK);
        y += 106;

        if (curIndex >= 0) {
            if (cur.isQuote()) {
                g.frame(18, y, Px.VW - 36, 40, 11, RED, 1.2f);
                H(ID_TOINV, 18, y, Px.VW - 36, 40);
                TC("Turn this quote into an invoice", Px.VW / 2, y + 25, 11.5f, RED);
                y += 48;
            }
            H(ID_DELETE, 18, y, Px.VW - 36, 34);
            TC("Delete this " + (cur.isQuote() ? "quote" : "invoice"), Px.VW / 2, y + 22, 11, RED);
            y += 40;
        }
        drawnMax = y + scroll;

        float by = Px.VH - iB() - 60;
        g.rect(0, by - 10, Px.VW, Px.VH - by + 70, BG);
        g.line(0, by - 10, Px.VW, by - 10, LINE, 1f);
        float half = (Px.VW - 36 - 10) / 2f;
        g.frame(18, by, half, 44, 22, RED, 1.4f);
        H(ID_PREVIEW, 18, by, half, 44);
        TC("Preview", 18 + half / 2, by + 28, 12.5f, RED);
        g.rrect(18 + half + 10, by, half, 44, 22, pressId == ID_SAVE && pressT > 0 ? RED_D : RED);
        H(ID_SAVE, 18 + half + 10, by, half, 44);
        TC("Save", 18 + half + 10 + half / 2, by + 28, 12.5f, WHITE);
    }

    // ---------------------------------------------------------------- preview
    void drawPreview() {
        if (cur == null) { screen = HOME; return; }
        float top = iT() + 12;
        g.rect(0, 0, Px.VW, top + 44, BG);
        T("\u2039", 20, top + 26, 24, RED);
        H(ID_BACK, 12, top + 6, 34, 34);
        T("Preview", 56, top + 24, 15, INK);
        int pages = Pdf.pageCount(cur, biz, page);
        if (pages > 1) TFR("Page " + (previewPage + 1) + " of " + pages, Px.VW - 18, top + 24, 10, 120, GRAY);
        g.line(0, top + 40, Px.VW, top + 40, LINE, 1f);

        float pw = Px.VW - 28, scale = pw / Pdf.PW, ph = Pdf.PH * scale;
        float px = 14, py = top + 54 - scroll;
        g.rect(px - 1, py - 1, pw + 2, ph + 2, 0xFFEDEDED);
        g.c.save();
        g.c.translate(px, py);
        page.begin(g.c, scale);
        Pdf.draw(page, cur, biz, Pdf.plan(cur, biz, page), Math.min(previewPage, pages - 1));
        page.end();
        g.c.restore();
        drawnMax = py + ph + 20;

        if (pages > 1) {
            float ay = py + ph + 8;
            g.rrect(Px.VW / 2 - 70, ay, 140, 32, 16, CARD);
            H(ID_PREVPAGE, Px.VW / 2 - 70, ay, 70, 32);
            H(ID_NEXTPAGE, Px.VW / 2, ay, 70, 32);
            TC("\u2039", Px.VW / 2 - 35, ay + 22, 16, previewPage > 0 ? INK : GRAY);
            TC("\u203A", Px.VW / 2 + 35, ay + 22, 16, previewPage < pages - 1 ? INK : GRAY);
            drawnMax = ay + 40;
        }

        float by = Px.VH - iB() - 60;
        g.rect(0, by - 10, Px.VW, Px.VH - by + 70, BG);
        g.line(0, by - 10, Px.VW, by - 10, LINE, 1f);
        float half = (Px.VW - 36 - 10) / 2f;
        g.frame(18, by, half, 44, 22, RED, 1.4f);
        H(ID_SAVEPDF, 18, by, half, 44);
        TC("Save PDF", 18 + half / 2, by + 28, 12.5f, RED);
        g.rrect(18 + half + 10, by, half, 44, 22, pressId == ID_SHARE && pressT > 0 ? RED_D : RED);
        H(ID_SHARE, 18 + half + 10, by, half, 44);
        TC("Share PDF", 18 + half + 10 + half / 2, by + 28, 12.5f, WHITE);
    }

    // ---------------------------------------------------------------- settings
    void drawSettings() {
        float top = iT() + 12;
        T("\u2039", 20, top + 26, 24, RED);
        H(ID_BACK, 12, top + 6, 34, 34);
        T("Settings", 56, top + 24, 15, INK);
        g.line(0, top + 40, Px.VW, top + 40, LINE, 1f);

        float y = top + 58 - scroll;
        T("These details print at the top of every page.", 18, y, 9, GRAY);
        y += 14;
        String[] labels = {"BUSINESS NAME", "PHONE", "EMAIL", "ADDRESS", "FOOTER NOTE (TERMS)", "CURRENCY", "NEXT INVOICE NUMBER", "NEXT QUOTE NUMBER"};
        String[] values = {biz.name, biz.phone, biz.email, biz.address.replace("\n", " "), biz.footer.replace("\n", " "),
                biz.currency, Integer.toString(biz.nextInvoice), Integer.toString(biz.nextQuote)};
        boolean[] empty = {biz.name.trim().isEmpty(), biz.phone.trim().isEmpty(), biz.email.trim().isEmpty(),
                biz.address.trim().isEmpty(), biz.footer.trim().isEmpty(), false, false, false};
        for (int i = 0; i < labels.length; i++) y = field(18, y, Px.VW - 36, labels[i], values[i], empty[i], ID_SET0 + i);
        y += 10;
        T("Everything stays on this phone. No account, no internet needed.", 18, y + 10, 9, GRAY);
        y += 30;
        TC("Designed by Mohamed Ibrahim \u00A9 2027", Px.VW / 2, y + 10, 8, GRAY);
        drawnMax = y + 30;
    }
}
