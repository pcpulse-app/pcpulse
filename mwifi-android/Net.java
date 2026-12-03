package com.mdibrahim.mwifi;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.RouteInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** android backend: wifi state + the actual scan, on a worker thread */
public class Net implements Ui.Backend {
    final Context ctx;
    volatile Thread worker;

    public Net(Context c) {
        ctx = c.getApplicationContext();
    }

    WifiManager wm() { return (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE); }
    ConnectivityManager cm() { return (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE); }

    /** own ip (little-endian like DhcpInfo) and prefix length; null when not on wifi */
    int[] ownNet() {
        try {
            ConnectivityManager c = cm();
            Network n = c.getActiveNetwork();
            if (n != null) {
                LinkProperties lp = c.getLinkProperties(n);
                if (lp != null) {
                    for (LinkAddress la : lp.getLinkAddresses()) {
                        java.net.InetAddress a = la.getAddress();
                        if (a instanceof java.net.Inet4Address) {
                            byte[] o = a.getAddress();
                            int le = (o[0] & 255) | ((o[1] & 255) << 8) | ((o[2] & 255) << 16) | ((o[3] & 255) << 24);
                            return new int[]{le, la.getPrefixLength()};
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        try {
            android.net.DhcpInfo d = wm().getDhcpInfo();
            if (d != null && d.ipAddress != 0) {
                int mask = d.netmask;
                int pl = Integer.bitCount(Integer.reverseBytes(mask));
                return new int[]{d.ipAddress, pl == 0 ? 24 : pl};
            }
        } catch (Exception ignored) {}
        return null;
    }

    public String gatewayIp() {
        try {
            ConnectivityManager c = cm();
            Network n = c.getActiveNetwork();
            if (n != null) {
                LinkProperties lp = c.getLinkProperties(n);
                if (lp != null) {
                    for (RouteInfo r : lp.getRoutes()) {
                        if (r.isDefaultRoute() && r.getGateway() instanceof java.net.Inet4Address)
                            return r.getGateway().getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        try {
            android.net.DhcpInfo d = wm().getDhcpInfo();
            if (d != null && d.gateway != 0) return NetCore.ip(d.gateway);
        } catch (Exception ignored) {}
        return null;
    }

    public Ui.Own own() {
        int[] on = ownNet();
        if (on == null) return null;
        Ui.Own o = new Ui.Own();
        o.ip = NetCore.ip(on[0]);
        try {
            WifiInfo w = wm().getConnectionInfo();
            o.rssi = w.getRssi();
            o.link = w.getLinkSpeed();
            try {
                String s = w.getSSID();
                if (s != null && !s.equals("<unknown ssid>")) {
                    if (s.startsWith("\"") && s.endsWith("\"") && s.length() > 1) s = s.substring(1, s.length() - 1);
                    o.ssid = s;
                }
            } catch (Exception ignored) {}
        } catch (Exception ignored) { o.rssi = -127; }
        o.gate = gatewayIp();
        return o;
    }

    public void scan(final Ui.ScanListener l) {
        cancel();
        worker = new Thread(() -> {
            try {
                l.progress("Reading network settings…", 0.02f);
                int[] on = ownNet();
                if (on == null) { l.error("Not connected to Wi-Fi"); return; }
                String ownIp = NetCore.ip(on[0]);
                String gate = gatewayIp();
                List<String> hosts = NetCore.subnetHosts(on[0], on[1]);
                l.progress("Calling every device…", 0.08f);

                NetCore.udpBlast(hosts);
                sleep(900);
                l.progress("Reading the network table…", 0.35f);
                Map<String, String> arp = NetCore.parseArp(or(NetCore.readArpFile()));

                // second round for stragglers, only if the first found little
                if (arp.size() < 2) {
                    NetCore.udpBlast(hosts);
                    sleep(900);
                    arp = NetCore.parseArp(or(NetCore.readArpFile()));
                }
                l.progress("Looking for devices…", 0.45f);

                // ARP can be unreadable on Android 10+; probe every host directly instead
                final Map<String, String> fArp = arp;
                final java.util.List<String> all = hosts;
                final java.util.Set<String> live = java.util.Collections.synchronizedSet(new java.util.LinkedHashSet<String>());
                for (String ip : fArp.keySet()) live.add(ip);
                final java.util.concurrent.atomic.AtomicInteger done = new java.util.concurrent.atomic.AtomicInteger();
                final java.util.concurrent.atomic.AtomicInteger pi = new java.util.concurrent.atomic.AtomicInteger();
                ArrayList<Thread> pts = new ArrayList<Thread>();
                for (int t = 0; t < 48; t++) {
                    Thread th = new Thread(() -> {
                        int i;
                        while ((i = pi.getAndIncrement()) < all.size()) {
                            String ip = all.get(i);
                            if (!fArp.containsKey(ip) && probe(ip)) live.add(ip);
                            int n = done.incrementAndGet();
                            if (n % 16 == 0) l.progress("Looking for devices…", 0.45f + 0.3f * n / all.size());
                        }
                    });
                    th.start(); pts.add(th);
                }
                for (Thread th : pts) th.join();
                live.add(ownIp);

                l.progress("Getting names and details…", 0.8f);
                final ArrayList<String> ips = new ArrayList<String>(live);
                final java.util.concurrent.atomic.AtomicInteger idx = new java.util.concurrent.atomic.AtomicInteger();
                final ArrayList<Ui.Dev> sync = new ArrayList<Ui.Dev>();
                ArrayList<Thread> ts = new ArrayList<Thread>();
                for (int t = 0; t < 12 && t < ips.size(); t++) {
                    Thread th = new Thread(() -> {
                        int i;
                        while ((i = idx.getAndIncrement()) < ips.size()) {
                            String ip = ips.get(i);
                            Ui.Dev d = new Ui.Dev();
                            d.ip = ip;
                            d.mac = fArp.get(ip);
                            d.host = NetCore.hostname(ip);
                            d.model = NetCore.modelOf(d.host);
                            d.vendor = NetCore.vendor(d.mac);
                            if (d.vendor == null && d.mac != null && NetCore.locallyAdministered(d.mac)) d.vendor = "Private address";
                            if (d.vendor == null && d.model != null) {
                                int sp = d.model.indexOf(' ');
                                d.vendor = sp > 0 ? d.model.substring(0, sp) : d.model;
                            }
                            d.self = ip.equals(ownIp);
                            d.gate = gate != null && ip.equals(gate);
                            d.cat = d.gate ? NetCore.CAT_ROUTER : (d.self ? NetCore.CAT_PHONE : NetCore.guessCat(d.vendor, d.host));
                            d.type = d.gate ? "Router" : (d.self ? "Your device" : NetCore.typeName(d.cat, d.vendor, d.host));
                            synchronized (sync) { sync.add(d); }
                        }
                    });
                    th.start(); ts.add(th);
                }
                for (Thread th : ts) th.join();
                ArrayList<Ui.Dev> devs = new ArrayList<Ui.Dev>(sync);
                devs.sort((a, b) -> {
                    if (a.gate != b.gate) return a.gate ? -1 : 1;
                    if (a.self != b.self) return a.self ? -1 : 1;
                    String[] x = a.ip.split("\\."), y = b.ip.split("\\.");
                    return Integer.compare(Integer.parseInt(x[3]), Integer.parseInt(y[3]));
                });
                l.progress("", 1f);
                l.done(devs);
            } catch (Exception e) {
                l.error("Something went wrong during the scan");
            }
        }, "scan");
        worker.start();
    }

    public void cancel() {
        Thread t = worker;
        if (t != null) t.interrupt();
        worker = null;
    }

    static final int[] PORTS = {80, 443, 22, 445, 62078, 5555, 8080, 53, 9100};

    /** a host counts as present if it answers ping or any common service port */
    static boolean probe(String ip) {
        if (NetCore.ping(ip, 350)) return true;
        for (int port : PORTS) {
            java.net.Socket s = new java.net.Socket();
            try {
                s.connect(new java.net.InetSocketAddress(ip, port), 220);
                return true;
            } catch (java.net.ConnectException e) {
                return true;   // refused = the host answered
            } catch (Exception ignored) {
            } finally {
                try { s.close(); } catch (Exception ignored) {}
            }
        }
        return false;
    }

    static String or(String s) { return s == null ? "" : s; }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) {} }
}
