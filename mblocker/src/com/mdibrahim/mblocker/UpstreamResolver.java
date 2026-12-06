package com.mdibrahim.mblocker;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Forwards one DNS query to a real resolver. Every upstream is tried in turn with a short
 * timeout, so one unreachable resolver (or a network that blocks it) cannot take the whole
 * device offline: the next one answers. Returns null only when every upstream failed, and the
 * caller then answers SERVFAIL so apps fail fast instead of hanging.
 */
public final class UpstreamResolver implements TunnelPump.Resolver {

    public interface Protector {
        /** Keeps the socket outside our own tunnel, so its traffic is not swallowed. */
        void protect(DatagramSocket socket);
    }

    private final Protector protector;
    private final int timeoutMs;
    private volatile List<String> upstreams;
    private final ThreadLocal<DatagramSocket> socket = new ThreadLocal<DatagramSocket>();

    public UpstreamResolver(List<String> upstreams, Protector protector) {
        this(upstreams, protector, 1200);
    }

    public UpstreamResolver(List<String> upstreams, Protector protector, int timeoutMs) {
        this.upstreams = new ArrayList<String>(upstreams);
        this.protector = protector;
        this.timeoutMs = timeoutMs;
    }

    public void setUpstreams(List<String> next) {
        if (next != null && !next.isEmpty()) upstreams = new ArrayList<String>(next);
    }

    public List<String> upstreams() {
        return upstreams;
    }

    private DatagramSocket socket() throws IOException {
        DatagramSocket s = socket.get();
        if (s == null || s.isClosed()) {
            s = new DatagramSocket();
            if (protector != null) protector.protect(s);
            socket.set(s);
        }
        return s;
    }

    @Override
    public byte[] resolve(byte[] query) {
        if (query == null || query.length < 12) return null;
        for (String host : upstreams) {
            DatagramSocket s;
            try {
                s = socket();
                s.setSoTimeout(timeoutMs);
                InetAddress to = InetAddress.getByName(host);
                s.send(new DatagramPacket(query, query.length, to, 53));
                long deadline = System.currentTimeMillis() + timeoutMs;
                byte[] buf = new byte[4096];
                while (true) {
                    long left = deadline - System.currentTimeMillis();
                    if (left <= 0) break;
                    s.setSoTimeout((int) left);
                    DatagramPacket res = new DatagramPacket(buf, buf.length);
                    s.receive(res);
                    byte[] answer = Arrays.copyOf(res.getData(), res.getLength());
                    // only take the reply that belongs to this query
                    if (answer.length >= 12 && answer[0] == query[0] && answer[1] == query[1]
                            && (answer[2] & 0x80) != 0) {
                        return answer;
                    }
                }
            } catch (Exception e) {
                // try the next upstream
            }
        }
        return null;
    }

    public void close() {
        DatagramSocket s = socket.get();
        if (s != null) {
            try {
                s.close();
            } catch (Exception ignored) {
            }
            socket.remove();
        }
    }
}
