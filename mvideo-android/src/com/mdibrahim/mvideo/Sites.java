package com.mdibrahim.mvideo;

import org.json.JSONArray;
import org.json.JSONObject;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns a link into downloadable qualities. One method per site, plus the dispatcher. */
class Sites {

    /** Set once at startup: the browser fallback needs a Context and cannot take one here. */
    static volatile android.content.Context APP;

    static Media resolve(String rawUrl) throws Exception {
        String url = rawUrl == null ? "" : rawUrl.trim();
        if (url.isEmpty()) throw new Exception("Paste a link first.");
        if (!url.startsWith("http")) url = "https://" + url;
        String host = Net.host(url).toLowerCase(Locale.US);
        if (host.contains("youtu.be") || host.contains("youtube.com")) return youtube(url);
        if (host.contains("tiktok.com")) return tiktok(url);
        if (host.contains("twitter.com") || host.contains("x.com")) return x(url);
        if (host.contains("facebook.com") || host.contains("fb.watch")) return facebook(url);
        if (host.contains("instagram.com")) return instagram(url);
        throw new Exception("That site is not supported. YouTube, TikTok, Instagram, Facebook and X are.");
    }

    // ---------------- YouTube (extractor library) ----------------

    static Media youtube(String url) throws Exception {
        StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube, url);
        Media m = new Media();
        m.site = "YouTube";
        m.title = info.getName();
        m.author = info.getUploaderName();
        m.durationSec = info.getDuration();

        // best M4A audio: muxing needs AAC, so opus is no use here
        AudioStream audio = null;
        for (AudioStream a : info.getAudioStreams()) {
            if (a.getFormat() != MediaFormat.M4A) continue;
            if (audio == null || a.getAverageBitrate() > audio.getAverageBitrate()) audio = a;
        }
        long audioBits = audio == null ? 0 : Math.max(1, audio.getAverageBitrate()) * 1000L; // kbps -> bps

        // a muxed MP4 needs no merging: take those first
        Map<Integer, VideoStream> muxed = new LinkedHashMap<>();
        Map<Integer, VideoStream> videoOnly = new LinkedHashMap<>();
        for (VideoStream v : info.getVideoStreams()) {
            if (v.getFormat() != MediaFormat.MPEG_4 || v.getHeight() <= 0) continue;
            Integer k = v.getHeight();
            if (!muxed.containsKey(k) || v.getBitrate() > muxed.get(k).getBitrate()) muxed.put(k, v);
        }
        for (VideoStream v : info.getVideoOnlyStreams()) {
            if (v.getFormat() != MediaFormat.MPEG_4 || v.getHeight() <= 0) continue;
            Integer k = v.getHeight();
            if (!videoOnly.containsKey(k) || v.getBitrate() > videoOnly.get(k).getBitrate()) videoOnly.put(k, v);
        }
        if (muxed.isEmpty() && (videoOnly.isEmpty() || audio == null))
            throw new Exception("No downloadable MP4 for this video.");

        List<Integer> heights = new ArrayList<>();
        for (Integer h : muxed.keySet()) if (!heights.contains(h)) heights.add(h);
        for (Integer h : videoOnly.keySet()) if (!heights.contains(h)) heights.add(h);
        Collections.sort(heights, Collections.reverseOrder());

        for (Integer h : heights) {
            VideoStream vm = muxed.get(h);
            if (vm != null) {
                m.add(h + "p", "MP4 · " + estimate(vm.getBitrate(), m.durationSec), vm.getUrl(), null, h);
            } else {
                VideoStream v = videoOnly.get(h);
                long bits = v.getBitrate() + audioBits;
                m.add(h + "p", "MP4 with sound · " + estimate(bits, m.durationSec), v.getUrl(), audio.getUrl(), h);
            }
        }
        return m;
    }

    static String estimate(long bitsPerSec, long sec) {
        if (bitsPerSec <= 0 || sec <= 0) return "size unknown";
        return "~" + Net.human(bitsPerSec * sec / 8);
    }

    // ---------------- X / Twitter ----------------

    static final Pattern STATUS = Pattern.compile("/status(?:es)?/(\\d+)");

    /** A definite answer about a post ("photos, not a video"), as opposed to a route that failed. */
    static class Answer extends Exception {
        Answer(String s) { super(s); }
    }

    static String xUser(String url) {
        Matcher m = Pattern.compile("(?:x|twitter)\\.com/([^/]+)/status").matcher(url);
        return m.find() ? m.group(1) : "";
    }

    static String shortReason(Exception e) {
        String s = e.getMessage();
        if (s == null || s.isEmpty()) s = e.getClass().getSimpleName();
        s = s.replace("\n", " ");
        if (s.length() > 90) s = s.substring(0, 87) + "...";
        return s;
    }

    /**
     * X's own syndication host is the cleanest reader, but some networks cannot reach it at all
     * (it times out), so it gets a short timeout and the mirrors behind it always get a turn.
     */
    static Media x(String url) throws Exception {
        Matcher mt = STATUS.matcher(url);
        if (!mt.find()) throw new Exception("That X link has no post id.");
        final String id = mt.group(1);
        final String user = xUser(url);
        StringBuilder tried = new StringBuilder();

        try {
            JSONObject j = new JSONObject(Net.get(
                    "https://cdn.syndication.twimg.com/tweet-result?id=" + id + "&token=a",
                    Net.UA_DESKTOP, 6000, 12000));
            if (j.optString("__typename", "").contains("Tombstone")) {
                tried.append("X page: needs a login. ");
            } else {
                return xFromSyndication(j);
            }
        } catch (Answer a) {
            throw a;
        } catch (Exception e) {
            tried.append("X page: ").append(shortReason(e)).append(". ");
        }

        String[][] mirrors = {
                {"api.fxtwitter.com", "https://api.fxtwitter.com/status/" + id},
                {"api.fixupx.com", "https://api.fixupx.com/status/" + id},
                {"api.vxtwitter.com", user.isEmpty()
                        ? "https://api.vxtwitter.com/status/" + id
                        : "https://api.vxtwitter.com/" + user + "/status/" + id},
        };
        for (String[] mirror : mirrors) {
            try {
                return xFromMirror(mirror[1]);
            } catch (Answer a) {
                throw a;
            } catch (Exception e) {
                tried.append(mirror[0]).append(": ").append(shortReason(e)).append(". ");
            }
        }
        throw new Exception("Could not read that X post. Tried: " + tried.toString().trim());
    }

    static Media xFromSyndication(JSONObject j) throws Exception {
        Media m = new Media();
        m.site = "X";
        String text = j.optString("text", "");
        m.title = text.isEmpty() ? "X post" : (text.length() > 90 ? text.substring(0, 90) + "…" : text);
        JSONObject user = j.optJSONObject("user");
        if (user != null) m.author = user.optString("name", "");
        List<JSONObject> videos = new ArrayList<>();
        JSONArray md = j.optJSONArray("mediaDetails");
        boolean photos = collectVideos(m, md, videos);
        // a post that only quotes a video still deserves to work
        if (videos.isEmpty()) {
            JSONObject quoted = j.optJSONObject("quoted_tweet");
            if (quoted != null) photos = collectVideos(m, quoted.optJSONArray("mediaDetails"), videos) || photos;
        }
        if (videos.isEmpty())
            throw new Answer(photos ? "That post has photos, not a video." : "That post has no video in it.");
        addXOptions(m, videos);
        return m;
    }

    /** Asks for one byte and reads the total from Content-Range. -1 when the host will not say. */
    static long realSize(String url) {
        try {
            java.util.Map<String, String> h = new LinkedHashMap<>();
            h.put("User-Agent", Net.UA_DESKTOP);
            h.put("Range", "bytes=0-0");
            h.put("Accept-Encoding", "identity");
            java.net.HttpURLConnection c = Net.open(url, h, 4000, 4000);
            try {
                int code = c.getResponseCode();
                if (code == 206) return Fetcher.totalFromRange(c.getHeaderField("Content-Range"));
                if (code == 200) return c.getContentLengthLong();
                return -1;
            } finally {
                c.disconnect();
            }
        } catch (Exception e) {
            return -1;
        }
    }

    /** The mirror endpoints (fxtwitter family) answer with {tweet:{media:{videos:[...]}}}. */
    static Media xFromMirror(String apiUrl) throws Exception {
        JSONObject j = new JSONObject(Net.get(apiUrl, Net.UA_DESKTOP, 7000, 15000));
        JSONObject t = j.optJSONObject("tweet");
        if (t == null) throw new Exception("no post in the answer");
        JSONObject media = t.optJSONObject("media");
        JSONArray vids = media == null ? null : media.optJSONArray("videos");
        if (vids == null || vids.length() == 0) throw new Answer("That post has no video in it.");
        Media m = new Media();
        m.site = "X";
        String text = t.optString("text", "");
        m.title = text.isEmpty() ? "X post" : (text.length() > 90 ? text.substring(0, 90) + "…" : text);
        JSONObject author = t.optJSONObject("author");
        if (author != null) m.author = author.optString("name", "");

        // every mp4 variant is offered, so he can pick the size himself instead of getting one
        List<Object[]> picks = new ArrayList<>();
        for (int i = 0; i < vids.length(); i++) {
            JSONObject v = vids.optJSONObject(i);
            if (v == null) continue;
            int dur = v.optInt("duration", 0);
            if (m.durationSec <= 0 && dur > 0) m.durationSec = dur;
            JSONArray vars = v.optJSONArray("variants");
            for (int k = 0; vars != null && k < vars.length(); k++) {
                JSONObject va = vars.optJSONObject(k);
                if (va == null) continue;
                if (!va.optString("content_type", "").startsWith("video/mp4")) continue;
                String u = va.optString("url", "");
                if (u.isEmpty()) continue;
                boolean seen = false;
                for (Object[] p : picks) if (u.equals(p[3])) seen = true;
                if (seen) continue;
                int h = va.optInt("height", 0), w = va.optInt("width", 0), br = va.optInt("bitrate", 0);
                if (w <= 0 || h <= 0) {
                    // the mirror leaves the size out of the JSON, but the file address carries it
                    Matcher wh = Pattern.compile("/(\\d{2,4})x(\\d{2,4})/").matcher(u);
                    if (wh.find()) {
                        w = Integer.parseInt(wh.group(1));
                        h = Integer.parseInt(wh.group(2));
                    }
                }
                picks.add(new Object[]{w, h, br, u});
            }
        }
        if (picks.isEmpty()) throw new Answer("That post has no video in it.");
        Collections.sort(picks, (a, b) -> {
            int ha = (Integer) a[1], hb = (Integer) b[1];
            if (ha != hb) return hb - ha;
            return ((Integer) b[2]) - ((Integer) a[2]);
        });
        for (Object[] pick : picks) {
            int w = (Integer) pick[0], h = (Integer) pick[1], br = (Integer) pick[2];
            String u = (String) pick[3];
            String label = (w > 0 && h > 0) ? w + "x" + h : (h > 0 ? h + "p" : "MP4");
            // the real size from the file itself; a bitrate estimate was off by more than 2x, so no guess
            long real = realSize(u);
            m.add(label, real > 0 ? "MP4 · " + Net.human(real) : "MP4", u, null, h);
        }
        if (m.options.isEmpty()) throw new Answer("That post has no video in it.");
        return m;
    }

    /** Pulls the mp4 variants out of mediaDetails. Returns true when it saw photos and no video. */
    static boolean collectVideos(Media m, JSONArray md, List<JSONObject> out) {
        boolean photos = false;
        for (int i = 0; md != null && i < md.length(); i++) {
            JSONObject media = md.optJSONObject(i);
            if (media == null) continue;
            JSONObject vi = media.optJSONObject("video_info");
            if (vi == null) {
                if ("photo".equals(media.optString("type", ""))) photos = true;
                continue;
            }
            long dm = vi.optLong("duration_millis", 0);
            if (dm > 0 && m.durationSec <= 0) m.durationSec = dm / 1000;
            JSONArray vs = vi.optJSONArray("variants");
            for (int k = 0; vs != null && k < vs.length(); k++) {
                JSONObject v = vs.optJSONObject(k);
                if (v == null) continue;
                if (!v.optString("content_type", "").startsWith("video/mp4")) continue;
                out.add(v);
            }
        }
        return photos;
    }

    static void addXOptions(Media m, List<JSONObject> videos) {
        Collections.sort(videos, (a, b) -> b.optInt("bitrate", 0) - a.optInt("bitrate", 0));
        Map<String, Boolean> seen = new LinkedHashMap<>();
        for (JSONObject v : videos) {
            String u = v.optString("url", "");
            if (u.isEmpty() || seen.containsKey(u)) continue;
            seen.put(u, true);
            int br = v.optInt("bitrate", 0);
            String size = br > 0 && m.durationSec > 0 ? Net.human(br * m.durationSec / 8) : "";
            m.add(br > 0 ? (br / 1000) + " kbps" : "MP4", size.isEmpty() ? "MP4" : "MP4 · " + size, u, null, 0);
        }
    }

    // ---------------- Facebook ----------------

    static final Pattern FB_ID =
            Pattern.compile("(?:videos/(?:[^/]+/)?|/video\\.php\\?v=|/watch/\\?v=|/reel/)(\\d{6,})");

    /**
     * Facebook hands out several different pages for the same video: share links (/share/r/, /share/v/)
     * redirect to the real page, canonical /videos/ links carry "video_id", and the embed endpoints
     * carry hd_src/sd_src for anything public. Reels and private videos answer with a login wall or
     * "Video Unavailable" instead, which is a different thing from "no video here" and is reported as
     * such.
     */
    static Media facebook(String url) throws Exception {
        Media m = new Media();
        m.site = "Facebook";
        StringBuilder diag = new StringBuilder();
        Net.Reply page = null;
        String finalUrl = url;
        String problem = "";

        // 1. follow the link. Share links redirect to the page that actually holds the video.
        try {
            page = Net.get(url, fbHeaders(false));
            finalUrl = page.finalUrl == null || page.finalUrl.isEmpty() ? url : page.finalUrl;
            fillFacebook(m, page.body);
            diag.append("page HTTP ").append(page.code).append(" ").append(shortUrl(finalUrl))
                    .append(" (").append(pageKind(page.body)).append(")");
        } catch (Exception e) {
            problem = "Facebook refused the page (" + e.getMessage() + ").";
            diag.append("page failed: ").append(e.getMessage());
        }

        // 2. some share links answer with a page that only moves in the browser (meta refresh or
        //    script). An HTTP client does not follow that, so follow it by hand, once.
        if (m.options.isEmpty() && page != null) {
            String hop = pageRedirect(page.body);
            if (hop != null) {
                try {
                    Net.Reply p2 = Net.get(absolute(finalUrl, hop), fbHeaders(false));
                    fillFacebook(m, p2.body);
                    diag.append("; then ").append(shortUrl(p2.finalUrl)).append(" HTTP ").append(p2.code)
                            .append(" (").append(pageKind(p2.body)).append(")");
                    if (m.options.isEmpty()) { page = p2; finalUrl = p2.finalUrl; }
                } catch (Exception e) {
                    diag.append("; then failed: ").append(e.getMessage());
                }
            }
        }

        // 3. the phone version of the page sometimes carries the video where the desktop shell
        //    does not, so ask once with a phone agent before giving up
        if (m.options.isEmpty()) {
            try {
                Net.Reply p3 = Net.get(url, fbHeaders(true));
                fillFacebook(m, p3.body);
                diag.append("; phone agent ").append(shortUrl(p3.finalUrl)).append(" HTTP ").append(p3.code)
                        .append(" (").append(pageKind(p3.body)).append(")");
            } catch (Exception e) {
                diag.append("; phone agent failed: ").append(e.getMessage());
            }
        }

        // 4. a numeric id, from the link, the page it landed on, the page body, or the "next=" a
        //    login wall carries (that is where the canonical address hides)
        String id = null;
        Matcher mt = FB_ID.matcher(finalUrl);
        if (mt.find()) id = mt.group(1);
        if (id == null && page != null) {
            Matcher m2 = Pattern.compile("\"video_id\":\"(\\d+)\"").matcher(page.body);
            if (m2.find()) id = m2.group(1);
        }
        if (id == null && page != null) {
            Matcher m3 = Pattern.compile("(?:/reel/|/videos/(?:[^/\"]+/)?)(\\d{6,})").matcher(page.body);
            if (m3.find()) id = m3.group(1);
        }
        if (id == null) {
            Matcher nx = Pattern.compile("next(?:=|%3D)([^\"'&<>]+)")
                    .matcher(finalUrl + " " + (page == null ? "" : page.body));
            if (nx.find()) {
                try {
                    String dec = java.net.URLDecoder.decode(
                            java.net.URLDecoder.decode(nx.group(1), "UTF-8"), "UTF-8");
                    Matcher m4 = FB_ID.matcher(dec);
                    if (m4.find()) id = m4.group(1);
                    diag.append("; next ").append(shortUrl(dec));
                } catch (Exception ignored) {}
            }
        }
        // 4b. last resort: let the real browser engine follow the link and read where it lands
        if (id == null && APP != null) {
            String landed = FbWeb.finalUrl(APP, url, 12000);
            if (landed != null && !landed.isEmpty()) {
                diag.append("; browser landed on ").append(shortUrl(landed));
                Matcher w1 = FB_ID.matcher(landed);
                if (w1.find()) {
                    id = w1.group(1);
                } else {
                    Matcher w2 = Pattern.compile("next(?:=|%3D)([^\"'&<>]+)").matcher(landed);
                    if (w2.find()) {
                        try {
                            Matcher w3 = FB_ID.matcher(
                                    java.net.URLDecoder.decode(w2.group(1), "UTF-8"));
                            if (w3.find()) id = w3.group(1);
                        } catch (Exception ignored) {}
                    }
                }
            }
        }
        diag.append("; id ").append(id == null ? "not found" : id);

        // 5. the embed plugin resolves a link on its own. Ask it about the link we were given and
        //    about the page it landed on.
        if (m.options.isEmpty()) {
            String[] targets = new String[] { finalUrl, url };
            for (String target : targets) {
                if (!m.options.isEmpty()) break;
                try {
                    Net.Reply p = Net.get("https://www.facebook.com/plugins/video.php?href="
                            + java.net.URLEncoder.encode(target, "UTF-8"), embedHeaders(finalUrl));
                    fillFacebook(m, p.body);
                    diag.append("; embed HTTP ").append(p.code).append(" (").append(pageKind(p.body)).append(")");
                } catch (Exception e) {
                    diag.append("; embed failed: ").append(e.getMessage());
                }
            }
        }

        // 6. and the plain embed endpoint takes a numeric id
        if (m.options.isEmpty() && id != null) {
            try {
                Net.Reply p = Net.get("https://www.facebook.com/video/embed?video_id=" + id, embedHeaders(finalUrl));
                fillFacebook(m, p.body);
                diag.append("; id embed HTTP ").append(p.code).append(" (").append(pageKind(p.body)).append(")");
            } catch (Exception e) {
                diag.append("; id embed failed: ").append(e.getMessage());
            }
        }

        if (m.options.isEmpty()) {
            String head = problem.isEmpty()
                    ? "Facebook did not return a video for this link." : problem;
            throw new Exception(head + "\nWhere it stopped: " + diag);
        }
        if (m.title.isEmpty()) m.title = "Facebook video";
        return m;
    }

    /** A compact label for what Facebook actually sent, so a screenshot names the stage that failed. */
    static String pageKind(String html) {
        if (html == null || html.isEmpty()) return "empty page";
        String lower = html.toLowerCase(java.util.Locale.US);
        if (lower.contains("video unavailable")) return "video unavailable";
        if (lower.contains("checkpoint") || lower.contains("login_form") || lower.contains("/login/")
                || lower.contains("you must log in")) return "login wall";
        if (lower.contains("unsupported browser") || lower.contains("consent")) return "consent page";
        if (first(html, "hd_src", "playable_url", "browser_native_hd_url", "og:video") != null)
            return "video fields present";
        if (html.length() < 3000) return "short page " + html.length() + " chars";
        return "no video fields, " + (html.length() / 1024) + " KB";
    }

    static String shortUrl(String url) {
        if (url == null || url.isEmpty()) return "?";
        String s = url;
        int q = s.indexOf('?');
        if (q > 0) s = s.substring(0, q);
        s = s.replace("https://www.facebook.com", "fb").replace("https://web.facebook.com", "fb")
                .replace("https://m.facebook.com", "m.fb").replace("https://mbasic.facebook.com", "mbasic");
        if (s.length() > 64) s = s.substring(0, 61) + "...";
        return s;
    }

    /** meta refresh or a script redirect: a browser follows it, a plain HTTP client does not. */
    static String pageRedirect(String html) {
        if (html == null) return null;
        Matcher r = Pattern.compile("http-equiv=[\"']refresh[\"'][^>]*content=[\"'][^\"']*url=([^\"']+)",
                Pattern.CASE_INSENSITIVE).matcher(html);
        if (r.find()) return r.group(1).trim();
        Matcher k = Pattern.compile("location\\.replace\\(\\s*[\"']([^\"']+)[\"']").matcher(html);
        if (k.find()) return k.group(1);
        Matcher j = Pattern.compile("(?:window\\.)?location(?:\\.href)?\\s*=\\s*[\"']([^\"']+)[\"']").matcher(html);
        if (j.find()) return j.group(1);
        return null;
    }

    static String absolute(String base, String href) {
        if (href.startsWith("http")) return href;
        if (href.startsWith("//")) return "https:" + href;
        try {
            return new java.net.URL(new java.net.URL(base), href).toString();
        } catch (Exception e) {
            return href;
        }
    }

    /** Pulls whatever media addresses a Facebook page carries into the option list. */
    static void fillFacebook(Media m, String html) {
        if (html == null || html.isEmpty()) return;
        if (m.title.isEmpty()) {
            String t = grab(html, "title");
            if (t == null) t = metaContent(html, "og:title");
            if (t != null && !t.isEmpty() && !"Facebook".equals(t)) m.title = t;
        }
        String hd = first(html, "hd_src", "playable_url_quality_hd", "browser_native_hd_url");
        String sd = first(html, "sd_src", "playable_url", "browser_native_sd_url");
        if (hd == null) hd = metaContent(html, "og:video");
        if (sd == null) sd = metaContent(html, "og:video:url");
        if (hd != null && !hd.equals(sd)) m.add("HD", "MP4", hd, null, 0);
        if (sd != null) m.add("SD", "MP4", sd, null, 0);
        // two videos in one post (a carousel) come as a list
        Matcher list = Pattern.compile("\"playable_url\":\"([^\"]+)\"").matcher(html);
        while (list.find()) {
            String u = Net.unescape(list.group(1));
            boolean seen = false;
            for (Media.Option o : m.options) if (u.equals(o.videoUrl)) seen = true;
            if (!seen) m.add("Video " + (m.options.size() + 1), "MP4", u, null, 0);
        }
    }

    static String first(String html, String... keys) {
        for (String k : keys) {
            String v = grab(html, k);
            if (v != null && !v.isEmpty()) return v;
        }
        return null;
    }

    static String metaContent(String html, String property) {
        Matcher m = Pattern.compile("<meta[^>]+(?:property|name)=\"" + Pattern.quote(property)
                + "\"[^>]+content=\"([^\"]+)\"", Pattern.CASE_INSENSITIVE).matcher(html);
        return m.find() ? Net.unescape(m.group(1)) : null;
    }

    /** Turns the page Facebook actually sent into something a person can act on. */
    static String facebookProblem(String html) {
        String lower = html == null ? "" : html.toLowerCase(java.util.Locale.US);
        if (lower.contains("video unavailable"))
            return "Facebook says this video is unavailable or private, or it needs a login.";
        if (lower.contains("checkpoint") || lower.contains("/login/") || lower.contains("login_form")
                || lower.contains("you must log in"))
            return "Facebook only shows this video to people signed in, so M Tube cannot fetch it.";
        if (lower.contains("unsupported browser") || lower.contains("consent"))
            return "Facebook asked for a login or a consent step before it would show this video.";
        return "Facebook did not return a video for this link.";
    }

    static String grab(String html, String key) {
        Matcher m = Pattern.compile("\"" + key + "\":\"([^\"]+)\"").matcher(html);
        if (!m.find()) return null;
        return Net.unescape(m.group(1));
    }

    // ---------------- TikTok ----------------

    static final Pattern REHYDRATION =
            Pattern.compile("<script id=\"__UNIVERSAL_DATA_FOR_REHYDRATION__\" type=\"application/json\">(.*?)</script>", Pattern.DOTALL);

    static Media tiktok(String url) throws Exception {
        String finalUrl = url;
        String host = Net.host(url);
        if (host.contains("vm.tiktok.com") || host.contains("vt.tiktok.com")) {
            finalUrl = Net.get(url, headers()).finalUrl;
        }
        Matcher mt = Pattern.compile("/video/(\\d+)").matcher(finalUrl);
        if (!mt.find()) throw new Exception("That TikTok link has no video id.");
        String id = mt.group(1);

        // TikTok serves two different page layouts: the desktop one puts the item in
        // webapp.video-detail, the phone one in webapp.reflow.video.detail. Both keep it in
        // itemInfo.itemStruct, so look for that instead of a fixed key, and try both agents.
        JSONObject item = null;
        String problem = "";
        String agent = Net.UA_DESKTOP;
        String[] agents = {Net.UA_DESKTOP, Net.UA_PHONE};
        for (int attempt = 0; attempt < agents.length && item == null; attempt++) {
            String page = Net.get(finalUrl, agents[attempt]);
            Matcher sc = REHYDRATION.matcher(page);
            if (!sc.find()) { problem = "the page carried no video data"; continue; }
            JSONObject root = new JSONObject(sc.group(1));
            JSONObject scope = root.optJSONObject("__DEFAULT_SCOPE__");
            if (scope == null) { problem = "the page carried no video data"; continue; }
            for (java.util.Iterator<String> it = scope.keys(); it.hasNext(); ) {
                JSONObject v = scope.optJSONObject(it.next());
                if (v == null) continue;
                JSONObject info = v.optJSONObject("itemInfo");
                JSONObject struct = info == null ? null : info.optJSONObject("itemStruct");
                if (struct != null) { item = struct; agent = agents[attempt]; break; }
                int code = v.optInt("statusCode", 0);
                if (code != 0) {
                    String msg = v.optString("statusMsg", v.optString("statusMessage", ""));
                    problem = msg.isEmpty() ? ("status " + code) : msg;
                }
            }
        }
        if (item == null) {
            throw new Exception("TikTok would not show this video" + (problem.isEmpty() ? "" : " (" + problem + ")") + ".");
        }

        Media m = new Media();
        m.site = "TikTok";
        m.title = item.optString("desc", "TikTok video");
        JSONObject author = item.optJSONObject("author");
        if (author != null) m.author = author.optString("uniqueId", "");
        JSONObject video = item.optJSONObject("video");
        if (video == null) throw new Exception("TikTok returned no video for this link.");
        m.durationSec = video.optLong("duration", 0);

        // playAddr is the clean stream; downloadAddr is the one with the TikTok logo burned in
        String play = video.optString("playAddr", "");
        JSONArray bitrates = video.optJSONArray("bitrateInfo");
        Map<Integer, String> byHeight = new LinkedHashMap<>();
        Map<Integer, Long> rateOf = new LinkedHashMap<>();
        for (int i = 0; bitrates != null && i < bitrates.length(); i++) {
            JSONObject b = bitrates.optJSONObject(i);
            if (b == null) continue;
            Object pa = b.opt("PlayAddr");
            String u = "";
            if (pa instanceof JSONObject) {
                JSONArray urls = ((JSONObject) pa).optJSONArray("UrlList");
                if (urls != null && urls.length() > 0) u = urls.optString(0, "");
            } else if (pa instanceof String) {
                u = (String) pa;
            }
            if (u.isEmpty()) continue;
            int h = gearHeight(b.optString("GearName", ""));
            long br = b.optLong("Bitrate", 0);
            if (!byHeight.containsKey(h) || br > rateOf.get(h)) {
                byHeight.put(h, u);
                rateOf.put(h, br);
            }
        }
        if (byHeight.isEmpty() && !play.isEmpty()) byHeight.put(0, play);
        if (byHeight.isEmpty()) throw new Exception("TikTok returned no video address for this link.");
        List<Integer> heights = new ArrayList<>(byHeight.keySet());
        Collections.sort(heights, Collections.reverseOrder());
        for (Integer h : heights) {
            long br = rateOf.containsKey(h) ? rateOf.get(h) : 0;
            String size = br > 0 && m.durationSec > 0 ? Net.human(br * m.durationSec / 8) : "";
            Media.Option o = new Media.Option();
            o.label = h > 0 ? h + "p" : "MP4";
            o.note = size.isEmpty() ? "MP4, no watermark" : "MP4, no watermark \u00b7 ~" + size;
            o.videoUrl = byHeight.get(h);
            o.height = h;
            o.agent = agent;
            o.referer = "https://www.tiktok.com/";
            m.options.add(o);
        }
        if (m.options.isEmpty()) throw new Exception("TikTok returned no video address for this link.");
        return m;
    }

    /** TikTok gear names look like normal_540_0 or adapt_lower_720_1; keep the resolution in them. */
    static int gearHeight(String gear) {
        Matcher m = Pattern.compile("(\\d{3,4})").matcher(gear);
        int best = 0;
        while (m.find()) {
            int v = Integer.parseInt(m.group(1));
            if (v >= 144 && v <= 4320) best = v;
        }
        return best;
    }

    // ---------------- Instagram ----------------

    static Media instagram(String url) throws Exception {
        // Instagram stopped serving public reels to anonymous requests; both the __a=1 route
        // and the embed page come back empty now, so there is nothing honest to extract.
        throw new Exception("Instagram needs a login now, so M Tube cannot fetch it. YouTube, TikTok, Facebook and X work.");
    }

    /**
     * The header set Facebook actually answers. With only a User-Agent it replies HTTP 400
     * "Sorry, something went wrong" to every share link, on a phone as well as on a server; with
     * the sec-ch-ua and Sec-Fetch pair a real browser sends, the same link redirects to the reel.
     */
    static Map<String, String> fbHeaders(boolean phone) {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("User-Agent", phone ? Net.UA_PHONE : Net.UA_DESKTOP);
        h.put("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8");
        h.put("Accept-Language", "en-US,en;q=0.9");
        h.put("Upgrade-Insecure-Requests", "1");
        h.put("sec-ch-ua", "\"Chromium\";v=\"124\", \"Google Chrome\";v=\"124\", \"Not-A.Brand\";v=\"99\"");
        h.put("sec-ch-ua-mobile", phone ? "?1" : "?0");
        h.put("sec-ch-ua-platform", phone ? "\"Android\"" : "\"Windows\"");
        h.put("Sec-Fetch-Dest", "document");
        h.put("Sec-Fetch-Mode", "navigate");
        h.put("Sec-Fetch-Site", "none");
        h.put("Sec-Fetch-User", "?1");
        return h;
    }

    static Map<String, String> embedHeaders(String referer) {
        Map<String, String> h = fbHeaders(false);
        h.put("Sec-Fetch-Dest", "iframe");
        h.put("Sec-Fetch-Site", "same-origin");
        if (referer != null && referer.startsWith("http")) h.put("Referer", referer);
        return h;
    }

    static Map<String, String> headers() {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("User-Agent", Net.UA_DESKTOP);
        h.put("Accept-Language", "en-US,en;q=0.9");
        return h;
    }
}
