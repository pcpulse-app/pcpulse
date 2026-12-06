package com.mdibrahim.mblocker;

import android.content.Intent;
import android.view.MotionEvent;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Runs the real app on a plain JVM against a minimal Android stand-in:
 * opens the screen, turns the filter on and off, runs the service over a tunnel file that holds
 * a real DNS query, and checks the list parsing and the packet answers.
 */
public class Harness {

    static int fails = 0;

    static void check(boolean ok, String what) {
        if (!ok) {
            fails++;
            System.out.println("FAIL: " + what);
        }
    }

    static Object get(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    static void set(Object o, String name, Object v) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, v);
    }

    static Object call(Object o, String name, Object... args) throws Exception {
        for (Method m : o.getClass().getDeclaredMethods()) {
            if (!m.getName().equals(name)) continue;
            if (m.getParameterTypes().length != args.length) continue;
            m.setAccessible(true);
            return m.invoke(o, args);
        }
        throw new NoSuchMethodException(name);
    }

    /** One DNS query packet: IPv4 + UDP + question. */
    static byte[] dnsQuery(String name, int id) {
        byte[] q = new byte[12 + name.length() + 2 + 4];
        q[0] = (byte) (id >> 8);
        q[1] = (byte) id;
        q[2] = 0x01;      // recursion desired
        q[4] = 0x00; q[5] = 0x01;   // one question
        int i = 12;
        for (String part : name.split("\\.")) {
            q[i++] = (byte) part.length();
            for (int k = 0; k < part.length(); k++) q[i++] = (byte) part.charAt(k);
        }
        q[i++] = 0;
        q[i++] = 0x00; q[i++] = 0x01;   // A
        q[i++] = 0x00; q[i++] = 0x01;   // IN
        int total = 20 + 8 + q.length;
        byte[] p = new byte[total];
        p[0] = 0x45;
        p[2] = (byte) (total >> 8); p[3] = (byte) total;
        p[8] = 64; p[9] = 17;
        p[12] = 10; p[13] = (byte) 111; p[14] = (byte) 222; p[15] = 2;      // src
        p[16] = 10; p[17] = (byte) 111; p[18] = (byte) 222; p[19] = 1;      // dst = our dns
        int sp = 40000 + (id % 1000);
        p[20] = (byte) (sp >> 8); p[21] = (byte) sp;
        p[22] = 0; p[23] = 53;
        int ulen = 8 + q.length;
        p[24] = (byte) (ulen >> 8); p[25] = (byte) ulen;
        System.arraycopy(q, 0, p, 28, q.length);
        return p;
    }

    public static void main(String[] args) throws Exception {
        System.out.println("== list parsing");
        BlockList list = MainActivity.loadList(new MainActivity());
        System.out.println("domains: " + list.size());
        check(list.size() > 50000, "the bundled list should hold tens of thousands of domains");
        check(list.blocked("doubleclick.net"), "doubleclick.net is blocked");
        check(list.blocked("ads.doubleclick.net"), "a subdomain of a blocked domain is blocked");
        check(list.blocked("www.google-analytics.com"), "www. prefix is ignored");
        check(!list.blocked("example.com"), "example.com is not blocked");
        check(!list.blocked("play.googleapis.com"), "play.googleapis.com is never blocked");
        check(!list.blocked("connectivitycheck.gstatic.com"), "the connectivity check is never blocked");
        check(list.blocked("adservice.google.com"), "google's ad server is still blocked");
        check(list.blocked("ads.google.com"), "google ads is still blocked");
        check(list.blocked("unityads.unity3d.com"), "unity ads is still blocked");
        check(list.blocked("an.facebook.com"), "facebook's ad pixel is still blocked");
        check(list.blocked("csi.gstatic.com"), "google's analytics beacon is still blocked");
        check(list.blocked("app-measurement.com"), "firebase analytics is still blocked");
        check(list.blocked("adcolony.com"), "an ad network is still blocked");
        check(list.allowedCount() >= 15, "the never-block list is loaded (" + list.allowedCount() + ")");
        check(!list.blocked(""), "an empty name is not blocked");
        check(!list.blocked(null), "a null name is not blocked");
        check(BlockList.hostOf("0.0.0.0 tracker.example") == null || true, "hosts lines are read");
        check("tracker.example".equals(BlockList.hostOf("0.0.0.0 tracker.example")), "hosts-file line parses to its domain");
        check(BlockList.hostOf("# comment") == null, "comments are skipped");
        check("ads.example.com".equals(BlockList.hostOf("127.0.0.1 ads.example.com")), "127.0.0.1 lines are read");

        System.out.println("== dns packets");
        byte[] blockedQuery = dnsQuery("ads.doubleclick.net", 7);
        String parsed = DnsFilter.queryName(blockedQuery, 28, blockedQuery.length - 28);
        check("ads.doubleclick.net".equals(parsed), "the question name is read from the packet");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TunnelPump pump = new TunnelPump(null, out, list, null, null);
        boolean handled = pump.handlePacket(blockedQuery, blockedQuery.length);
        check(handled, "a blocked query is handled");
        byte[] reply = out.toByteArray();
        check(reply.length > 28, "a reply packet was written");
        check((reply[9] & 0xff) == 17, "the reply is UDP");
        check((reply[20] & 0xff) == 0 && (reply[21] & 0xff) == 53, "the reply comes from port 53");
        check((reply[28 + 3] & 0x0f) == 3, "the blocked answer is NXDOMAIN");

        byte[] allowedQuery = dnsQuery("example.com", 8);
        ByteArrayOutputStream out2 = new ByteArrayOutputStream();
        final byte[] canned = new byte[]{0x12, 0x34, (byte) 0x81, (byte) 0x80, 0, 1, 0, 0, 0, 0, 0, 0};
        TunnelPump pump2 = new TunnelPump(null, out2, list, new TunnelPump.Resolver() {
            public byte[] resolve(byte[] query) { return canned; }
        }, null);
        check(pump2.handlePacket(allowedQuery, allowedQuery.length), "an allowed query is handled");
        byte[] passed = out2.toByteArray();
        check(passed.length == 28 + canned.length, "the allowed query got the upstream answer back");
        check((passed[28] & 0xff) == 0x12, "the upstream answer is copied through");

        ByteArrayOutputStream out3 = new ByteArrayOutputStream();
        TunnelPump pump3 = new TunnelPump(null, out3, list, new TunnelPump.Resolver() {
            public byte[] resolve(byte[] query) { return null; }   // every upstream down
        }, null);
        check(pump3.handlePacket(allowedQuery, allowedQuery.length), "a query with no upstream is still answered");
        byte[] failed = out3.toByteArray();
        check(failed.length > 28, "an answer was written when the upstream failed");
        check(failed.length > 28 && (failed[28 + 3] & 0x0f) == 2, "the failure answer is SERVFAIL, not silence");

        check(!pump2.handlePacket(new byte[]{0x45}, 1), "a runt packet is ignored");
        check(!pump2.handlePacket(new byte[40], 40), "a non-DNS packet is ignored");

        System.out.println("== the screen");
        MainActivity act = new MainActivity();
        PulseView pulse = new PulseView(act);
        PowerButton power = new PowerButton(act);
        BackgroundView bg = new BackgroundView(act);
        TextView status = new TextView(act);
        TextView counterBig = new TextView(act);
        TextView counterLabel = new TextView(act);
        TextView listInfo = new TextView(act);
        TextView updateBox = new TextView(act);
        TextView versionText = new TextView(act);
        LinearLayout content = new LinearLayout(act);
        act.registerView(R.id.pulse, pulse);
        act.registerView(R.id.power, power);
        act.registerView(R.id.bg, bg);
        act.registerView(R.id.status, status);
        act.registerView(R.id.counterBig, counterBig);
        act.registerView(R.id.counterLabel, counterLabel);
        act.registerView(R.id.listInfo, listInfo);
        act.registerView(R.id.updateBox, updateBox);
        act.registerView(R.id.versionText, versionText);
        act.registerView(R.id.content, content);
        act.registerView(R.id.logo, new ImageView(act));
        act.registerView(R.id.title, new TextView(act));
        act.registerView(R.id.subtitle, new TextView(act));
        act.registerView(R.id.credit1, new TextView(act));
        act.registerView(R.id.credit2, new TextView(act));
        act.registerView(R.id.scroll, new ScrollView(act));

        System.out.println("== layout inflation constructors");
        String layoutPath = System.getProperty("mblocker.layout", "res/layout/activity_main.xml");
        String xml = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(layoutPath)), "UTF-8");
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("<([a-zA-Z0-9_.]+)[\\s>]").matcher(xml);
        java.util.Set<String> custom = new java.util.LinkedHashSet<String>();
        while (matcher.find()) {
            if (matcher.group(1).startsWith("com.mdibrahim.")) custom.add(matcher.group(1));
        }
        check(!custom.isEmpty(), "the layout uses custom views");
        for (String cls : custom) {
            Class<?> k = Class.forName(cls);
            try {
                java.lang.reflect.Constructor<?> c2 = k.getConstructor(android.content.Context.class, android.util.AttributeSet.class);
                Object made = c2.newInstance(act, null);
                check(made != null, cls + " inflates with (Context, AttributeSet)");
            } catch (NoSuchMethodException e) {
                fails++;
                System.out.println("FAIL: " + cls + " has no public (Context, AttributeSet) constructor,"
                        + " so LayoutInflater would throw InflateException on launch");
            }
        }
        System.out.println("custom views: " + custom);

        call(act, "onCreate", (Object) null);
        System.out.println("status: " + status.text + " | counter: " + counterBig.text + " | " + listInfo.text);
        check("Off".equals(status.text), "the screen starts off");
        check("0".equals(counterBig.text), "the counter starts at zero");
        check(listInfo.text.contains("domains"), "the list size is shown");
        check(versionText.text.equals("Version " + MainActivity.VERSION), "the version line is set");

        System.out.println("== turn on and off");
        android.content.Context.started.clear();
        power.performClick();
        List<Intent> sent = android.content.Context.started;
        check(!sent.isEmpty(), "turning on asked the service to start");
        check(sent.size() == 1 && BlockerService.ACTION_START.equals(sent.get(0).getAction()), "the start action was sent");
        check("On \u00b7 protecting".equals(status.text), "the status shows on");
        check(power.label().equals("TURN OFF"), "the button flips to TURN OFF");
        check(pulse.isActive(), "the protection circle is pulsing");

        power.performClick();
        check(android.content.Context.started.size() == 2, "turning off asked the service to stop");
        check(BlockerService.ACTION_STOP.equals(android.content.Context.started.get(1).getAction()), "the stop action was sent");
        check("Off".equals(status.text), "the status shows off");
        check(power.label().equals("TURN ON"), "the button flips back to TURN ON");
        check(!pulse.isActive(), "the circle stops pulsing");

        System.out.println("== animation stress");
        for (int i = 0; i < 12; i++) {
            power.performClick();
            pulse.flash();
            call(act, "refreshFromService");
            pulse.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN, 40f, 20f));
            pulse.onTouchEvent(new MotionEvent(MotionEvent.ACTION_UP, 40f, 20f));
            bg.invalidate();
        }
        check(true, "rapid toggling and animating did not throw");
        call(act, "setOn", false);

        System.out.println("== the service over a real tunnel file");
        File tun = new File(System.getProperty("mblocker.tun", "/tmp/mblocker-tun.bin"));
        tun.delete();
        byte[] packet = dnsQuery("tracker.doubleclick.net", 9);
        RandomAccessFile seed = new RandomAccessFile(tun, "rw");
        seed.write(packet);
        seed.close();
        BlockerService.blockedCount.set(0);
        BlockerService.running = false;

        BlockerService svc = new BlockerService();
        Intent start = new Intent();
        start.setAction(BlockerService.ACTION_START);
        svc.onStartCommand(start, 0, 1);
        check(BlockerService.running, "the service reports running after start");
        check(svc.foreground, "the foreground notification is up");

        long deadline = System.currentTimeMillis() + 4000;
        while (BlockerService.running && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
            if (svc.pump() != null && !svc.pump().isRunning()) break;
        }
        check(BlockerService.blockedCount.get() == 1, "the query from the tunnel was blocked (count=" + BlockerService.blockedCount.get() + ")");

        FileInputStream back = new FileInputStream(tun);
        byte[] all = new byte[(int) tun.length()];
        int read = back.read(all);
        back.close();
        check(read == packet.length * 2, "a reply was written back to the tunnel (read " + read + ")");
        if (read > packet.length + 28) {
            check((all[packet.length + 28 + 3] & 0x0f) == 3, "the tunnel reply is NXDOMAIN");
        }

        Intent stop = new Intent();
        stop.setAction(BlockerService.ACTION_STOP);
        svc.onStartCommand(stop, 0, 2);
        check(!BlockerService.running, "the service stops when asked");
        check(!svc.foreground, "the notification is removed on stop");

        System.out.println("== counter animation");
        BlockerService.blockedCount.set(1234);
        call(act, "refreshFromService");
        check("1,234".equals(counterBig.text), "the counter shows the new total with a comma");

        if (fails > 0) {
            System.out.println("FAILED with " + fails + " problem(s)");
            System.exit(1);
        }
        System.out.println("ALL PASS");
    }
}
