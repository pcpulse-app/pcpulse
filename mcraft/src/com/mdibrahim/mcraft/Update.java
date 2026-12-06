package com.mdibrahim.mcraft;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Map;

/** Checks the release feed for a newer M Craft build. The app itself never needs the network. */
public final class Update {

    static final String FEED = "https://api.github.com/repos/pcpulse-app/pcpulse/releases?per_page=30";
    static final String TAG_PREFIX = "mcraft-android-v";

    private Update() {}

    /** The newest version tag on the feed, or null when it cannot be read. */
    @SuppressWarnings("unchecked")
    static String newest() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(FEED).openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(6000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            if (c.getResponseCode() != 200) return null;
            InputStream in = c.getInputStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            in.close();
            Object parsed = Json.parse(new String(b.toByteArray(), "UTF-8"));
            if (!(parsed instanceof List)) return null;
            String best = null;
            for (Object o : (List<Object>) parsed) {
                if (!(o instanceof Map)) continue;
                Object tag = ((Map<String, Object>) o).get("tag_name");
                if (tag == null) continue;
                String t = String.valueOf(tag);
                if (!t.startsWith(TAG_PREFIX)) continue;
                String v = t.substring(TAG_PREFIX.length());
                if (best == null || compare(v, best) > 0) best = v;
            }
            return best;
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** -1, 0 or 1, comparing versions like 1.0.10 against 1.0.9 correctly. */
    static int compare(String a, String b) {
        String[] x = a.split("\\.");
        String[] y = b.split("\\.");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length ? num(x[i]) : 0;
            int yi = i < y.length ? num(y[i]) : 0;
            if (xi != yi) return xi > yi ? 1 : -1;
        }
        return 0;
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 0;
        }
    }

    /** The line the app shows after a check. */
    public static String check(String current) {
        String newest = newest();
        if (newest == null) return "Could not check. You are on " + current + ".";
        if (compare(newest, current) > 0) return "Version " + newest + " is out. You have " + current + ".";
        return "You have the newest version (" + current + ").";
    }
}
