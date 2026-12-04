package com.mdibrahim.mvideo;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small HTTP helper: redirects, gzip, cookies left to the platform, plain strings back. */
class Net {
    static final String UA_DESKTOP =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36";
    static final String UA_PHONE =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36";

    /** name=value per cookie domain. TikTok hands out ttwid on the page and then refuses the
     *  video without it, so one session has to span the page and the file. */
    private static final Map<String, Map<String, String>> JAR = new LinkedHashMap<>();

    static synchronized void storeCookies(String url, List<String> setCookie) {
        if (setCookie == null) return;
        for (String line : setCookie) {
            if (line == null) continue;
            String[] parts = line.split(";");
            String pair = parts[0].trim();
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            String name = pair.substring(0, eq).trim();
            String value = pair.substring(eq + 1).trim();
            String domain = host(url);
            for (String a : parts) {
                String at = a.trim();
                if (at.toLowerCase(java.util.Locale.US).startsWith("domain=")) {
                    domain = at.substring(7).trim();
                    if (domain.startsWith(".")) domain = domain.substring(1);
                }
            }
            if (name.isEmpty()) continue;
            Map<String, String> bucket = JAR.get(domain);
            if (bucket == null) { bucket = new LinkedHashMap<>(); JAR.put(domain, bucket); }
            bucket.put(name, value);
        }
    }

    static synchronized String cookieHeader(String host) {
        if (host == null) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Map<String, String>> e : JAR.entrySet()) {
            String d = e.getKey();
            if (!(host.equals(d) || host.endsWith("." + d))) continue;
            for (Map.Entry<String, String> c : e.getValue().entrySet()) {
                if (sb.length() > 0) sb.append("; ");
                sb.append(c.getKey()).append('=').append(c.getValue());
            }
        }
        return sb.toString();
    }

    static class Reply {
        int code;
        String body = "";
        String finalUrl = "";
        Map<String, String> headers = new HashMap<>();
    }

    static Reply get(String url, Map<String, String> headers) throws IOException {
        return get(url, headers, 8000, 20000);
    }

    static Reply get(String url, Map<String, String> headers, int connectMs, int readMs) throws IOException {
        HttpURLConnection c = open(url, headers, connectMs, readMs);
        Reply r = new Reply();
        try {
            r.code = c.getResponseCode();
            r.finalUrl = c.getURL().toString();
            for (Map.Entry<String, java.util.List<String>> e : c.getHeaderFields().entrySet()) {
                if (e.getKey() == null || e.getValue() == null || e.getValue().isEmpty()) continue;
                r.headers.put(e.getKey().toLowerCase(java.util.Locale.US), e.getValue().get(0));
            }
            storeCookies(r.finalUrl, c.getHeaderFields().get("Set-Cookie"));
            InputStream in = r.code >= 400 ? c.getErrorStream() : c.getInputStream();
            r.body = read(in);
        } finally {
            c.disconnect();
        }
        return r;
    }

    static String get(String url, String ua) throws IOException {
        return get(url, ua, 8000, 20000);
    }

    static String get(String url, String ua, int connectMs, int readMs) throws IOException {
        Map<String, String> h = new HashMap<>();
        h.put("User-Agent", ua);
        h.put("Accept-Language", "en-US,en;q=0.9");
        Reply r = get(url, h, connectMs, readMs);
        if (r.code >= 400) throw new IOException("HTTP " + r.code + " from " + host(url));
        return r.body;
    }

    static HttpURLConnection open(String url, Map<String, String> headers) throws IOException {
        return open(url, headers, 8000, 20000);
    }

    static HttpURLConnection open(String url, Map<String, String> headers, int connectMs, int readMs)
            throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(connectMs);
        c.setReadTimeout(readMs);
        if (headers != null) for (Map.Entry<String, String> e : headers.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
        String ck = cookieHeader(host(url));
        if (!ck.isEmpty()) c.setRequestProperty("Cookie", ck);
        return c;
    }

    static String read(InputStream in) throws IOException {
        if (in == null) return "";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int r;
        while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
        in.close();
        return bos.toString("UTF-8");
    }

    static String host(String url) {
        try { return new URL(url).getHost(); } catch (Exception e) { return url; }
    }

    static String unescape(String s) {
        return s.replace("\\/", "/").replace("\\u0026", "&").replace("\\u002F", "/")
                .replace("\\u0025", "%").replace("&amp;", "&");
    }

    /** Headers a file download needs: the agent the page was read with, its referer, and the cookies. */
    static Map<String, String> downloadHeaders(Media.Option o, String url) {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("User-Agent", o.agent == null || o.agent.isEmpty() ? UA_DESKTOP : o.agent);
        if (o.referer != null && !o.referer.isEmpty()) h.put("Referer", o.referer);
        else if (host(url).contains("fbcdn")) h.put("Referer", "https://www.facebook.com/");
        else if (host(url).contains("googlevideo") || host(url).contains("youtube"))
            h.put("Referer", "https://www.youtube.com/");
        String ck = cookieHeader(host(url));
        if (!ck.isEmpty()) h.put("Cookie", ck);
        return h;
    }

    static String human(long bytes) {
        if (bytes <= 0) return "";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(java.util.Locale.US, "%.0f MB", bytes / 1048576.0);
    }

    static String dur(long sec) {
        if (sec <= 0) return "";
        long m = sec / 60, s = sec % 60;
        return m + ":" + (s < 10 ? "0" : "") + s;
    }
}
