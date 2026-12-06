import com.mdibrahim.mblocker.BlockList;
import com.mdibrahim.mblocker.DnsFilter;
import com.mdibrahim.mblocker.TunnelPump;
import com.mdibrahim.mblocker.UpstreamResolver;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Runs the real packet code against the real internet: a name that is not blocked must come back
 * with a real answer, a blocked name must come back NXDOMAIN, a dead resolver must be skipped in
 * favour of a live one, and a total failure must answer SERVFAIL instead of going silent.
 */
public class RealDns {

    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) fails++;
    }

    static byte[] query(String name, int id) throws Exception {
        ByteArrayOutputStream dns = new ByteArrayOutputStream();
        dns.write(id >> 8); dns.write(id);
        dns.write(0x01); dns.write(0x00);          // standard query, recursion desired
        dns.write(0); dns.write(1);                       // one question
        dns.write(0); dns.write(0);                       // answers
        dns.write(0); dns.write(0);                       // authority
        dns.write(0); dns.write(0);                       // additional
        for (String part : name.split("\\.")) {
            dns.write(part.length());
            for (int i = 0; i < part.length(); i++) dns.write(part.charAt(i));
        }
        dns.write(0); dns.write(0); dns.write(1); dns.write(0); dns.write(1);
        byte[] q = dns.toByteArray();
        int total = 20 + 8 + q.length;
        byte[] p = new byte[total];
        p[0] = 0x45;
        p[2] = (byte) (total >> 8); p[3] = (byte) total;
        p[8] = 64; p[9] = 17;
        p[12] = 10; p[13] = (byte) 111; p[14] = (byte) 222; p[15] = 2;   // the app
        p[16] = 10; p[17] = (byte) 111; p[18] = (byte) 222; p[19] = 1;   // our dns server
        p[20] = (byte) (0x9c); p[21] = 0x40;      // port 40000
        p[22] = 0; p[23] = 53;
        p[24] = (byte) ((8 + q.length) >> 8); p[25] = (byte) (8 + q.length);
        System.arraycopy(q, 0, p, 28, q.length);
        return p;
    }

    static int ipChecksum(byte[] b) {
        int sum = 0;
        for (int i = 0; i + 1 < 20; i += 2) sum += ((b[i] & 0xff) << 8) | (b[i + 1] & 0xff);
        while ((sum >> 16) != 0) sum = (sum & 0xffff) + (sum >> 16);
        return (~sum) & 0xffff;
    }

    public static void main(String[] args) throws Exception {
        BlockList list = new BlockList();
        list.parse("doubleclick.net\ngoogle-analytics.com\napp-measurement.com\n");

        System.out.println("== upstreams");
        List<String> ups = new ArrayList<String>();
        ups.add("192.0.2.1");     // TEST-NET-1: never answers, like a blocked resolver
        ups.add("1.1.1.1");
        UpstreamResolver resolver = new UpstreamResolver(ups, null, 900);
        byte[] q = query("example.com", 0x4321);
        long t = System.currentTimeMillis();
        byte[] raw = resolver.resolve(Arrays.copyOfRange(q, 28, q.length));
        long ms = System.currentTimeMillis() - t;
        check(raw != null, "a dead resolver is skipped and the live one answers (" + ms + " ms)");
        check(raw != null && raw.length > 12 && (raw[3] & 0x0f) == 0, "the answer is NOERROR");
        check(raw != null && raw.length > 12 && ((raw[6] & 0xff) << 8 | (raw[7] & 0xff)) > 0, "the answer carries at least one record");
        check(ms < 6000, "the fallback stays inside a couple of timeouts");

        System.out.println("== through the tunnel");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TunnelPump pump = new TunnelPump(null, out, list, resolver, null);
        byte[] allowed = query("example.com", 0x1111);
        check(pump.handlePacket(allowed, allowed.length), "an allowed query is handled");
        byte[] reply = out.toByteArray();
        check(reply.length > 28, "a reply came back through the tunnel");
        check(reply.length > 28 && ipChecksum(reply) == 0, "the reply IP header checksum is valid");
        check(reply.length > 28 && (reply[9] & 0xff) == 17, "the reply is UDP");
        check(reply.length > 28 && (reply[12] & 0xff) == 10 && (reply[15] & 0xff) == 1, "the reply comes from the tunnel dns address");
        check(reply.length > 28 && (reply[16] & 0xff) == 10 && (reply[19] & 0xff) == 2, "the reply goes back to the app address");
        check(reply.length > 28 && (reply[20] & 0xff) == 0 && (reply[21] & 0xff) == 53, "the reply comes from port 53");
        check(reply.length > 28 && (reply[22] & 0xff) == 0x9c && (reply[23] & 0xff) == 0x40, "the reply goes to the app's port");
        check(reply.length > 28 && (reply[28] & 0xff) == 0x11 && (reply[29] & 0xff) == 0x11, "the dns id is the one the app sent");
        check(reply.length > 28 && (reply[28 + 3] & 0x0f) == 0, "the allowed name resolved: NOERROR");
        int answers = reply.length > 30 ? ((reply[28 + 6] & 0xff) << 8 | (reply[28 + 7] & 0xff)) : 0;
        check(answers > 0, "the allowed name came back with " + answers + " real record(s)");

        System.out.println("== blocked names");
        ByteArrayOutputStream out2 = new ByteArrayOutputStream();
        TunnelPump pump2 = new TunnelPump(null, out2, list, resolver, null);
        byte[] blocked = query("ads.doubleclick.net", 0x2222);
        long t2 = System.currentTimeMillis();
        check(pump2.handlePacket(blocked, blocked.length), "a blocked query is handled");
        byte[] nx = out2.toByteArray();
        check(nx.length > 28 && (nx[28 + 3] & 0x0f) == 3, "the blocked name is NXDOMAIN");
        check(System.currentTimeMillis() - t2 < 50, "the blocked name is refused immediately, without asking anyone");

        System.out.println("== upstream total failure");
        ByteArrayOutputStream out3 = new ByteArrayOutputStream();
        TunnelPump pump3 = new TunnelPump(null, out3, list, new TunnelPump.Resolver() {
            public byte[] resolve(byte[] query) { return null; }
        }, null);
        byte[] asked = query("example.com", 0x3333);
        long t3 = System.currentTimeMillis();
        pump3.handlePacket(asked, asked.length);
        byte[] sf = out3.toByteArray();
        check(sf.length > 28, "a reply is written even when every resolver failed");
        check(sf.length > 28 && (sf[28 + 3] & 0x0f) == 2, "that reply is SERVFAIL, so the app fails fast instead of hanging");
        check(System.currentTimeMillis() - t3 < 50, "the failure answer is immediate");

        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
        if (fails != 0) System.exit(1);
    }
}
