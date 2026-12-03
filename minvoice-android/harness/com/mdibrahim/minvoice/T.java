package com.mdibrahim.minvoice;

import java.util.ArrayList;

public class T {
    static int pass = 0, fail = 0;

    static void ok(boolean c, String what) {
        if (c) pass++;
        else { fail++; System.out.println("FAIL " + what); }
    }

    static void eq(Object a, Object b, String what) {
        ok(a == null ? b == null : a.equals(b), what + "  got=" + a + " want=" + b);
    }

    public static void main(String[] x) {
        // money
        eq(Doc.money(0), "0.00", "money 0");
        eq(Doc.money(50), "0.50", "money 0.50");
        eq(Doc.money(125050), "1,250.50", "money 1250.50");
        eq(Doc.money(123456789), "1,234,567.89", "money big");
        eq(Doc.moneyEg(684000), "EGP 6,840.00", "money eg");
        eq(Doc.parseMoney("1,250.50"), 125050L, "parse money commas");
        eq(Doc.parseMoney("1250"), 125000L, "parse money whole");
        eq(Doc.parseMoney(""), 0L, "parse money empty");
        eq(Doc.parseMoney("abc"), -1L, "parse money junk");
        eq(Doc.parseMoney("EGP 300"), 30000L, "parse money prefix");
        eq(Doc.parseQty("2.5"), 2500L, "parse qty decimal");
        eq(Doc.parseQty("0"), 0L, "parse qty zero");
        eq(Doc.parseQty("x"), -1L, "parse qty junk");
        eq(Doc.qtyStr(1000), "1", "qty str 1");
        eq(Doc.qtyStr(2500), "2.5", "qty str 2.5");
        eq(Doc.qtyStr(1250), "1.25", "qty str 1.25");
        eq(Doc.qtyStr(1001), "1.001", "qty str 1.001");

        // totals: 3500 + 12 x 250 = 6500, discount 500, vat 14% on 6000 = 840, total 6840
        Doc d = new Doc();
        Doc.Item a = new Doc.Item();
        a.desc = "Logo";
        a.qtyMilli = 1000;
        a.unit = 350000;
        Doc.Item b = new Doc.Item();
        b.desc = "Banners";
        b.qtyMilli = 12000;
        b.unit = 25000;
        d.items.add(a);
        d.items.add(b);
        eq(d.subtotal(), 650000L, "subtotal");
        d.discount = 50000;
        eq(d.discountOf(), 50000L, "discount");
        d.taxPctX100 = 1400;
        eq(d.taxable(), 600000L, "taxable");
        eq(d.tax(), 84000L, "vat 14%");
        eq(d.total(), 684000L, "total");
        d.discount = 90000000L;
        eq(d.discountOf(), 650000L, "discount clamps to subtotal");
        eq(d.total(), 0L, "total after clamp");
        d.discount = 0;
        d.taxPctX100 = 0;
        eq(d.total(), 650000L, "no vat");

        // fractional quantity rounding: 2.5 x 100.00 = 250.00
        Doc q = new Doc();
        Doc.Item c = new Doc.Item();
        c.desc = "Hours";
        c.qtyMilli = 2500;
        c.unit = 10000;
        q.items.add(c);
        eq(q.subtotal(), 25000L, "fractional qty");

        // store round trip with arabic, newlines and equals signs
        Biz biz = new Biz();
        biz.name = "MD Design";
        biz.phone = "+20 114 334 7522";
        biz.footer = "الدفع خلال 14 يوم = مهم";
        biz.nextInvoice = 7;
        biz.nextQuote = 3;
        Doc s = new Doc();
        s.id = 42;
        s.type = Doc.QUOTE;
        s.number = "QUO-2026-003";
        s.clientName = "شركة النور";
        s.clientAddress = "مدينة نصر\nالقاهرة";
        s.notes = "line one\nline two = with equals";
        s.discount = 1250;
        s.taxPctX100 = 1400;
        s.status = Doc.SENT;
        Doc.Item i1 = new Doc.Item();
        i1.desc = "تصميم شعار";
        i1.qtyMilli = 1000;
        i1.unit = 500000;
        s.items.add(i1);
        ArrayList<Doc> docs = new ArrayList<Doc>();
        docs.add(s);
        String text = Store.serialize(docs, biz);
        Biz biz2 = new Biz();
        ArrayList<Doc> back = Store.parse(text, biz2);
        eq(back.size(), 1, "one doc back");
        Doc r = back.get(0);
        eq(r.id, 42L, "id back");
        eq(r.number, "QUO-2026-003", "number back");
        eq(r.clientName, "شركة النور", "arabic client");
        eq(r.clientAddress, "مدينة نصر\nالقاهرة", "multiline address");
        eq(r.notes, "line one\nline two = with equals", "notes with equals");
        eq(r.items.size(), 1, "items back");
        eq(r.items.get(0).desc, "تصميم شعار", "arabic item");
        eq(r.items.get(0).unit, 500000L, "unit back");
        eq(r.total(), 568575L, "total after reload");
        eq(biz2.name, "MD Design", "biz name back");
        eq(biz2.footer, "الدفع خلال 14 يوم = مهم", "biz footer back");
        eq(biz2.nextInvoice, 7, "next invoice back");
        eq(biz2.nextQuote, 3, "next quote back");

        // empty and broken input must not throw
        eq(Store.parse("", biz2).size(), 0, "empty parse");
        eq(Store.parse("garbage\nD\nnumber=x\nEND", biz2).size(), 0, "wrong header");
        eq(Store.parse("MINVOICE1\nD\nnumber=A1\nEND\n", biz2).size(), 1, "minimal doc");

        // pagination
        Pg pg = new Pg();
        int small = Pdf.pageCount(d, biz, pg);
        eq(small, 1, "small doc one page");
        Doc many = new Doc();
        for (int k = 0; k < 30; k++) {
            Doc.Item m = new Doc.Item();
            m.desc = "Item number " + k;
            m.qtyMilli = 1000;
            m.unit = 20000;
            many.items.add(m);
        }
        int pages = Pdf.pageCount(many, biz, pg);
        ok(pages >= 2, "long doc pages >= 2, got " + pages);
        ok(pages <= 4, "long doc pages sane, got " + pages);

        // long description wraps instead of overflowing one line
        Doc wide = new Doc();
        Doc.Item w = new Doc.Item();
        w.desc = "Packaging design for a coffee brand, three concepts and the final print files with bleed";
        w.qtyMilli = 1000;
        w.unit = 100000;
        wide.items.add(w);
        ok(Pdf.pageCount(wide, biz, pg) == 1, "wide row still one page");

        System.out.println("pass=" + pass + " fail=" + fail);
        if (fail > 0) System.exit(1);
    }
}
