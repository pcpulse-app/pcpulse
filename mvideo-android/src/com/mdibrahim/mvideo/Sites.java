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

    static final Pattern STATUS = Pattern.compile("/status/(\\d+)");

    static Media x(String url) throws Exception {
        Matcher mt = STATUS.matcher(url);
        if (!mt.find()) throw new Exception("That X link has no post id.");
        String body = Net.get("https://cdn.syndication.twimg.com/tweet-result?id=" + mt.group(1) + "&token=a", Net.UA_DESKTOP);
        JSONObject j = new JSONObject(body);
        Media m = new Media();
        m.site = "X";
        String text = j.optString("text", "");
        m.title = text.isEmpty() ? "X post" : (text.length() > 90 ? text.substring(0, 90) + "…" : text);
        JSONObject user = j.optJSONObject("user");
        if (user != null) m.author = user.optString("name", "");

        List<JSONObject> variants = new ArrayList<>();
        JSONArray md = j.optJSONArray("mediaDetails");
        for (int i = 0; md != null && i < md.length(); i++) {
            JSONObject media = md.optJSONObject(i);
            if (media == null) continue;
            JSONObject vi = media.optJSONObject("video_info");
            if (vi == null) continue;
            JSONArray vs = vi.optJSONArray("variants");
            for (int k = 0; vs != null && k < vs.length(); k++) {
                JSONObject v = vs.optJSONObject(k);
                if (v == null) continue;
                String ct = v.optString("content_type", "");
                if (!ct.startsWith("video/mp4")) continue;
                variants.add(v);
            }
        }
        if (variants.isEmpty()) throw new Exception("That post has no video in it.");
        Collections.sort(variants, (a, b) -> b.optInt("bitrate", 0) - a.optInt("bitrate", 0));
        Map<String, Boolean> seen = new LinkedHashMap<>();
        for (JSONObject v : variants) {
            String u = v.optString("url", "");
            if (u.isEmpty() || seen.containsKey(u)) continue;
            seen.put(u, true);
            int br = v.optInt("bitrate", 0);
            String size = br > 0 && m.durationSec > 0 ? Net.human(br * m.durationSec / 8) : "";
            m.add(br > 0 ? (br / 1000) + " kbps" : "MP4", size.isEmpty() ? "MP4" : "MP4 · " + size, u, null, 0);
        }
        return m;
    }

    // ---------------- Facebook ----------------

    static final Pattern FB_ID = Pattern.compile("(?:videos/(?:[^/]+/)?|/video\\.php\\?v=|/videos/|/watch/\\?v=)(\\d{6,})");

    static Media facebook(String url) throws Exception {
        String id = null;
        Matcher mt = FB_ID.matcher(url);
        if (mt.find()) id = mt.group(1);
        if (id == null) {
            Net.Reply r = Net.get(url, headers());
            Matcher m2 = Pattern.compile("\"video_id\":\"(\\d+)\"").matcher(r.body);
            if (m2.find()) id = m2.group(1);
            if (id == null) throw new Exception("Could not find a video in that Facebook link.");
        }
        String html = Net.get("https://www.facebook.com/video/embed?video_id=" + id, Net.UA_DESKTOP);
        String hd = grab(html, "hd_src");
        String sd = grab(html, "sd_src");
        if (hd == null && sd == null) throw new Exception("Facebook did not return the video. It may be private or need a login.");
        Media m = new Media();
        m.site = "Facebook";
        String t = grab(html, "title");
        m.title = t != null && !t.isEmpty() ? t : "Facebook video";
        if (hd != null) m.add("HD", "MP4", hd, null, 0);
        if (sd != null) m.add("SD", "MP4", sd, null, 0);
        return m;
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
        throw new Exception("Instagram needs a login now, so M Video cannot fetch it. YouTube, TikTok, Facebook and X work.");
    }

    static Map<String, String> headers() {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("User-Agent", Net.UA_DESKTOP);
        h.put("Accept-Language", "en-US,en;q=0.9");
        return h;
    }
}
