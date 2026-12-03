package com.mdibrahim.mwifi;

import java.io.*;
import java.net.*;
import java.util.*;

/** desktop checks: OUI lookup, subnet math, arp parsing, type guessing, distance; then a live scan of this subnet */
public class T {
    static int pass = 0, fail = 0;
    static void ok(boolean b, String name) { if (b) { pass++; } else { fail++; System.out.println("FAIL " + name); } }

    public static void main(String[] x) throws Exception {
        NetCore.loadOui(new FileInputStream("/home/sandbox/build/mwifi/assets/oui.dat"));
        NetCore.loadModels(new FileInputStream("/home/sandbox/build/mwifi/assets/models.dat"));
        ok("Apple".equals(NetCore.vendor("f0:d1:a9:11:22:33")), "vendor apple");
        ok("Samsung".equals(NetCore.vendor("3c:5a:37:11:22:33")), "vendor samsung");
        ok(NetCore.vendor("06:00:00:11:22:33") == null, "vendor unknown");
        ok(NetCore.locallyAdministered("02:11:22:33:44:55") && !NetCore.locallyAdministered("00:11:22:33:44:55"), "local mac bit");

        // subnet: 192.168.1.4/24 -> 253 hosts, excludes .4
        int ipLe = 192 | (168 << 8) | (1 << 16) | (4 << 24);
        List<String> hosts = NetCore.subnetHosts(ipLe, 24);
        ok(hosts.size() == 253, "subnet size " + hosts.size());
        ok(hosts.contains("192.168.1.1") && hosts.contains("192.168.1.254") && !hosts.contains("192.168.1.4"), "subnet contents");
        ok(!hosts.contains("192.168.2.5") && !hosts.contains("192.168.1.255"), "subnet bounds");
        List<String> big = NetCore.subnetHosts(ipLe, 16);
        ok(big.size() == 253 && big.get(0).startsWith("192.168.1."), "big subnet capped to /24, got " + big.size());

        String arp = "IP address       HW type     Flags       HW address            Mask     Device\n" +
                "192.168.1.1      0x1         0x2         a4:b1:c1:10:20:30     *        wlan0\n" +
                "192.168.1.5      0x1         0x0         00:00:00:00:00:00     *        wlan0\n" +
                "192.168.1.9      0x1         0x2         f0:d1:a9:44:55:66     *        wlan0\n";
        Map<String, String> m = NetCore.parseArp(arp);
        ok(m.size() == 2 && m.containsKey("192.168.1.1") && !m.containsKey("192.168.1.5"), "arp parse " + m.size());

        ok(NetCore.guessCat("Apple", "iPhone") == NetCore.CAT_PHONE, "cat iphone");
        ok(NetCore.guessCat("Microsoft", "DESKTOP-ABC") == NetCore.CAT_COMPUTER, "cat windows");
        ok(NetCore.guessCat("Espressif", null) == NetCore.CAT_IOT, "cat iot");
        ok(NetCore.guessCat(null, null) == NetCore.CAT_UNKNOWN, "cat unknown");
        ok("iPhone / iPad".equals(NetCore.typeName(NetCore.CAT_PHONE, "Apple", "iPhone")), "typename iphone");

        ok("Samsung Galaxy S23".equals(NetCore.modelOf("SM-S911B")), "model code exact " + NetCore.modelOf("SM-S911B"));
        ok("Samsung Galaxy A52".equals(NetCore.modelOf("Galaxy-A52")), "model pattern galaxy " + NetCore.modelOf("Galaxy-A52"));
        ok("Xiaomi Redmi Note 10".equals(NetCore.modelOf("Redmi-Note-10")), "model pattern redmi " + NetCore.modelOf("Redmi-Note-10"));
        ok("Google Pixel 7".equals(NetCore.modelOf("Pixel-7")), "model pattern pixel " + NetCore.modelOf("Pixel-7"));
        ok("Apple iPhone".equals(NetCore.modelOf("Johns-iPhone")), "model iphone " + NetCore.modelOf("Johns-iPhone"));
        ok("realme 8".equals(NetCore.modelOf("RMX3085")), "model code realme " + NetCore.modelOf("RMX3085"));
        ok("Motorola Moto X Style".equals(NetCore.modelOf("XT1570")), "model code moto " + NetCore.modelOf("XT1570"));
        ok(NetCore.modelOf("DESKTOP-ABC123") == null, "model unknown host");
        ok(Math.abs(NetCore.distFromRssi(-40) - 1f) < 0.01f, "dist 1m " + NetCore.distFromRssi(-40));
        ok(Math.abs(NetCore.distFromRssi(-70) - 10f) < 0.1f, "dist 10m " + NetCore.distFromRssi(-70));
        ok(NetCore.distFromRssi(-100) <= 60f, "dist clamp");

        // live scan of the sandbox subnet (exercise, no assertions on counts)
        try {
            Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
            while (en.hasMoreElements()) {
                NetworkInterface ni = en.nextElement();
                if (ni.isLoopback() || !ni.isUp()) continue;
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    if (ia.getAddress() instanceof Inet4Address) {
                        byte[] o = ia.getAddress().getAddress();
                        int le = (o[0] & 255) | ((o[1] & 255) << 8) | ((o[2] & 255) << 16) | ((o[3] & 255) << 24);
                        short pl = ia.getNetworkPrefixLength();
                        List<String> hs = NetCore.subnetHosts(le, pl > 24 ? pl : 24);
                        System.out.println("live: " + NetCore.ip(le) + "/" + pl + " -> " + hs.size() + " hosts");
                        NetCore.udpBlast(hs.size() > 254 ? hs.subList(0, 254) : hs);
                        Thread.sleep(1200);
                        String t = NetCore.readArpFile();
                        Map<String, String> live = t == null ? new HashMap<String, String>() : NetCore.parseArp(t);
                        System.out.println("live arp entries: " + live.size());
                        for (Map.Entry<String, String> e : live.entrySet())
                            System.out.println("  " + e.getKey() + "  " + e.getValue() + "  " + NetCore.vendor(e.getValue()) + "  ping=" + NetCore.ping(e.getKey(), 500));
                    }
                }
            }
        } catch (Exception e) { System.out.println("live scan skipped: " + e); }

        System.out.println("pass=" + pass + " fail=" + fail);
    }
}
