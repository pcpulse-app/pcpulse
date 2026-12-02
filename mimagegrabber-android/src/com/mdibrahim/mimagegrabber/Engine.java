package com.mdibrahim.mimagegrabber;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.text.Html;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds chapters and page images on a site. Same logic as the Windows version. */
public class Engine {
    static final String UA = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36";
    public static boolean loose = false;

    public static class Protected extends Exception {
        Protected() { super("Blocked by the site's bot check"); }
    }

    public static class Locked extends Exception {
        Locked() { super("Locked chapter"); }
    }

    public static class Chapter {
        public String title, url, id, local;
        public double num;
        public boolean hasNum;
    }

    public static class Series {
        public String name, url, kind = "generic", lang;
        public List<Chapter> chapters = new ArrayList<>();
    }

    static class Resp {
        byte[] body;
        int code;
    }

    // ---------------- http ----------------

    static Resp http(String u, String referer, String method, String form, Map<String, String> extra) throws Exception {
        String cur = u;
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(cur).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(40000);
            c.setRequestMethod(method);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8");
            c.setRequestProperty("Accept-Language", "en-US,en;q=0.9");
            if (referer != null && !referer.isEmpty()) c.setRequestProperty("Referer", referer);
            if (extra != null) for (Map.Entry<String, String> e : extra.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
            if (form != null && method.equals("POST")) {
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                c.setRequestProperty("X-Requested-With", "XMLHttpRequest");
                c.setDoOutput(true);
                OutputStream o = c.getOutputStream();
                o.write(form.getBytes("UTF-8"));
                o.close();
            }
            int code = c.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc != null) {
                    cur = new URI(cur).resolve(loc).toString();
                    if (code == 303) method = "GET";
                    form = null;
                    continue;
                }
            }
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buf = new byte[16384];
                int r;
                long total = 0;
                while ((r = in.read(buf)) != -1) {
                    bos.write(buf, 0, r);
                    total += r;
                    if (total > 80L << 20) break;
                }
                in.close();
            }
            Resp rs = new Resp();
            rs.body = bos.toByteArray();
            rs.code = code;
            c.disconnect();
            return rs;
        }
        throw new Exception("Too many redirects");
    }

    static Resp fetch(String u, String referer, Map<String, String> extra) throws Exception {
        return http(u, referer, "GET", null, extra);
    }

    static String str(byte[] b) {
        try { return new String(b, "UTF-8"); } catch (Exception e) { return ""; }
    }

    static boolean looksProtected(int code, byte[] body) {
        String s = str(java.util.Arrays.copyOf(body, Math.min(body.length, 6000))).toLowerCase(Locale.US);
        if (s.contains("just a moment") || s.contains("cf-browser-verification")
                || (s.contains("challenge-platform") && s.contains("cloudflare"))
                || s.contains("attention required")
                || (s.contains("g-recaptcha") && body.length < 20000)) return true;
        return code == 403 || (code == 503 && s.contains("cloudflare"));
    }

    // ---------------- html helpers ----------------

    static final Pattern TAG = Pattern.compile("<([a-zA-Z][a-zA-Z0-9]*)(\\s[^<>]*?)?/?>");
    static final Pattern ATTR = Pattern.compile("([a-zA-Z_:][-a-zA-Z0-9_:.]*)\\s*(?:=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'>]+)))?");

    static Map<String, String> attrs(String s) {
        Map<String, String> m = new HashMap<>();
        if (s == null) return m;
        Matcher a = ATTR.matcher(s);
        while (a.find()) {
            String v = a.group(2) != null ? a.group(2) : a.group(3) != null ? a.group(3) : a.group(4) != null ? a.group(4) : "";
            m.put(a.group(1).toLowerCase(Locale.US), v.replace("&amp;", "&"));
        }
        return m;
    }

    static String unesc(String s) {
        if (s.indexOf('&') < 0) return s;
        try {
            return Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString().replace('\uFFFC', ' ');
        } catch (Exception e) { return s; }
    }

    static String strip(String s) {
        return unesc(s.replaceAll("(?s)<[^>]*>", " ")).replaceAll("\\s+", " ").trim();
    }

    static String stripComments(String h) {
        return h.replaceAll("(?s)<!--.*?-->", "");
    }

    static final Pattern SCRIPT = Pattern.compile("(?is)<script[^>]*>(.*?)</script>");

    static String noScripts(String h) {
        return h.replaceAll("(?is)<script[^>]*>.*?</script>", "").replaceAll("(?is)<style[^>]*>.*?</style>", "");
    }

    // ---------------- chapter list ----------------

    static final Pattern CHAP_WORD = Pattern.compile("(?iu)(chapter|chap\\.?|ch\\.?|episode|ep\\.?|cap[ií]tulo|الفصل|الحلقة|话|話|章)\\s*[-#:_]?\\s*(\\d+(?:[.,]\\d+)?)");
    static final Pattern CHAP_PATH = Pattern.compile("(?i)(chapter|chap|ch|episode|ep|capitulo|cap)[-_./ ]*(\\d+)(?:[.-](\\d{1,2}))?");
    static final Pattern CHAP_SEG = Pattern.compile("(?i)^(chapter|chap|ch|episode|ep|capitulo|cap)[-_.]?\\d");
    static final Pattern LINK = Pattern.compile("(?is)<a\\s([^>]*)>(.*?)</a>");
    static final Pattern OPTION = Pattern.compile("(?is)<option\\s([^>]*)>(.*?)(?=</option>|<option|</select>)");

    static class Cand {
        String title, href, key;
        double num;
        boolean has;
    }

    static Double parseNum(String s) {
        try { return Double.parseDouble(s.replace(",", ".")); } catch (Exception e) { return null; }
    }

    static String seriesKey(String p) {
        String t = p.replaceAll("^/+|/+$", "");
        String[] segs = t.split("/");
        for (int i = 0; i < segs.length; i++) {
            if (CHAP_SEG.matcher(segs[i]).find()) {
                StringBuilder sb = new StringBuilder();
                for (int j = 0; j < i; j++) sb.append("/").append(segs[j]);
                return sb.length() == 0 ? "/" : sb.toString();
            }
        }
        if (segs.length > 1) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < segs.length - 1; j++) sb.append("/").append(segs[j]);
            return sb.toString();
        }
        return "/";
    }

    static List<Cand> chapterCands(String html, URI base) {
        List<Cand> out = new ArrayList<>();
        String h = noScripts(stripComments(html));
        List<String[]> items = new ArrayList<>();
        Matcher m = LINK.matcher(h);
        while (m.find()) items.add(new String[]{attrs(m.group(1)).getOrDefault("href", ""), m.group(2)});
        m = OPTION.matcher(h);
        while (m.find()) items.add(new String[]{attrs(m.group(1)).getOrDefault("value", ""), m.group(2)});
        for (String[] it : items) {
            String href = it[0].trim();
            if (href.isEmpty() || href.startsWith("#") || href.toLowerCase(Locale.US).startsWith("javascript")) continue;
            try {
                URI u = base.resolve(href.replace(" ", "%20"));
                if (u.getScheme() == null || !(u.getScheme().equals("http") || u.getScheme().equals("https"))) continue;
                if (u.getHost() == null || !u.getHost().equalsIgnoreCase(base.getHost())) continue;
                String path = u.getPath() == null ? "" : u.getPath();
                String full = new URI(u.getScheme(), u.getAuthority(), u.getPath(), u.getQuery(), null).toString();
                Cand c = new Cand();
                c.title = strip(it[1]);
                c.href = full;
                Matcher w = CHAP_WORD.matcher(c.title);
                if (w.find()) {
                    Double v = parseNum(w.group(2));
                    if (v != null) { c.num = v; c.has = true; }
                }
                Matcher pm = CHAP_PATH.matcher(path);
                boolean pmOk = pm.find();
                if (!c.has && pmOk) {
                    String s = pm.group(2);
                    if (pm.group(3) != null) s += "." + pm.group(3);
                    Double v = parseNum(s);
                    if (v != null) { c.num = v; c.has = true; }
                }
                if (c.has || pmOk) {
                    c.key = seriesKey(path);
                    out.add(c);
                }
            } catch (Exception ignored) {}
        }
        return out;
    }

    static List<Chapter> buildChapters(List<Cand> cs) {
        List<Chapter> res = new ArrayList<>();
        if (cs.isEmpty()) return res;
        Map<String, Integer> groups = new HashMap<>();
        for (Cand c : cs) groups.merge(c.key, 1, Integer::sum);
        String best = "";
        int bn = -1;
        for (Cand c : cs) if (groups.get(c.key) > bn) { best = c.key; bn = groups.get(c.key); }
        Set<String> seenUrl = new HashSet<>();
        Set<Double> seenNum = new HashSet<>();
        List<Chapter> nonum = new ArrayList<>(), withnum = new ArrayList<>();
        for (Cand c : cs) {
            if (!c.key.equals(best) || seenUrl.contains(c.href)) continue;
            seenUrl.add(c.href);
            if (c.has) {
                if (seenNum.contains(c.num)) continue;
                seenNum.add(c.num);
            }
            Chapter ch = new Chapter();
            ch.title = c.title.length() > 80 ? c.title.substring(0, 80) : c.title;
            ch.url = c.href;
            ch.num = c.num;
            ch.hasNum = c.has;
            if (c.has) withnum.add(ch); else nonum.add(0, ch);
        }
        Collections.sort(withnum, (a, b) -> Double.compare(a.num, b.num));
        res.addAll(nonum);
        res.addAll(withnum);
        return res;
    }

    static final Pattern NAME_JUNK = Pattern.compile("(?i)\\s*(read|online|manga|manhwa|manhua|free|raw|scans?)\\s*$");

    public static String sanitize(String s) {
        s = s.replaceAll("[<>:\"/\\\\|?*\\r]", "").replace("\n", " ").trim();
        s = s.replaceAll("[. ]+$", "");
        if (s.length() > 100) s = s.substring(0, 100).trim();
        return s;
    }

    static String cleanName(String s) {
        s = unesc(s == null ? "" : s).trim();
        for (String sep : new String[]{" | ", " - ", " – ", " — ", " :: ", " » "}) {
            int i = s.indexOf(sep);
            if (i > 2) s = s.substring(0, i);
        }
        s = s.replaceAll("(?i)\\s*(chapter|ch\\.?|episode)\\s*\\d.*$", "");
        for (int i = 0; i < 3; i++) s = NAME_JUNK.matcher(s).replaceAll("");
        s = sanitize(s);
        return s.isEmpty() ? "Gallery" : s;
    }

    static String pageTitle(String html) {
        String og = "", title = "", h1 = "";
        Matcher m = Pattern.compile("(?is)<meta\\s([^>]*)>").matcher(html);
        while (m.find()) {
            Map<String, String> a = attrs(m.group(1));
            if ("og:title".equals(a.get("property")) && og.isEmpty()) og = a.getOrDefault("content", "");
        }
        m = Pattern.compile("(?is)<title[^>]*>(.*?)</title>").matcher(html);
        if (m.find()) title = strip(m.group(1));
        m = Pattern.compile("(?is)<h1[^>]*>(.*?)</h1>").matcher(html);
        if (m.find()) h1 = strip(m.group(1));
        for (String s : new String[]{og, title, h1}) if (!s.isEmpty()) return s;
        return "";
    }

    static boolean looksLikeChapterUrl(URI u) {
        return u.getPath() != null && CHAP_PATH.matcher(u.getPath()).find();
    }

    static final Pattern CANON = Pattern.compile("(?i)<link[^>]+rel=[\"']canonical[\"'][^>]+href=[\"']([^\"']+)[\"']|<meta[^>]+property=[\"']og:url[\"'][^>]+content=[\"']([^\"']+)[\"']");

    public static Series loadLocal(File f) throws Exception {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int r;
        while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
        in.close();
        String html = str(bos.toByteArray());
        String base = "";
        Matcher m = CANON.matcher(html);
        if (m.find()) base = m.group(1) != null ? m.group(1) : m.group(2);
        if (base == null || base.isEmpty())
            throw new Exception("This saved page does not say which site it came from. Save it from the site as \"Webpage, HTML only\", or paste the page link instead");
        Series s = new Series();
        s.url = base;
        s.name = cleanName(pageTitle(html));
        Chapter c = new Chapter();
        c.title = "Saved page";
        c.url = base;
        c.local = f.getAbsolutePath();
        s.chapters.add(c);
        return s;
    }

    static final Pattern MADARA_ID = Pattern.compile("data-id=[\"'](\\d+)[\"']|\"manga_id\"\\s*:\\s*\"?(\\d+)|manga_id\\s*=\\s*\"?(\\d+)|data-post=[\"'](\\d+)[\"']|postid-(\\d+)");

    static List<List<Chapter>> madaraLists(String raw, URI u, String body) {
        List<List<Chapter>> out = new ArrayList<>();
        try {
            Resp r = http(raw.replaceAll("/+$", "") + "/ajax/chapters/", raw, "POST", "", null);
            if (r.code < 400) out.add(buildChapters(chapterCands(str(r.body), u)));
        } catch (Exception ignored) {}
        Matcher m = MADARA_ID.matcher(body);
        if (m.find()) {
            String id = "";
            for (int i = 1; i <= m.groupCount(); i++) if (m.group(i) != null) { id = m.group(i); break; }
            try {
                Resp r = http(u.getScheme() + "://" + u.getHost() + "/wp-admin/admin-ajax.php", raw, "POST", "action=manga_get_chapters&manga=" + id, null);
                if (r.code < 400) out.add(buildChapters(chapterCands(str(r.body), u)));
            } catch (Exception ignored) {}
        }
        return out;
    }

    public static Series loadSeries(String raw, String lang) throws Exception {
        raw = raw.trim();
        if (!raw.startsWith("http")) raw = "https://" + raw;
        URI u;
        try { u = new URI(raw.replace(" ", "%20")); } catch (Exception e) { throw new Exception("That does not look like a link"); }
        if (u.getHost() == null) throw new Exception("That does not look like a link");
        if (u.getHost().contains("mangadex.org")) return loadMangaDex(u, lang);
        Resp r = fetch(raw, u.getScheme() + "://" + u.getHost() + "/", null);
        if (looksProtected(r.code, r.body)) throw new Protected();
        if (r.code >= 400) throw new Exception("The site answered with error " + r.code);
        String body = str(r.body);
        Series s = new Series();
        s.url = raw;
        s.name = cleanName(pageTitle(body));
        List<Chapter> chs = buildChapters(chapterCands(body, u));
        if (chs.size() < 2 && body.contains("wp-manga")) {
            for (List<Chapter> l : madaraLists(raw, u, body)) if (l.size() > chs.size()) chs = l;
        }
        if (chs.size() < 2 && looksLikeChapterUrl(u)) {
            String[] segs = u.getPath().replaceAll("^/+|/+$", "").split("/");
            for (int i = segs.length - 1; i >= 1; i--) {
                StringBuilder p = new StringBuilder("/");
                for (int j = 0; j < i; j++) p.append(segs[j]).append("/");
                try {
                    URI pu = new URI(u.getScheme(), u.getAuthority(), p.toString(), null, null);
                    Resp pr = fetch(pu.toString(), raw, null);
                    if (pr.code >= 400 || looksProtected(pr.code, pr.body)) continue;
                    String pb = str(pr.body);
                    List<Chapter> l = buildChapters(chapterCands(pb, pu));
                    if (l.size() < 2 && pb.contains("wp-manga")) {
                        for (List<Chapter> x : madaraLists(pu.toString(), pu, pb)) if (x.size() > l.size()) l = x;
                    }
                    if (l.size() >= 2) {
                        chs = l;
                        s.url = pu.toString();
                        s.name = cleanName(pageTitle(pb));
                        break;
                    }
                } catch (Exception ignored) {}
            }
        }
        if (chs.isEmpty()) {
            Chapter c = new Chapter();
            c.title = "This page";
            c.url = raw;
            chs.add(c);
        }
        s.chapters = chs;
        return s;
    }

    // ---------------- MangaDex ----------------

    static JSONObject mdJson(String u) throws Exception {
        Map<String, String> h = new HashMap<>();
        h.put("Accept", "application/json");
        Resp r = fetch(u, "", h);
        if (r.code >= 400) throw new Exception("MangaDex answered with error " + r.code);
        return new JSONObject(str(r.body));
    }

    static Series loadMangaDex(URI u, String lang) throws Exception {
        Matcher m = Pattern.compile("/(title|chapter)/([0-9a-fA-F-]{36})").matcher(u.getPath() == null ? "" : u.getPath());
        if (!m.find()) throw new Exception("Open a MangaDex title page (mangadex.org/title/...) and use that link");
        String id = m.group(2);
        if (m.group(1).equals("chapter")) {
            JSONArray rel = mdJson("https://api.mangadex.org/chapter/" + id).getJSONObject("data").getJSONArray("relationships");
            id = "";
            for (int i = 0; i < rel.length(); i++) if ("manga".equals(rel.getJSONObject(i).optString("type"))) id = rel.getJSONObject(i).optString("id");
            if (id.isEmpty()) throw new Exception("Could not find the series for that chapter");
        }
        if (lang == null || lang.trim().isEmpty()) lang = "en";
        JSONObject titles = mdJson("https://api.mangadex.org/manga/" + id).getJSONObject("data").getJSONObject("attributes").getJSONObject("title");
        String name = titles.optString("en", "");
        if (name.isEmpty() && titles.keys().hasNext()) name = titles.optString(titles.keys().next());
        Series s = new Series();
        s.name = cleanName(name);
        s.url = "https://mangadex.org/title/" + id;
        s.kind = "mangadex";
        s.lang = lang;
        Set<String> seen = new HashSet<>();
        for (int off = 0; off < 10000; off += 500) {
            JSONObject feed = mdJson("https://api.mangadex.org/manga/" + id + "/feed?translatedLanguage[]=" + URLEncoder.encode(lang, "UTF-8") + "&order[chapter]=asc&limit=500&offset=" + off + "&includeExternalUrl=0");
            JSONArray data = feed.getJSONArray("data");
            for (int i = 0; i < data.length(); i++) {
                JSONObject d = data.getJSONObject(i);
                JSONObject a = d.getJSONObject("attributes");
                if (!a.isNull("externalUrl") || a.optInt("pages", 0) == 0) continue;
                Chapter c = new Chapter();
                c.id = d.getString("id");
                c.title = a.isNull("title") ? "" : a.optString("title", "");
                Double v = a.isNull("chapter") ? null : parseNum(a.optString("chapter", ""));
                if (v != null) {
                    c.num = v;
                    c.hasNum = true;
                    if (!seen.add(a.optString("chapter"))) continue;
                }
                s.chapters.add(c);
            }
            if (off + 500 >= feed.optInt("total", 0)) break;
            Thread.sleep(250);
        }
        if (s.chapters.isEmpty()) throw new Exception("No readable chapters in language \"" + lang + "\" (external or empty chapters are skipped)");
        return s;
    }

    static List<String> mdImages(String id) throws Exception {
        JSONObject r = mdJson("https://api.mangadex.org/at-home/server/" + id);
        String base = r.getString("baseUrl");
        JSONObject ch = r.getJSONObject("chapter");
        JSONArray d = ch.getJSONArray("data");
        List<String> out = new ArrayList<>();
        for (int i = 0; i < d.length(); i++) out.add(base + "/data/" + ch.getString("hash") + "/" + d.getString(i));
        return out;
    }

    // ---------------- page images ----------------

    static final String[] BAD = {"logo", "icon", "avatar", "banner", "/ads/", "/ad/", "advert", "sprite", "emoji", "thumb", "favicon", "loading", "placeholder", "gravatar", "button", "pixel", "tracking", "blank", "spinner", "/themes/", "/plugins/", "discord", "facebook", "twitter", "patreon", "social", "badge", "cover-small", "profile", "doubleclick", "googlesyndication", "adsystem", "/wp-includes/", ".svg", ".gif", "1x1"};
    static final Pattern IMG_EXT = Pattern.compile("(?i)\\.(jpe?g|png|webp|avif)(\\?|$)");
    static final Pattern SCRIPT_IMG = Pattern.compile("(?i)https?://[^\"'\\s\\\\<>()]+?\\.(?:jpe?g|png|webp|avif)(?:\\?[^\"'\\s\\\\<>()]*)?");
    static final Pattern LOCKED = Pattern.compile("(?i)(chapter is locked|locked chapter|unlock this chapter|premium chapter|coins? to (read|unlock)|log ?in to read|sign ?in to read|members only)");

    static boolean okUrl(String u) {
        String l = u.toLowerCase(Locale.US);
        for (String w : BAD) if (l.contains(w)) return false;
        return true;
    }

    static String dirOf(String u) {
        try {
            URI p = new URI(u);
            String path = p.getPath() == null ? "" : p.getPath();
            int i = path.lastIndexOf('/');
            return p.getHost() + (i > 0 ? path.substring(0, i) : "");
        } catch (Exception e) { return u; }
    }

    static String firstSrcset(String s) {
        String best = "";
        for (String p : s.split(",")) {
            String[] f = p.trim().split("\\s+");
            if (f.length > 0 && !f[0].isEmpty()) best = f[0];
        }
        return best;
    }

    static void imgCands(String html, URI base, List<String> dom, List<String> scripts) {
        html = stripComments(html);
        Matcher sm = SCRIPT.matcher(html);
        while (sm.find()) {
            String t = sm.group(1).replace("\\/", "/").replace("\\u002F", "/");
            Matcher im = SCRIPT_IMG.matcher(t);
            while (im.find()) addUrl(scripts, im.group(), base);
        }
        String h = noScripts(html);
        Matcher m = TAG.matcher(h);
        while (m.find()) {
            if (!m.group(1).equalsIgnoreCase("img")) continue;
            Map<String, String> a = attrs(m.group(2));
            try {
                int w = Integer.parseInt(a.getOrDefault("width", "").replaceAll("[^0-9]", ""));
                if (w > 0 && w < 200) continue;
            } catch (Exception ignored) {}
            try {
                int hh = Integer.parseInt(a.getOrDefault("height", "").replaceAll("[^0-9]", ""));
                if (hh > 0 && hh < 100) continue;
            } catch (Exception ignored) {}
            String src = "";
            for (String k : new String[]{"data-src", "data-lazy-src", "data-original", "data-cfsrc", "data-url", "data-lazy", "src"}) {
                String v = a.getOrDefault(k, "").trim();
                if (!v.isEmpty() && !v.startsWith("data:")) { src = v; break; }
            }
            if (src.isEmpty()) {
                String ss = a.getOrDefault("data-srcset", "");
                if (ss.isEmpty()) ss = a.getOrDefault("srcset", "");
                if (!ss.isEmpty()) src = firstSrcset(ss);
            }
            addUrl(dom, src, base);
        }
    }

    static void addUrl(List<String> list, String raw, URI base) {
        raw = raw.trim();
        if (raw.isEmpty() || raw.startsWith("data:")) return;
        try {
            list.add(base.resolve(raw.replace(" ", "%20")).toString());
        } catch (Exception ignored) {}
    }

    static List<String> filterAll(List<String> l) {
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String u : l) if (seen.add(u) && okUrl(u) && IMG_EXT.matcher(u).find()) out.add(u);
        return out;
    }

    static List<String> pickGroup(List<String> l) {
        List<String> f = filterAll(l);
        if (f.isEmpty()) return f;
        Map<String, Integer> cnt = new HashMap<>();
        for (String u : f) cnt.merge(dirOf(u), 1, Integer::sum);
        String best = "";
        int bn = 0;
        for (String u : f) if (cnt.get(dirOf(u)) > bn) { best = dirOf(u); bn = cnt.get(dirOf(u)); }
        List<String> out = new ArrayList<>();
        for (String u : f) if (dirOf(u).equals(best)) out.add(u);
        return out;
    }

    public static List<String> chapterImages(Series s, Chapter ch) throws Exception {
        if (s.kind.equals("mangadex")) return mdImages(ch.id);
        String body;
        if (ch.local != null) {
            java.io.FileInputStream in = new java.io.FileInputStream(ch.local);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int r;
            while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
            in.close();
            body = str(bos.toByteArray());
        } else {
            Resp r = fetch(ch.url, s.url, null);
            if (looksProtected(r.code, r.body)) throw new Protected();
            if (r.code >= 400) throw new Exception("error " + r.code);
            body = str(r.body);
        }
        URI base = new URI(ch.url.replace(" ", "%20"));
        List<String> dom = new ArrayList<>(), scripts = new ArrayList<>();
        imgCands(body, base, dom, scripts);
        List<String> g = loose ? filterAll(dom) : pickGroup(dom);
        if (g.size() < 3) {
            List<String> g2 = pickGroup(scripts);
            if (g2.size() > g.size()) g = g2;
        }
        if (g.isEmpty()) {
            if (LOCKED.matcher(body).find()) throw new Locked();
            throw new Exception("No page images found (the site may load pages in a way this app cannot read)");
        }
        return g;
    }

    // ---------------- download ----------------

    public static class Page {
        public File file;
        public String ext;
        public int w, h;
        public long size;
    }

    public interface Prog { void on(int done, int total); }

    static String sniff(byte[] b) {
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "jpg";
        if (b.length > 8 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "png";
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E') return "webp";
        if (b.length > 4 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F') return "gif";
        if (b.length > 12 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p') return "avif";
        return "";
    }

    static boolean plausible(Page p) {
        if (p.ext.equals("avif") && p.w <= 0) return p.size > 30000;
        if (p.w < 300 && p.h < 300) return false;
        if (Math.min(p.w, p.h) < 150) return false;
        return p.size >= 8000;
    }

    /** Downloads the images into the work dir. Returns usable pages in order. */
    public static List<Page> downloadChapter(List<String> urls, String referer, File dir, java.util.function.BooleanSupplier stop, Prog prog) throws Exception {
        dir.mkdirs();
        final Page[] res = new Page[urls.size()];
        ExecutorService ex = Executors.newFixedThreadPool(4);
        final AtomicInteger done = new AtomicInteger();
        final AtomicInteger failed = new AtomicInteger();
        for (int i = 0; i < urls.size(); i++) {
            final int idx = i;
            final String u = urls.get(i);
            ex.submit(() -> {
                if (!stop.getAsBoolean()) {
                    try { res[idx] = one(u, referer, new File(dir, "tmp" + idx)); } catch (Exception e) { failed.incrementAndGet(); }
                }
                prog.on(done.incrementAndGet(), urls.size());
            });
        }
        ex.shutdown();
        while (!ex.isTerminated()) Thread.sleep(150);
        if (stop.getAsBoolean()) throw new Exception("stopped");
        List<Page> out = new ArrayList<>();
        for (Page p : res) if (p != null && plausible(p)) out.add(p);
        if (out.isEmpty()) throw new Exception("No usable pages");
        return out;
    }

    static Page one(String u, String referer, File tmp) throws Exception {
        Exception last = null;
        Map<String, String> h = new HashMap<>();
        h.put("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8");
        for (int t = 0; t < 3; t++) {
            if (t > 0) Thread.sleep(t * 800L);
            try {
                Resp r = fetch(u, referer, h);
                if (r.code >= 400) {
                    last = new Exception("error " + r.code);
                    if (r.code == 403 || r.code == 404) break;
                    continue;
                }
                String ext = sniff(r.body);
                if (ext.isEmpty()) { last = new Exception("not an image"); break; }
                File f = new File(tmp.getParentFile(), tmp.getName() + "." + ext);
                FileOutputStream o = new FileOutputStream(f);
                o.write(r.body);
                o.close();
                BitmapFactory.Options op = new BitmapFactory.Options();
                op.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(f.getAbsolutePath(), op);
                Page p = new Page();
                p.file = f;
                p.ext = ext;
                p.w = op.outWidth;
                p.h = op.outHeight;
                p.size = r.body.length;
                if (p.w <= 0 && !ext.equals("avif")) { last = new Exception("bad image"); break; }
                return p;
            } catch (Exception e) { last = e; }
        }
        throw last == null ? new Exception("failed") : last;
    }

    // ---------------- pdf ----------------

    public static boolean makePdf(List<Page> pages, File out) throws Exception {
        PdfDocument doc = new PdfDocument();
        int n = 0;
        for (Page p : pages) {
            if (p.w <= 0) continue;
            BitmapFactory.Options o = new BitmapFactory.Options();
            int sample = 1;
            while ((long) (p.w / sample) * (p.h / sample) > 6000000L || p.w / sample > 2000) sample *= 2;
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bm = BitmapFactory.decodeFile(p.file.getAbsolutePath(), o);
            if (bm == null) continue;
            PdfDocument.PageInfo pi = new PdfDocument.PageInfo.Builder(bm.getWidth(), bm.getHeight(), ++n).create();
            PdfDocument.Page pg = doc.startPage(pi);
            Canvas c = pg.getCanvas();
            c.drawColor(0xFFFFFFFF);
            c.drawBitmap(bm, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
            doc.finishPage(pg);
            bm.recycle();
        }
        if (n == 0) { doc.close(); return false; }
        FileOutputStream fo = new FileOutputStream(out);
        doc.writeTo(fo);
        fo.close();
        doc.close();
        return true;
    }

    public static String chapterFolderName(Chapter c, int idx) {
        if (c.hasNum) {
            int ip = (int) c.num;
            String s = String.format(Locale.US, "%03d", ip);
            double frac = c.num - ip;
            if (frac > 0.001) {
                String f = String.format(Locale.US, "%.2f", frac).substring(1);
                s += f.replaceAll("0+$", "");
            }
            return "Chapter " + s;
        }
        return String.format(Locale.US, "Chapter %03d", idx);
    }
}
