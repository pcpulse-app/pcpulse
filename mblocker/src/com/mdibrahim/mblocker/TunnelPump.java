package com.mdibrahim.mblocker;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * The packet loop. Reads IPv4/UDP DNS queries coming through the tunnel, answers blocked names
 * with NXDOMAIN and passes everything else to the upstream resolver.
 */
public final class TunnelPump implements Runnable {

    public interface Resolver {
        byte[] resolve(byte[] query) throws IOException;
    }

    public interface Stats {
        void onBlocked();
        void onAllowed();
    }

    private final InputStream in;
    private final OutputStream out;
    private final BlockList list;
    private final Resolver resolver;
    private final Stats stats;
    private volatile boolean running = true;
    /** Lookups run on a few threads so one slow resolver cannot stall every other app. */
    private final ThreadPoolExecutor pool = new ThreadPoolExecutor(4, 4, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<Runnable>(256), new ThreadPoolExecutor.CallerRunsPolicy());
    private final Object writeLock = new Object();

    public TunnelPump(InputStream in, OutputStream out, BlockList list, Resolver resolver, Stats stats) {
        this.in = in;
        this.out = out;
        this.list = list;
        this.resolver = resolver;
        this.stats = stats;
    }

    public void stop() {
        running = false;
        pool.shutdownNow();
    }

    public boolean isRunning() {
        return running;
    }

    public void run() {
        byte[] buf = new byte[4096];
        while (running) {
            int n;
            try {
                n = in.read(buf);
            } catch (IOException e) {
                break;
            }
            if (n < 0) break;
            if (n == 0) continue;
            final byte[] packet = new byte[n];
            System.arraycopy(buf, 0, packet, 0, n);
            try {
                pool.execute(new Runnable() {
                    public void run() {
                        try {
                            handlePacket(packet, packet.length);
                        } catch (Exception e) {
                            // one bad packet must never stop the tunnel
                        }
                    }
                });
            } catch (Exception e) {
                // the pool is shutting down
            }
        }
    }

    private void write(byte[] reply) {
        if (reply == null) return;
        synchronized (writeLock) {
            try {
                out.write(reply);
            } catch (Exception ignored) {
                // a full tunnel buffer must not stop the loop
            }
        }
    }

    /** Handles one raw IP packet. Returns true when it was a DNS query we answered. */
    public boolean handlePacket(byte[] p, int len) throws IOException {
        if (p == null || len < 28) return false;
        if (((p[0] >> 4) & 0x0f) != 4) return false;
        int ihl = (p[0] & 0x0f) * 4;
        if (ihl < 20 || len < ihl + 8) return false;
        if ((p[9] & 0xff) != 17) return false;                 // UDP only
        int dstPort = ((p[ihl + 2] & 0xff) << 8) | (p[ihl + 3] & 0xff);
        if (dstPort != 53) return false;
        int off = ihl + 8;
        int plen = len - off;
        if (plen < 12) return false;

        String name = DnsFilter.queryName(p, off, plen);
        if (name == null) return false;

        if (list != null && list.blocked(name)) {
            byte[] answer = DnsFilter.nxdomain(p, off, plen);
            write(DnsFilter.buildUdpReply(p, len, answer));
            if (stats != null) stats.onBlocked();
            return true;
        }

        if (resolver != null) {
            byte[] query = new byte[plen];
            System.arraycopy(p, off, query, 0, plen);
            byte[] answer = null;
            try {
                answer = resolver.resolve(query);
            } catch (Exception ignored) {
                answer = null;
            }
            if (answer == null) answer = DnsFilter.servfail(p, off, plen);
            write(DnsFilter.buildUdpReply(p, len, answer));
            if (stats != null) stats.onAllowed();
            return true;
        }
        return false;
    }
}
