package com.mdibrahim.minvoice;

import java.util.ArrayList;

/** the printed page: A4 in points, same code draws the PDF and the on-screen preview */
public class Pdf {
    public static final float PW = 595f, PH = 842f, M = 46f, RIGHT = PW - M;
    public static final int RED = 0xFFE42618, INK = 0xFF111111, GRAY = 0xFF6B6B6B,
            LINE = 0xFFE6E6E6, TINT = 0xFFFDECEA, WHITE = 0xFFFFFFFF;

    static final float DESC_X = M + 8, DESC_W = 236, QTY_R = 402, UNIT_R = 472, AMT_R = RIGHT - 6;
    static final float FIRST_TOP = 258, CONT_TOP = 96, BOTTOM = PH - 84;

    public static class Page {
        public int start, end;
        public float y;
        public boolean first;
    }

    static float[] heights(Doc d, Pg m) {
        float[] h = new float[d.items.size()];
        for (int i = 0; i < h.length; i++) {
            String desc = d.items.get(i).desc;
            int lines = (desc == null || desc.trim().isEmpty()) ? 1 : m.wrap(desc, 9.5f, DESC_W, false).length;
            h[i] = Math.max(24f, lines * 12f + 12f);
        }
        return h;
    }

    static float totalsH(Doc d) {
        int rows = 1 + (d.discountOf() > 0 ? 1 : 0) + (d.taxPctX100 > 0 ? 1 : 0);
        return rows * 17f + 56f;
    }

    static float notesH(Doc d, Biz b, Pg m) {
        float h = 0;
        if (d.notes != null && !d.notes.trim().isEmpty()) h += 22f + m.wrap(d.notes, 8.5f, 250f, false).length * 11f;
        if (b != null && b.footer != null && !b.footer.trim().isEmpty()) h += 32f + m.wrap(b.footer, 8.5f, 250f, false).length * 11f;
        return h;
    }

    public static ArrayList<Page> plan(Doc d, Biz b, Pg m) {
        ArrayList<Page> pages = new ArrayList<Page>();
        float[] h = heights(d, m);
        int n = h.length, i = 0;
        while (i < n) {
            Page pg = new Page();
            pg.first = pages.isEmpty();
            pg.start = i;
            float y = pg.first ? FIRST_TOP : CONT_TOP;
            while (i < n && y + h[i] <= BOTTOM) { y += h[i]; i++; }
            if (i == pg.start) { y += h[i]; i++; }
            pg.end = i;
            pg.y = y;
            pages.add(pg);
        }
        if (pages.isEmpty()) {
            Page pg = new Page();
            pg.first = true;
            pg.start = 0; pg.end = 0; pg.y = FIRST_TOP;
            pages.add(pg);
        }
        Page last = pages.get(pages.size() - 1);
        float need = Math.max(totalsH(d), notesH(d, b, m)) + 26f;
        if (last.y + need > BOTTOM) {
            Page pg = new Page();
            pg.first = false;
            pg.start = n; pg.end = n;
            pg.y = CONT_TOP + 6f;
            pages.add(pg);
        }
        return pages;
    }

    public static int pageCount(Doc d, Biz b, Pg m) { return plan(d, b, m).size(); }

    public static void draw(Pg g, Doc d, Biz b, ArrayList<Page> pages, int idx) {
        Page pg = pages.get(idx);
        g.rect(0, 0, PW, PH, WHITE);
        if (pg.first) header(g, d, b); else compact(g, d, b);
        if (pg.first) billTo(g, d);
        if (pg.start < pg.end) table(g, d, pg, b);
        if (idx == pages.size() - 1) {
            float y = (pg.start < pg.end) ? pg.y + 24f : pg.y + 4f;
            totals(g, d, b, y);
            notes(g, d, b, y);
        }
        footer(g, b, idx + 1, pages.size());
    }

    static void status(Pg g, Doc d, float rightX, float y) {
        String s = d.statusName();
        float w = g.w(s, 7.5f, true) + 18f, h = 15f;
        float x = rightX - w;
        if (d.status == Doc.PAID) g.rrect(x, y, w, h, 7.5f, RED);
        else g.frame(x, y, w, h, 7.5f, RED, 0.9f);
        g.txtC(s, x + w / 2f, y + 10.6f, 7.5f, true, d.status == Doc.PAID ? WHITE : RED);
    }

    static void header(Pg g, Doc d, Biz b) {
        g.rrect(M, M, 34, 34, 9, RED);
        if (g.logo != null) g.img(g.logo, M + 5, M + 8.5f, 24, 17);
        else g.txtC("M", M + 17, M + 24.5f, 21, true, WHITE);
        g.txt(b.name, M + 46, M + 19, 19, true, INK);
        float y = M + 34;
        if (!b.phone.isEmpty()) { g.txt(b.phone, M + 46, y, 8.5f, false, GRAY); y += 11; }
        if (!b.email.isEmpty()) { g.txt(b.email, M + 46, y, 8.5f, false, GRAY); y += 11; }
        if (!b.address.isEmpty())
            for (String line : g.wrap(b.address, 8.5f, 210, false)) { g.txt(line, M + 46, y, 8.5f, false, GRAY); y += 11; }
        g.txtR(d.typeName(), RIGHT, M + 16, 16, true, INK);
        g.txtR(d.number, RIGHT, M + 32, 9.5f, false, GRAY);
        g.txtR("Date  " + Doc.dateStr(d.dateMs), RIGHT, M + 45, 9.5f, false, GRAY);
        status(g, d, RIGHT, M + 54);
        g.line(M, 132, RIGHT, 132, RED, 1.1f);
    }

    static void compact(Pg g, Doc d, Biz b) {
        g.txt(b.name, M, M + 12, 11, true, INK);
        g.txtR(d.number + "  \u00B7  continued", RIGHT, M + 12, 9, false, GRAY);
        g.line(M, M + 26, RIGHT, M + 26, RED, 1.1f);
    }

    static void billTo(Pg g, Doc d) {
        g.txt("BILL TO", M, 158, 7.5f, true, GRAY);
        g.ell(d.displayName(), M, 176, 12.5f, 300, true, INK);
        float y = 192;
        if (!d.clientPhone.isEmpty()) { g.txt("Phone  " + d.clientPhone, M, y, 9, false, GRAY); y += 12; }
        if (!d.clientAddress.isEmpty())
            for (String line : g.wrap(d.clientAddress, 9, 280, false)) { g.txt(line, M, y, 9, false, GRAY); y += 12; }
    }

    static void table(Pg g, Doc d, Page pg, Biz b) {
        float top = pg.first ? FIRST_TOP : CONT_TOP;
        float hy = top - 26;
        g.rrect(M, hy, RIGHT - M, 22, 4, TINT);
        g.txt("DESCRIPTION", DESC_X, hy + 14.5f, 7.5f, true, GRAY);
        g.txtR("QTY", QTY_R, hy + 14.5f, 7.5f, true, GRAY);
        g.txtR("UNIT PRICE", UNIT_R, hy + 14.5f, 7.5f, true, GRAY);
        g.txtR("AMOUNT", AMT_R, hy + 14.5f, 7.5f, true, GRAY);
        float[] h = heights(d, g);
        float y = top;
        for (int i = pg.start; i < pg.end; i++) {
            Doc.Item it = d.items.get(i);
            float rowH = h[i];
            float by = y + 15.5f;
            for (String line : g.wrap(it.desc, 9.5f, DESC_W, false)) {
                g.ell(line, DESC_X, by, 9.5f, DESC_W, false, INK);
                by += 12;
            }
            g.txtR(Doc.qtyStr(it.qtyMilli), QTY_R, y + 15.5f, 9.5f, false, INK);
            g.txtR(Doc.money(it.unit), UNIT_R, y + 15.5f, 9.5f, false, INK);
            g.txtR(Doc.money(it.amount()), AMT_R, y + 15.5f, 9.5f, false, INK);
            g.line(M, y + rowH - 0.6f, RIGHT, y + rowH - 0.6f, LINE, 0.6f);
            y += rowH;
        }
    }

    static void totals(Pg g, Doc d, Biz b, float y) {
        float lx = 340, vx = RIGHT - 4;
        float ty = y;
        g.txt("Subtotal", lx, ty + 10, 9, false, GRAY);
        g.txtR(Doc.money(d.subtotal()), vx, ty + 10, 9, false, INK);
        ty += 17;
        if (d.discountOf() > 0) {
            g.txt("Discount", lx, ty + 10, 9, false, GRAY);
            g.txtR("-" + Doc.money(d.discountOf()), vx, ty + 10, 9, false, INK);
            ty += 17;
        }
        if (d.taxPctX100 > 0) {
            g.txt(d.taxLabel(), lx, ty + 10, 9, false, GRAY);
            g.txtR(Doc.money(d.tax()), vx, ty + 10, 9, false, INK);
            ty += 17;
        }
        ty += 6;
        g.rrect(330, ty, RIGHT - 330, 34, 7, RED);
        g.txt("TOTAL", 342, ty + 21, 9, true, WHITE);
        g.txtR(Doc.money(d.total()), RIGHT - 12, ty + 22.5f, 12.5f, true, WHITE);
        g.txtR("All amounts in " + b.currency, RIGHT - 4, ty + 50, 7.5f, false, GRAY);
    }

    static void notes(Pg g, Doc d, Biz b, float y) {
        float ny = y;
        if (d.notes != null && !d.notes.trim().isEmpty()) {
            g.txt("NOTES", M, ny + 8, 7.5f, true, GRAY);
            ny += 22;
            for (String line : g.wrap(d.notes, 8.5f, 250, false)) { g.txt(line, M, ny, 8.5f, false, GRAY); ny += 11; }
            ny += 3;
        }
        if (b.footer != null && !b.footer.trim().isEmpty()) {
            ny += (d.notes != null && !d.notes.trim().isEmpty()) ? 10 : 0;
            g.txt("TERMS", M, ny + 8, 7.5f, true, GRAY);
            ny += 22;
            for (String line : g.wrap(b.footer, 8.5f, 250, false)) { g.txt(line, M, ny, 8.5f, false, GRAY); ny += 11; }
        }
    }

    static void footer(Pg g, Biz b, int page, int total) {
        float fy = PH - 58;
        g.line(M, fy, RIGHT, fy, LINE, 0.6f);
        g.txt(b.name, M, fy + 16, 7.5f, false, GRAY);
        g.txtC("Designed by Mohamed Ibrahim \u00A9 2027", PW / 2f, fy + 16, 7.5f, false, GRAY);
        g.txtR("Page " + page + " of " + total, RIGHT, fy + 16, 7.5f, false, GRAY);
    }
}
