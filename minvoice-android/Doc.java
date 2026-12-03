package com.mdibrahim.minvoice;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/** one invoice or quote, money kept in piasters (1 EGP = 100) */
public class Doc {
    public static final int INVOICE = 0, QUOTE = 1;
    public static final int DRAFT = 0, SENT = 1, PAID = 2;

    public long id;
    public int type = INVOICE;
    public String number = "";
    public long dateMs = System.currentTimeMillis();
    public String clientName = "", clientPhone = "", clientAddress = "";
    public String notes = "";
    public long discount = 0;      // piasters
    public int taxPctX100 = 0;     // 14% -> 1400
    public int status = DRAFT;
    public ArrayList<Item> items = new ArrayList<Item>();

    public static class Item {
        public String desc = "";
        public long qtyMilli = 1000;
        public long unit = 0;      // piasters
        public long amount() { return (qtyMilli * unit + 500) / 1000; }
    }

    public boolean isQuote() { return type == QUOTE; }
    public String typeName() { return isQuote() ? "QUOTE" : "INVOICE"; }
    public String statusName() { return status == PAID ? "PAID" : (status == SENT ? "SENT" : "DRAFT"); }

    public long subtotal() { long s = 0; for (Item i : items) s += i.amount(); return s; }
    public long discountOf() { long d = discount; if (d < 0) d = 0; if (d > subtotal()) d = subtotal(); return d; }
    public long taxable() { return subtotal() - discountOf(); }
    public long tax() { return (taxable() * taxPctX100 + 5000) / 10000; }
    public long total() { return taxable() + tax(); }
    public float taxPct() { return taxPctX100 / 100f; }

    public String taxLabel() {
        float p = taxPct();
        if (p == Math.round(p)) return "VAT " + Math.round(p) + "%";
        return "VAT " + String.format(Locale.US, "%.2f", p) + "%";
    }

    public String displayName() {
        String n = clientName == null ? "" : clientName.trim();
        return n.isEmpty() ? "No client name" : n;
    }

    // ------------------------------------------------------------ money text
    public static String money(long piasters) {
        boolean neg = piasters < 0;
        long v = Math.abs(piasters);
        long whole = v / 100, cents = v % 100;
        StringBuilder b = new StringBuilder();
        String s = Long.toString(whole);
        for (int i = 0; i < s.length(); i++) {
            if (i > 0 && (s.length() - i) % 3 == 0) b.append(',');
            b.append(s.charAt(i));
        }
        b.append('.').append(cents < 10 ? "0" : "").append(cents);
        return (neg ? "-" : "") + b.toString();
    }

    public static String moneyEg(long piasters) { return "EGP " + money(piasters); }

    /** "1,250.50" or "1250" -> piasters; anything unusable -> -1 */
    public static long parseMoney(String s) {
        if (s == null) return -1;
        String t = s.replace(",", "").replace(" ", "").replace("EGP", "").replace("egp", "").replace("ج.م", "").trim();
        if (t.isEmpty()) return 0;
        try {
            double d = Double.parseDouble(t);
            if (Double.isNaN(d) || Double.isInfinite(d)) return -1;
            return Math.round(d * 100);
        } catch (Exception e) {
            return -1;
        }
    }

    /** qty text -> thousandths; unusable -> -1 */
    public static long parseQty(String s) {
        if (s == null) return -1;
        String t = s.replace(",", "").replace(" ", "").trim();
        if (t.isEmpty()) return -1;
        try {
            double d = Double.parseDouble(t);
            if (Double.isNaN(d) || Double.isInfinite(d) || d < 0) return -1;
            return Math.round(d * 1000);
        } catch (Exception e) {
            return -1;
        }
    }

    public static String qtyStr(long milli) {
        long whole = milli / 1000, frac = milli % 1000;
        if (frac == 0) return Long.toString(whole);
        String f = String.format(Locale.US, "%03d", frac);
        while (f.endsWith("0")) f = f.substring(0, f.length() - 1);
        return whole + "." + f;
    }

    public static String dateStr(long ms) {
        return new SimpleDateFormat("dd MMM yyyy", Locale.US).format(new Date(ms));
    }

    public static String shortDate(long ms) {
        return new SimpleDateFormat("dd MMM", Locale.US).format(new Date(ms));
    }

    public Doc copy() {
        Doc d = new Doc();
        d.id = id; d.type = type; d.number = number; d.dateMs = dateMs;
        d.clientName = clientName; d.clientPhone = clientPhone; d.clientAddress = clientAddress;
        d.notes = notes; d.discount = discount; d.taxPctX100 = taxPctX100; d.status = status;
        for (Item i : items) {
            Item j = new Item();
            j.desc = i.desc; j.qtyMilli = i.qtyMilli; j.unit = i.unit;
            d.items.add(j);
        }
        return d;
    }
}
