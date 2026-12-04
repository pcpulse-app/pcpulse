package com.mdibrahim.mvideo;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/** Small HTTP helper: redirects, gzip, cookies left to the platform, plain strings back. */
class Net {
    static final String UA_DESKTOP =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36";
    static final String UA_PHONE =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36";

    static class Reply {
        int code;
        String body = "";
        String finalUrl = "";
        Map<String, String> headers = new HashMap<>();
    }

    static Reply get(String url, Map<String, String> headers) throws IOException {
        HttpURLConnection c = open(url, headers);
        Reply r = new Reply();
        try {
            r.code = c.getResponseCode();
            r.finalUrl = c.getURL().toString();
            for (Map.Entry<String, java.util.List<String>> e : c.getHeaderFields().entrySet()) {
                if (e.getKey() == null || e.getValue() == null || e.getValue().isEmpty()) continue;
                r.headers.put(e.getKey().toLowerCase(java.util.Locale.US), e.getValue().get(0));
            }
            InputStream in = r.code >= 400 ? c.getErrorStream() : c.getInputStream();
            r.body = read(in);
        } finally {
            c.disconnect();
        }
        return r;
    }

    static String get(String url, String ua) throws IOException {
        Map<String, String> h = new HashMap<>();
        h.put("User-Agent", ua);
        h.put("Accept-Language", "en-US,en;q=0.9");
        Reply r = get(url, h);
        if (r.code >= 400) throw new IOException("HTTP " + r.code + " from " + host(url));
        return r.body;
    }

    static HttpURLConnection open(String url, Map<String, String> headers) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        if (headers != null) for (Map.Entry<String, String> e : headers.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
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
        return s.replace("\\/", "/").replace("\\u0026", "&").replace("\\u002F", "/").replace("&amp;", "&");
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
