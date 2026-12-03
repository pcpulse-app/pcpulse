package com.mdibrahim.mwifi;

import android.graphics.Canvas;
import android.graphics.Typeface;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;

public class M {
    static HashMap<String, Integer> db = new HashMap<String, Integer>();
    static int W = 1080, H = 2400;

    static Ui.Dev dev(String ip, String mac, String vendor, String host, String type, int cat, boolean self, boolean gate) {
        Ui.Dev d = new Ui.Dev();
        d.ip = ip; d.mac = mac; d.vendor = vendor; d.host = host; d.type = type; d.cat = cat; d.self = self; d.gate = gate;
        if (host != null) d.model = NetCore.modelOf(host);
        return d;
    }

    static Ui newUi() throws Exception {
        NetCore.loadOui(new java.io.FileInputStream("/home/sandbox/build/mwifi/assets/oui.dat"));
        NetCore.loadModels(new java.io.FileInputStream("/home/sandbox/build/mwifi/assets/models.dat"));
        Ui u = new Ui(new Ui.Store() {
            public int getInt(String k, int d) { Integer v = db.get(k); return v == null ? d : v; }
            public void putInt(String k, int v) { db.put(k, v); }
        }, new Ui.Host() {
            public void vibrate(int ms) { }
            public void openUrl(String x) { }
            public void copy(String l, String x) { }
        });
        final Ui.Own own = new Ui.Own();
        own.ip = "192.168.100.96"; own.gate = "192.168.100.1"; own.rssi = -43; own.link = 866; own.ssid = null;
        final ArrayList<Ui.Dev> fake = new ArrayList<Ui.Dev>();
        fake.add(dev("192.168.1.1", "a4:b1:c1:10:20:30", "ZTE", null, "Router", NetCore.CAT_ROUTER, false, true));
        fake.add(dev("192.168.100.96", "3c:5a:37:11:22:33", "Samsung", "Galaxy-S23-Ultra", "Your device", NetCore.CAT_PHONE, true, false));
        fake.add(dev("192.168.1.7", "f0:d1:a9:44:55:66", "Apple", "iPhone-14-Pro", "iPhone / iPad", NetCore.CAT_PHONE, false, false));
        fake.add(dev("192.168.1.12", "80:2a:a8:77:88:99", "HP", "desktop-omar", "Windows PC", NetCore.CAT_COMPUTER, false, false));
        fake.add(dev("192.168.1.19", "8c:85:90:aa:bb:cc", "Apple", "MacBook-Pro", "Mac", NetCore.CAT_COMPUTER, false, false));
        fake.add(dev("192.168.1.23", "70:4f:57:dd:ee:ff", "Espressif", null, "Smart device", NetCore.CAT_IOT, false, false));
        fake.add(dev("192.168.1.31", "96:3a:de:6a:71:e3", null, "Redmi-Note-12", "Phone", NetCore.CAT_PHONE, false, false));
        fake.add(dev("192.168.1.44", "4e:d0:4f:97:75:02", null, "CPH2451", "Phone", NetCore.CAT_PHONE, false, false));
        fake.add(dev("192.168.1.51", "62:e2:b6:50:89:57", null, null, "Unknown", NetCore.CAT_UNKNOWN, false, false));
        u.setBackend(new Ui.Backend() {
            public Ui.Own own() { return own; }
            public String gatewayIp() { return "192.168.1.1"; }
            public void scan(Ui.ScanListener l) { l.done(fake); }
            public void cancel() { }
        });
        u.setFonts(new Typeface(FontLoader.load("sans_ar.ttf")), new Typeface(FontLoader.load("sans_ar_bold.ttf")),
                   new Typeface(FontLoader.load("kufi.ttf")), new Typeface(FontLoader.load("kufi_reg.ttf")),
                   new Typeface(FontLoader.load("amiri_bold.ttf")));
        u.restore();
        u.resize(W, H);
        u.setInsets(96, 72);
        return u;
    }

    static void step(Ui u, int n) { for (int i = 0; i < n; i++) u.update(1 / 60f); }

    static void shot(Ui u, String name) throws Exception {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        u.render(new Canvas(img));
        javax.imageio.ImageIO.write(img, "png", new File("/home/sandbox/build/mwifi/shots/" + name + ".png"));
    }

    public static void main(String[] a) throws Exception {
        Ui u = newUi();
        step(u, 30);
        shot(u, "p_idle");
        u.startScan();
        step(u, 30);
        shot(u, "p_list");
        u.sel = u.devs.get(2);
        step(u, 40);
        shot(u, "p_sheet");
        u.blockInfo = true;
        step(u, 20);
        shot(u, "p_block");
        u.blockInfo = false; u.sel = null;
        u.scroll = u.maxScroll(); step(u, 30);
        shot(u, "p_end");
        System.out.println("ok");
    }
}
