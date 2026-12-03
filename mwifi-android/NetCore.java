package com.mdibrahim.mwifi;

import java.io.*;
import java.net.*;
import java.util.*;

/** pure-java network logic: OUI lookup, subnet math, ARP parsing, type guessing.
 *  No android imports so it can be tested on the desktop. */
public class NetCore {

    // ---------------- OUI (assets/oui.dat: count, prefixes[], offsets[], utf8 blob)
    static int[] opref, ooff; static byte[] oblob;

    public static synchronized void loadOui(InputStream in) throws IOException {
        if (opref != null) return;
        DataInputStream d = new DataInputStream(new BufferedInputStream(in));
        int n = d.readInt();
        opref = new int[n]; ooff = new int[n];
        for (int i = 0; i < n; i++) opref[i] = d.readInt();
        for (int i = 0; i < n; i++) ooff[i] = d.readInt();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] b = new byte[8192]; int r;
        while ((r = d.read(b)) != -1) bos.write(b, 0, r);
        oblob = bos.toByteArray();
    }

    public static String vendor(String mac) {
        if (mac == null || opref == null) return null;
        String[] p = mac.split(":");
        if (p.length < 3) return null;
        int key;
        try {
            key = (Integer.parseInt(p[0], 16) << 16) | (Integer.parseInt(p[1], 16) << 8) | Integer.parseInt(p[2], 16);
        } catch (Exception e) { return null; }
        int lo = 0, hi = opref.length - 1;
        while (lo <= hi) {
            int m = (lo + hi) >>> 1;
            if (opref[m] == key) {
                int s = ooff[m], e = s;
                while (e < oblob.length && oblob[e] != 0) e++;
                return new String(oblob, s, e - s, java.nio.charset.StandardCharsets.UTF_8);
            }
            if (opref[m] < key) lo = m + 1; else hi = m - 1;
        }
        return null;
    }

    public static boolean locallyAdministered(String mac) {
        try { return (Integer.parseInt(mac.split(":")[0], 16) & 2) != 0; } catch (Exception e) { return false; }
    }

    // ---------------- subnet math (little-endian int like DhcpInfo)
    public static String ip(int le) {
        return (le & 255) + "." + ((le >> 8) & 255) + "." + ((le >> 16) & 255) + "." + ((le >> 24) & 255);
    }

    /** host addresses of own subnet, capped at 1022; own and broadcast excluded */
    public static List<String> subnetHosts(int ipLe, int prefixLen) {
        if (prefixLen < 22) prefixLen = 24;           // huge subnet: scan own /24 only
        int maskBe = prefixLen == 0 ? 0 : (-1 << (32 - prefixLen));
        int base = Integer.reverseBytes(ipLe) & maskBe;
        int count = (1 << (32 - prefixLen)) - 2;
        ArrayList<String> out = new ArrayList<String>(Math.min(count, 1022));
        for (int h = 1; h <= count; h++) {
            int a = base + h;
            if (a == Integer.reverseBytes(ipLe)) continue;
            out.add(((a >>> 24) & 255) + "." + ((a >>> 16) & 255) + "." + ((a >>> 8) & 255) + "." + (a & 255));
        }
        return out;
    }

    // ---------------- ARP table
    public static Map<String, String> parseArp(String text) {
        HashMap<String, String> out = new HashMap<String, String>();
        for (String ln : text.split("\n")) {
            String[] f = ln.trim().split("\\s+");
            if (f.length < 6 || f[0].equalsIgnoreCase("IP")) continue;
            if (!f[2].equals("0x2")) continue;                        // complete entries only
            String mac = f[3].toLowerCase(Locale.US);
            if (mac.equals("00:00:00:00:00:00")) continue;
            out.put(f[0], mac);
        }
        return out;
    }

    public static String readArpFile() {
        try {
            BufferedReader r = new BufferedReader(new FileReader("/proc/net/arp"));
            StringBuilder b = new StringBuilder();
            String ln;
            while ((ln = r.readLine()) != null) b.append(ln).append('\n');
            r.close();
            return b.toString();
        } catch (Exception e) { return null; }
    }

    // ---------------- probing
    /** one throwaway UDP packet per host: forces an ARP exchange for every live host */
    public static void udpBlast(List<String> ips) {
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            byte[] one = {1};
            for (String ip : ips) {
                try { s.send(new DatagramPacket(one, 1, InetAddress.getByName(ip), 40009)); } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {
        } finally { if (s != null) s.close(); }
    }

    public static boolean ping(String ip, int timeoutMs) {
        try { return InetAddress.getByName(ip).isReachable(timeoutMs); } catch (Exception e) { return false; }
    }

    public static String hostname(String ip) {
        try {
            String h = InetAddress.getByName(ip).getHostName();
            if (h == null || h.equals(ip) || h.matches("^\\d+\\.\\d+\\.\\d+\\.\\d+$")) return null;
            if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
            int dot = h.indexOf('.');
            return dot > 0 ? h.substring(0, dot) : h;
        } catch (Exception e) { return null; }
    }

    // ---------------- type guessing: returns category id
    public static final int CAT_UNKNOWN = 0, CAT_PHONE = 1, CAT_COMPUTER = 2, CAT_TV = 3, CAT_IOT = 4, CAT_ROUTER = 5;

    public static int guessCat(String vendor, String host) {
        String v = vendor == null ? "" : vendor.toLowerCase(Locale.US);
        String h = host == null ? "" : host.toLowerCase(Locale.US);
        if (h.contains("android")) return CAT_PHONE;
        if (h.contains("iphone") || h.contains("ipad")) return CAT_PHONE;
        if (h.contains("macbook") || h.startsWith("imac") || h.contains("mac-mini")) return CAT_COMPUTER;
        if (h.contains("windows") || h.contains("desktop-") || h.contains("laptop-")) return CAT_COMPUTER;
        if (v.contains("apple")) return CAT_PHONE;
        if (v.contains("samsung") || v.contains("xiaomi") || v.contains("huawei") || v.contains("oppo")
                || v.contains("vivo") || v.contains("realme") || v.contains("oneplus") || v.contains("honor")
                || v.contains("infinix") || v.contains("tecno") || v.contains("itel") || v.contains("motorola")
                || v.contains("nokia") || v.contains("google")) return CAT_PHONE;
        if (v.contains("microsoft")) return CAT_COMPUTER;
        if (v.contains("hp") || v.contains("dell") || v.contains("lenovo") || v.contains("asus")
                || v.contains("intel") || v.contains("lite-on") || v.contains("azurewave")) return CAT_COMPUTER;
        if (v.contains("lg") || v.contains("sony") || v.contains("tcl")) return CAT_TV;
        if (v.contains("espressif") || v.contains("tuya") || v.contains("amazon")) return CAT_IOT;
        if (v.contains("tp-link") || v.contains("d-link") || v.contains("netgear") || v.contains("raspberry")) return CAT_ROUTER;
        return CAT_UNKNOWN;
    }

    public static String typeName(int cat, String vendor, String host) {
        String v = vendor == null ? "" : vendor.toLowerCase(Locale.US);
        String h = host == null ? "" : host.toLowerCase(Locale.US);
        switch (cat) {
            case CAT_PHONE:
                if (h.contains("iphone") || h.contains("ipad") || v.contains("apple")) return "آيفون / آيباد";
                if (h.contains("android")) return "موبايل أندرويد";
                return "موبايل";
            case CAT_COMPUTER:
                if (v.contains("microsoft") || h.contains("windows") || h.contains("desktop-")) return "كمبيوتر ويندوز";
                if (h.contains("macbook") || h.startsWith("imac")) return "ماك";
                return "لابتوب / كمبيوتر";
            case CAT_TV: return "تلفزيون / شاشة";
            case CAT_IOT: return "جهاز ذكي";
            case CAT_ROUTER: return "جهاز شبكة";
            default: return "غير معروف";
        }
    }

    /** rough distance to the router from our own signal: free-space estimate, 1m reference -40 dBm */
    public static float distFromRssi(int rssi) {
        if (rssi >= -35) return 1f;
        double d = Math.pow(10.0, (-40.0 - rssi) / 30.0);
        return (float) Math.max(1.0, Math.min(60.0, d));
    }

    public static String signalQuality(int rssi) {
        if (rssi >= -50) return "ممتازة";
        if (rssi >= -60) return "جيدة جدًا";
        if (rssi >= -70) return "جيدة";
        if (rssi >= -80) return "متوسطة";
        return "ضعيفة";
    }
}
