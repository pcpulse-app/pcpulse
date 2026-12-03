package com.mdibrahim.minvoice;

import java.util.ArrayList;

/** plain text storage: one block per document, no libraries, easy to test */
public class Store {
    static final String HEAD = "MINVOICE1";

    static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') b.append("\\\\");
            else if (c == '\n') b.append("\\n");
            else if (c == '\r') { }
            else b.append(c);
        }
        return b.toString();
    }

    static String unesc(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                if (n == 'n') b.append('\n');
                else b.append(n);
            } else b.append(c);
        }
        return b.toString();
    }

    public static String serialize(ArrayList<Doc> docs, Biz b) {
        StringBuilder s = new StringBuilder(HEAD).append('\n');
        s.append("B\n");
        s.append("name=").append(esc(b.name)).append('\n');
        s.append("phone=").append(esc(b.phone)).append('\n');
        s.append("email=").append(esc(b.email)).append('\n');
        s.append("address=").append(esc(b.address)).append('\n');
        s.append("footer=").append(esc(b.footer)).append('\n');
        s.append("currency=").append(esc(b.currency)).append('\n');
        s.append("nextInvoice=").append(b.nextInvoice).append('\n');
        s.append("nextQuote=").append(b.nextQuote).append('\n');
        s.append("END\n");
        for (Doc d : docs) {
            s.append("D\n");
            s.append("id=").append(d.id).append('\n');
            s.append("type=").append(d.type).append('\n');
            s.append("number=").append(esc(d.number)).append('\n');
            s.append("date=").append(d.dateMs).append('\n');
            s.append("clientName=").append(esc(d.clientName)).append('\n');
            s.append("clientPhone=").append(esc(d.clientPhone)).append('\n');
            s.append("clientAddress=").append(esc(d.clientAddress)).append('\n');
            s.append("notes=").append(esc(d.notes)).append('\n');
            s.append("discount=").append(d.discount).append('\n');
            s.append("tax=").append(d.taxPctX100).append('\n');
            s.append("status=").append(d.status).append('\n');
            for (Doc.Item i : d.items) {
                s.append("item.desc=").append(esc(i.desc)).append('\n');
                s.append("item.qty=").append(i.qtyMilli).append('\n');
                s.append("item.unit=").append(i.unit).append('\n');
            }
            s.append("END\n");
        }
        return s.toString();
    }

    static long num(String v, long def) {
        try { return Long.parseLong(v.trim()); } catch (Exception e) { return def; }
    }

    public static ArrayList<Doc> parse(String text, Biz b) {
        ArrayList<Doc> out = new ArrayList<Doc>();
        if (text == null) return out;
        String[] lines = text.split("\n");
        if (lines.length == 0 || !HEAD.equals(lines[0].trim())) return out;
        Doc d = null;
        Doc.Item it = null;
        for (int k = 1; k < lines.length; k++) {
            String line = lines[k];
            if (line.equals("D")) { d = new Doc(); d.items.clear(); it = null; continue; }
            if (line.equals("B")) { d = null; continue; }
            if (line.equals("END")) {
                if (d != null) { if (it != null) d.items.add(it); out.add(d); }
                d = null; it = null; continue;
            }
            int eq = line.indexOf('=');
            if (eq < 0) continue;
            String key = line.substring(0, eq), val = line.substring(eq + 1);
            if (d == null) {
                if (b == null) continue;
                if (key.equals("name")) b.name = unesc(val);
                else if (key.equals("phone")) b.phone = unesc(val);
                else if (key.equals("email")) b.email = unesc(val);
                else if (key.equals("address")) b.address = unesc(val);
                else if (key.equals("footer")) b.footer = unesc(val);
                else if (key.equals("currency")) b.currency = unesc(val);
                else if (key.equals("nextInvoice")) b.nextInvoice = (int) num(val, 1);
                else if (key.equals("nextQuote")) b.nextQuote = (int) num(val, 1);
                continue;
            }
            if (key.equals("item.desc")) { if (it != null) d.items.add(it); it = new Doc.Item(); it.desc = unesc(val); }
            else if (key.equals("item.qty")) { if (it != null) it.qtyMilli = num(val, 1000); }
            else if (key.equals("item.unit")) { if (it != null) it.unit = num(val, 0); }
            else if (key.equals("id")) d.id = num(val, 0);
            else if (key.equals("type")) d.type = (int) num(val, 0);
            else if (key.equals("number")) d.number = unesc(val);
            else if (key.equals("date")) d.dateMs = num(val, System.currentTimeMillis());
            else if (key.equals("clientName")) d.clientName = unesc(val);
            else if (key.equals("clientPhone")) d.clientPhone = unesc(val);
            else if (key.equals("clientAddress")) d.clientAddress = unesc(val);
            else if (key.equals("notes")) d.notes = unesc(val);
            else if (key.equals("discount")) d.discount = num(val, 0);
            else if (key.equals("tax")) d.taxPctX100 = (int) num(val, 0);
            else if (key.equals("status")) d.status = (int) num(val, 0);
        }
        return out;
    }
}
