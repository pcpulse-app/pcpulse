package com.mdibrahim.minvoice;

import android.graphics.Canvas;
import android.graphics.Typeface;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;

public class M {
    static int W = 1080, H = 2400;
    static final String ROOT = "/home/sandbox/build/minvoice/";

    static Doc doc(int type, String number, String name, String phone, String addr, long day, int status) {
        Doc d = new Doc();
        d.id = 1000 + day;
        d.type = type;
        d.number = number;
        d.clientName = name;
        d.clientPhone = phone;
        d.clientAddress = addr;
        d.dateMs = 1793750400000L + day * 86400000L;
        d.status = status;
        d.taxPctX100 = 1400;
        return d;
    }

    static Doc.Item it(String desc, long qty, long unit) {
        Doc.Item i = new Doc.Item();
        i.desc = desc;
        i.qtyMilli = qty;
        i.unit = unit;
        return i;
    }

    static String sample() {
        Biz b = new Biz();
        b.name = "MD Design";
        b.phone = "+20 114 334 7522";
        b.email = "hello@mddesign.eg";
        b.address = "El Shorouk, Cairo, Egypt";
        b.footer = "Payment within 14 days. Bank transfer or Vodafone Cash.";

        ArrayList<Doc> docs = new ArrayList<Doc>();

        Doc d1 = doc(Doc.INVOICE, "INV-2026-001", "Cairo Printing House", "+20 100 555 1122",
                "12 Makram Ebeid St.\nNasr City, Cairo", 1, Doc.PAID);
        d1.items.add(it("Logo design and brand sheet", 1000, 350000));
        d1.items.add(it("Social media banner set, 12 posts", 12000, 25000));
        d1.discount = 50000;
        docs.add(d1);

        Doc d2 = doc(Doc.QUOTE, "QUO-2026-001", "Nour El Din", "+20 111 222 3344",
                "Villa 8, Al Rehab, Cairo", 2, Doc.DRAFT);
        d2.items.add(it("Packaging design for a coffee brand, three concepts and final files", 1000, 1200000));
        d2.items.add(it("Product mockups", 5000, 40000));
        docs.add(d2);

        Doc d3 = doc(Doc.INVOICE, "INV-2026-002", "Amina Fathy", "",
                "", 3, Doc.SENT);
        d3.taxPctX100 = 0;
        d3.items.add(it("Wedding invitation card design", 1000, 150000));
        docs.add(d3);

        return Store.serialize(docs, b);
    }

    static android.graphics.Bitmap loadLogo() throws Exception {
        java.awt.image.BufferedImage im = javax.imageio.ImageIO.read(new File(ROOT + "assets/logo.png"));
        android.graphics.Bitmap b = new android.graphics.Bitmap(im.getWidth(), im.getHeight());
        for (int y = 0; y < im.getHeight(); y++)
            for (int x = 0; x < im.getWidth(); x++) b.setPixel(x, y, im.getRGB(x, y));
        return b;
    }

    static Ui ui() throws Exception {
        Ui.Host host = new Ui.Host() {
            public void vibrate(int ms) {}
            public void text(String title, String value, boolean multiline, Ui.TextCb cb) { cb.on(null); }
            public void item(String desc, String qty, String unit, Ui.ItemCb cb) { cb.on(null, null, null); }
            public void date(long ms, Ui.DateCb cb) { cb.on(ms); }
            public void sharePdf(Doc d, Biz b) {}
            public void savePdf(Doc d, Biz b) {}
            public void persist(String text) {}
            public void toast(String s) {}
        };
        Ui u = new Ui(host);
        u.setFonts(new Typeface(FontLoader.load("amiri.ttf")), new Typeface(FontLoader.load("amiri_bold.ttf")));
        u.load(sample());
        u.logo = loadLogo();
        u.resize(W, H);
        u.setInsets(96, 72);
        return u;
    }

    static void shot(Ui u, String name) throws Exception {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        u.render(new Canvas(img));
        javax.imageio.ImageIO.write(img, "png", new File(ROOT + "shots/" + name + ".png"));
    }

    static void page(Doc d, Biz b, int index, String name) throws Exception {
        Pg p = new Pg();
        p.reg = new Typeface(FontLoader.load("amiri.ttf"));
        p.bold = new Typeface(FontLoader.load("amiri_bold.ttf"));
        p.logo = loadLogo();
        float scale = 1.6f;
        BufferedImage img = new BufferedImage((int) (Pdf.PW * scale), (int) (Pdf.PH * scale), BufferedImage.TYPE_INT_RGB);
        Canvas cv = new Canvas(img);
        p.begin(cv, scale);
        Pdf.draw(p, d, b, Pdf.plan(d, b, p), index);
        p.end();
        javax.imageio.ImageIO.write(img, "png", new File(ROOT + "shots/" + name + ".png"));
    }

    public static void main(String[] a) throws Exception {
        Ui u = ui();
        shot(u, "i_home");
        u.sheetT = 1f;
        shot(u, "i_sheet");
        u.sheetT = 0;
        u.openDoc(0);
        shot(u, "i_edit");
        u.screen = Ui.PREVIEW;
        u.previewPage = 0;
        shot(u, "i_preview");
        u.screen = Ui.SETTINGS;
        shot(u, "i_settings");

        // the printed page itself, big
        Biz b = u.biz;
        page(u.docs.get(0), b, 0, "p_invoice");
        page(u.docs.get(1), b, 0, "p_quote");

        // a long invoice: many items, two pages
        Doc longDoc = doc(Doc.INVOICE, "INV-2026-003", "Cairo Printing House", "+20 100 555 1122",
                "12 Makram Ebeid St.\nNasr City, Cairo", 4, Doc.SENT);
        String[] names = {
                "Logo design and brand sheet", "Business card design, front and back", "Letterhead and envelope",
                "Social media banner set, 12 posts", "Packaging design for a coffee brand", "Product mockups",
                "Wedding invitation card design", "Menu design, three folds", "Roll-up banner 85 x 200 cm",
                "Vehicle wrap design", "Presentation template, 20 slides", "Photo retouching, 15 images",
                "Arabic and English typography pass", "Print-ready PDF with bleed and crop marks",
                "Brand guidelines document, 24 pages", "Signage design for the shop front",
                "Instagram story template set", "Email signature design", "T-shirt artwork",
                "Exhibition stand graphics", "Sticker sheet design", "Invoice template design",
                "Notebook cover", "Annual report layout", "Calendar design 2027",
                "Book cover design", "Poster series, three posters", "Brochure, eight pages",
                "Sticker and label print files", "Final file handover and archive"
        };
        for (int i = 0; i < names.length; i++) longDoc.items.add(it(names[i], 1000, 20000 + i * 5000));
        longDoc.discount = 100000;
        u.cur = longDoc;
        u.curIndex = -1;
        u.screen = Ui.PREVIEW;
        u.previewPage = 1;
        shot(u, "i_preview2");
        page(longDoc, b, 0, "p_long1");
        page(longDoc, b, 1, "p_long2");

        System.out.println("pages in long doc: " + Pdf.pageCount(longDoc, b, new Pg()));
        System.out.println("shots written");
    }
}
