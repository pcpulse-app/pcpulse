package com.mdibrahim.mblocker;

/** Reads DNS questions out of raw packets and builds the answers we send back. */
public final class DnsFilter {

    private DnsFilter() {}

    /** The queried name, or null when this is not a well-formed query. */
    public static String queryName(byte[] p, int off, int len) {
        if (p == null || len < 13) return null;
        int end = off + len;
        if (end > p.length) return null;
        int flags = ((p[off + 2] & 0xff) << 8) | (p[off + 3] & 0xff);
        if ((flags & 0x8000) != 0) return null;              // a response, not a query
        int qd = ((p[off + 4] & 0xff) << 8) | (p[off + 5] & 0xff);
        if (qd < 1) return null;
        StringBuilder sb = new StringBuilder();
        int i = off + 12;
        while (i < end) {
            int l = p[i] & 0xff;
            if (l == 0) break;
            if ((l & 0xc0) != 0) return null;                 // compression is invalid in a question
            if (i + 1 + l > end) return null;
            if (sb.length() > 0) sb.append('.');
            for (int k = 0; k < l; k++) {
                char c = (char) (p[i + 1 + k] & 0xff);
                if (c == '.' || c < 0x20) return null;
                sb.append(c);
            }
            i += 1 + l;
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /** Offset just past the question section, or -1 when the packet is malformed. */
    public static int questionEnd(byte[] p, int off, int len) {
        if (p == null || len < 12) return -1;
        int end = off + len;
        if (end > p.length) return -1;
        int i = off + 12;
        while (i < end) {
            int l = p[i] & 0xff;
            if (l == 0) {
                i++;
                if (i + 4 > end) return -1;                    // QTYPE + QCLASS
                return i + 4 - off;
            }
            if ((l & 0xc0) != 0) return -1;
            if (i + 1 + l > end) return -1;
            i += 1 + l;
        }
        return -1;
    }

    /** A "no such domain" answer for a blocked name: same id and question, no answers. */
    public static byte[] nxdomain(byte[] query, int off, int len) {
        int qend = questionEnd(query, off, len);
        if (qend < 12) return null;
        byte[] out = new byte[qend];
        System.arraycopy(query, off, out, 0, qend);
        out[2] = (byte) (0x80 | (query[off + 2] & 0x01));      // QR=1, RD kept
        out[3] = (byte) 0x83;                                  // RA=1, RCODE=3 (NXDOMAIN)
        out[6] = 0; out[7] = 0;                                // answers
        out[8] = 0; out[9] = 0;                                // authority
        out[10] = 0; out[11] = 0;                              // additional
        return out;
    }

    /** A "server failure" answer: the upstream could not be reached. */
    public static byte[] servfail(byte[] query, int off, int len) {
        int qend = questionEnd(query, off, len);
        if (qend < 12) return null;
        byte[] out = new byte[qend];
        System.arraycopy(query, off, out, 0, qend);
        out[2] = (byte) (0x80 | (query[off + 2] & 0x01));      // QR=1, RD kept
        out[3] = (byte) 0x82;                                  // RA=1, RCODE=2 (SERVFAIL)
        out[6] = 0; out[7] = 0;
        out[8] = 0; out[9] = 0;
        out[10] = 0; out[11] = 0;
        return out;
    }

    /** Wraps a DNS answer in the IPv4 + UDP headers needed to write it back to the tunnel. */
    public static byte[] buildUdpReply(byte[] req, int len, byte[] payload) {
        if (req == null || len < 28 || payload == null) return null;
        int ihl = (req[0] & 0x0f) * 4;
        if (ihl < 20 || len < ihl + 8) return null;
        int total = 20 + 8 + payload.length;
        byte[] out = new byte[total];
        out[0] = 0x45;
        out[1] = 0;
        out[2] = (byte) (total >> 8);
        out[3] = (byte) total;
        out[4] = 0; out[5] = 0;
        out[6] = 0x40; out[7] = 0;                             // don't fragment
        out[8] = 64;                                           // ttl
        out[9] = 17;                                           // udp
        out[10] = 0; out[11] = 0;
        System.arraycopy(req, 16, out, 12, 4);                 // src = the request's dst
        System.arraycopy(req, 12, out, 16, 4);                 // dst = the request's src
        int sum = checksum(out, 0, 20);
        out[10] = (byte) (sum >> 8);
        out[11] = (byte) sum;

        int srcPort = ((req[ihl + 2] & 0xff) << 8) | (req[ihl + 3] & 0xff);
        int dstPort = ((req[ihl] & 0xff) << 8) | (req[ihl + 1] & 0xff);
        out[20] = (byte) (srcPort >> 8); out[21] = (byte) srcPort;
        out[22] = (byte) (dstPort >> 8); out[23] = (byte) dstPort;
        int ulen = 8 + payload.length;
        out[24] = (byte) (ulen >> 8); out[25] = (byte) ulen;
        out[26] = 0; out[27] = 0;                              // checksum not computed, allowed for IPv4
        System.arraycopy(payload, 0, out, 28, payload.length);
        return out;
    }

    static int checksum(byte[] b, int off, int len) {
        int sum = 0;
        for (int i = 0; i + 1 < len; i += 2) {
            sum += ((b[off + i] & 0xff) << 8) | (b[off + i + 1] & 0xff);
        }
        if (len % 2 == 1) sum += (b[off + len - 1] & 0xff) << 8;
        while ((sum >> 16) != 0) sum = (sum & 0xffff) + (sum >> 16);
        return (~sum) & 0xffff;
    }
}
