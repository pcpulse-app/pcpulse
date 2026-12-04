package com.mdibrahim.mvideo;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Downloads one file with progress.
 *
 * One long HTTP request for a whole video is what phone networks punish: YouTube's CDN throttles
 * long transfers and carriers reset them, and a reset used to throw away everything already
 * downloaded. So the file is pulled in small ranged chunks, each its own short request, and every
 * failure resumes from the bytes already on disk instead of starting over.
 */
class Fetcher {

    interface Progress {
        void onProgress(long done, long total);
    }

    static class Cancelled extends IOException {
        Cancelled() { super("Cancelled"); }
    }

    interface Flag {
        boolean cancelled();
    }

    /** Test harness only: pretend the connection dies once this many bytes have arrived. */
    static long debugAbortAfter = 0;

    private static final long CHUNK = 1024L * 1024L;   // bytes per request
    private static final long MIN_CHUNK = 128L * 1024L; // smallest request after repeated drops

    /** Says out loud what a silent retry is doing, so a stall is never just a frozen number. */
    interface Say { void say(String s); }
    static volatile Say say;
    /** What the transfer is doing right now and since when, so a stall can name the step it is stuck in. */
    static volatile String phase = "";
    static volatile long phaseAt = 0;
    static volatile String route = "";
    private static void setPhase(String p) { phase = p; phaseAt = System.currentTimeMillis(); }
    private static void tell(String s) { Say x = say; if (x != null) x.say(s); }
    private static final int FAILURES = 12;            // resets we tolerate before giving up

    static void download(File dest, String url, Map<String, String> headers, Progress p, Flag flag) throws IOException {
        //noinspection ResultOfMethodCallIgnored
        dest.delete();
        long expected = -1;
        int failures = 0;
        IOException last = null;
        int lastCode = 0;
        // YouTube's servers throttle long requests, so it keeps small ranges. Everything else gets one
        // long request (one handshake) and only drops to small ranges after a failure.
        boolean throttler = Net.host(url).contains("googlevideo") || Net.host(url).contains("youtube");
        long chunk = throttler ? CHUNK : Long.MAX_VALUE / 4;
        try {
            java.net.InetAddress[] all = java.net.InetAddress.getAllByName(Net.host(url));
            int v6 = 0;
            for (java.net.InetAddress ia : all) if (ia instanceof java.net.Inet6Address) v6++;
            route = Net.host(url) + ": " + all.length + " addr (" + v6 + " IPv6), first " + all[0].getHostAddress();
        } catch (Exception e) {
            route = Net.host(url) + ": lookup failed " + e.getClass().getSimpleName();
        }
        setPhase("starting");

        while (failures < FAILURES) {
            long have = dest.length();
            if (expected > 0 && have >= expected) break;
            if (failures > 0) {
                if (p != null) p.onProgress(have, expected);
                try { Thread.sleep(400L * failures); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            }
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            Map<String, String> h = new LinkedHashMap<>();
            if (headers != null) h.putAll(headers);
            if (!h.containsKey("Accept-Encoding")) h.put("Accept-Encoding", "identity");
            h.put("Range", chunk >= Long.MAX_VALUE / 8 ? "bytes=" + have + "-" : "bytes=" + have + "-" + (have + chunk - 1));
            for (Map.Entry<String, String> e : h.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());

            InputStream in = null;
            OutputStream out = null;
            long got = 0;
            try {
                setPhase("waiting for the server at " + Net.human(have));
                int code = c.getResponseCode();
                setPhase("reading at " + Net.human(have));
                lastCode = code;
                if (code == 416) break;                     // nothing left: we already have it all
                if (code >= 400) throw new IOException("HTTP " + code + " from " + Net.host(url));
                long total = totalFromRange(c.getHeaderField("Content-Range"));
                if (total > 0) expected = total;
                else if (code == 200) {
                    long cl = c.getContentLengthLong();
                    if (cl > 0) expected = cl;
                }
                boolean append = code == 206 && have > 0;
                if (!append && have > 0) {                  // the server ignored the range: start clean
                    //noinspection ResultOfMethodCallIgnored
                    dest.delete();
                    have = 0;
                }
                in = c.getInputStream();
                out = new FileOutputStream(dest, append);
                byte[] buf = new byte[65536];
                int r;
                while ((r = in.read(buf)) != -1) {
                    if (flag != null && flag.cancelled()) throw new Cancelled();
                    out.write(buf, 0, r);
                    have += r;
                    got += r;
                    if (debugAbortAfter > 0 && dest.length() >= debugAbortAfter) {
                        debugAbortAfter = 0;
                        throw new IOException("Software caused connection abort");
                    }
                    if (p != null) p.onProgress(have, expected > 0 ? expected : -1);
                }
            } catch (Cancelled cc) {
                throw cc;
            } catch (IOException io) {
                last = io;                                  // keep what arrived, resume next time
                failures++;
                if (chunk > MIN_CHUNK) chunk = chunk > CHUNK ? CHUNK : chunk / 2;  // a link that keeps dropping gets smaller bites
                tell("Connection dropped at " + Net.human(have) + ", retry " + failures + "/" + FAILURES
                        + " (" + io.getClass().getSimpleName() + ")");
            } finally {
                try { if (out != null) out.close(); } catch (Exception ignored) {}
                try { if (in != null) in.close(); } catch (Exception ignored) {}
                c.disconnect();
            }
            if (got == 0 && failures == 0) failures++;       // a chunk that returned nothing at all
        }

        long size = dest.length();
        if (expected > 0 && size >= expected) return;
        if (expected <= 0 && size > 0 && last == null) return;
        if (last == null && size > 0) return;
        String detail = last == null ? "no data" : last.getClass().getSimpleName()
                + (last.getMessage() == null ? "" : ": " + last.getMessage());
        throw new IOException("stopped at " + Net.human(size)
                + (expected > 0 ? " of " + Net.human(expected) : "")
                + (lastCode > 0 ? " (last HTTP " + lastCode + ")" : "")
                + " · " + detail);
    }

    /** "bytes 0-99/3298778" -> 3298778 */
    static long totalFromRange(String cr) {
        if (cr == null) return -1;
        int slash = cr.lastIndexOf('/');
        if (slash < 0) return -1;
        try { return Long.parseLong(cr.substring(slash + 1).trim()); } catch (Exception e) { return -1; }
    }
}
