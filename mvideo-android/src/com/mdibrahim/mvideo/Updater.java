package com.mdibrahim.mvideo;

import org.json.JSONArray;
import org.json.JSONObject;

/** Finds the newest release of this app in the pcpulse repo (tag prefix keeps the apps apart). */
class Updater {
    static final String PREFIX = "mvideo-android-v";

    static class Rel {
        String version = "";
        String apkUrl = "";
        String pageUrl = "";
    }

    /** The releases list on GitHub lags for new releases, so ask the tags list first and fetch the newest tag directly. */
    static Rel latest() throws Exception {
        try {
            JSONArray tags = new JSONArray(Net.get("https://api.github.com/repos/pcpulse-app/pcpulse/git/matching-refs/tags/" + PREFIX, "MTube"));
            String best = null;
            for (int i = 0; i < tags.length(); i++) {
                String ref = tags.getJSONObject(i).optString("ref", "");
                String v = ref.substring(ref.indexOf(PREFIX) + PREFIX.length());
                if (best == null || newer(v, best)) best = v;
            }
            if (best != null) {
                JSONObject r = new JSONObject(Net.get("https://api.github.com/repos/pcpulse-app/pcpulse/releases/tags/" + PREFIX + best, "MTube"));
                JSONArray as = r.optJSONArray("assets");
                for (int k = 0; as != null && k < as.length(); k++) {
                    JSONObject a = as.optJSONObject(k);
                    if (a != null && a.optString("name", "").toLowerCase(java.util.Locale.US).endsWith(".apk")) {
                        Rel rel = new Rel();
                        rel.version = best;
                        rel.apkUrl = a.optString("browser_download_url", "");
                        rel.pageUrl = r.optString("html_url", "");
                        if (!rel.apkUrl.isEmpty()) return rel;
                    }
                }
            }
        } catch (Exception ignored) { }
        return fromList();
    }

    static Rel fromList() throws Exception {
        String body = Net.get("https://api.github.com/repos/pcpulse-app/pcpulse/releases?per_page=40", "MTube");
        JSONArray arr = new JSONArray(body);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject r = arr.optJSONObject(i);
            if (r == null) continue;
            String tag = r.optString("tag_name", "");
            if (!tag.startsWith(PREFIX)) continue;
            JSONArray as = r.optJSONArray("assets");
            String apk = null;
            for (int k = 0; as != null && k < as.length(); k++) {
                JSONObject a = as.optJSONObject(k);
                if (a == null) continue;
                if (a.optString("name", "").toLowerCase(java.util.Locale.US).endsWith(".apk")) {
                    apk = a.optString("browser_download_url", "");
                }
            }
            if (apk == null || apk.isEmpty()) continue;
            Rel rel = new Rel();
            rel.version = tag.substring(PREFIX.length());
            rel.apkUrl = apk;
            rel.pageUrl = r.optString("html_url", "");
            return rel;
        }
        return null;
    }

    static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int p = 0, q = 0;
            try { if (i < x.length) p = Integer.parseInt(x[i].trim()); } catch (Exception ignored) {}
            try { if (i < y.length) q = Integer.parseInt(y[i].trim()); } catch (Exception ignored) {}
            if (p != q) return p > q;
        }
        return false;
    }
}
