package com.mdibrahim.mreader;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java article extraction and speech chunking.
 * No android imports so it can be exercised on a desktop JVM.
 */
public final class ArticleCore {

    private ArticleCore() {}

    private static final String[] DROP_BLOCKS = {
        "script", "style", "noscript", "nav", "header", "footer", "aside",
        "form", "svg", "iframe", "figure", "template", "button", "select"
    };

    private static final Pattern META_TITLE =
        Pattern.compile("<meta[^>]+(?:property|name)=[\"'](?:og:title|twitter:title)[\"'][^>]*content=[\"']([^\"']*)[\"']",
                        Pattern.CASE_INSENSITIVE);
    private static final Pattern TITLE_TAG =
        Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern ARTICLE_TAG =
        Pattern.compile("<article\\b[^>]*>(.*?)</article>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern MAIN_TAG =
        Pattern.compile("<main\\b[^>]*>(.*?)</main>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern BODY_TAG =
        Pattern.compile("<body\\b[^>]*>(.*?)</body>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern PARA =
        Pattern.compile("<(p|h2|h3)\\b[^>]*>(.*?)</\\1>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern BREAK =
        Pattern.compile("<(br|/div|/li)\\s*/?>", Pattern.CASE_INSENSITIVE);
    private static final Pattern TAGS = Pattern.compile("<[^>]*>");
    private static final Pattern CITE = Pattern.compile("\\[\\s*\\d+\\s*\\]");
    private static final Pattern SPACE_PUNCT = Pattern.compile("\\s+([,.;:!?\\u060C\\u061B\\u061F])");
    private static final java.util.Set<String> JUNK_HEADINGS = new java.util.HashSet<String>(Arrays.asList(
        "contents", "references", "external links", "see also", "notes", "citations",
        "bibliography", "further reading", "sources", "navigation", "menu", "share",
        "\u0627\u0644\u0645\u062d\u062a\u0648\u064a\u0627\u062a",
        "\u0645\u0631\u0627\u062c\u0639", "\u0648\u0635\u0644\u0627\u062a \u062e\u0627\u0631\u062c\u064a\u0629",
        "\u0627\u0646\u0638\u0631 \u0623\u064a\u0636\u0627\u064b"));
    private static final Pattern WS = Pattern.compile("[ \\t\\u00A0\\u200B]+");
    private static final Pattern MULTI_NL = Pattern.compile("\\n{3,}");

    /** Sentences for text-to-speech: split on . ! ? and their Arabic forms, keep chunks short. */
    private static final Pattern SENTENCE =
        Pattern.compile("[^.!?\u061F\u3002\n]+[.!?\u061F\u3002]?\\s*");

    public static String extractTitle(String html) {
        if (html == null) return "";
        Matcher m = META_TITLE.matcher(html);
        if (m.find()) {
            String t = clean(m.group(1));
            if (t.length() > 0) return t;
        }
        m = TITLE_TAG.matcher(html);
        if (m.find()) {
            String t = clean(m.group(1));
            // strip trailing " | Site" / " - Site" noise on long titles
            int cut = t.lastIndexOf(" | ");
            if (cut > 20) t = t.substring(0, cut).trim();
            if (t.length() > 0) return t;
        }
        return "";
    }

    /** Returns cleaned blocks: paragraphs plus h2/h3 headings, in document order. */
    public static List<String> extractBlocks(String html) {
        List<String> out = new ArrayList<String>();
        if (html == null) return out;
        String scope = html;
        String article = findBlock(ARTICLE_TAG, html);
        if (article != null && textLength(article) >= 400) {
            scope = article;
        } else {
            String main = findBlock(MAIN_TAG, html);
            if (main != null && textLength(main) >= 400) scope = main;
            else {
                String body = findBlock(BODY_TAG, html);
                if (body != null) scope = body;
            }
        }
        scope = stripDroppedBlocks(scope);
        Matcher m = PARA.matcher(scope);
        while (m.find()) {
            String raw = m.group(2);
            String text = clean(raw);
            boolean heading = "h2".equalsIgnoreCase(m.group(1)) || "h3".equalsIgnoreCase(m.group(1));
            if (heading) {
                String key = text.toLowerCase(java.util.Locale.ROOT).trim();
                if (text.length() >= 3 && text.length() <= 140 && !JUNK_HEADINGS.contains(key)) out.add(text);
            } else if (text.length() >= 40) {
                out.add(text);
            }
        }
        return dedupe(out);
    }

    /** Plain text of the whole article, blocks separated by a blank line. */
    public static String toPlainText(List<String> blocks) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < blocks.size(); i++) {
            if (i > 0) sb.append("\n\n");
            sb.append(blocks.get(i));
        }
        return sb.toString();
    }

    /** Split text into speech chunks that are safe for a single TTS utterance. */
    public static List<String> sentences(String text) {
        List<String> out = new ArrayList<String>();
        if (text == null) return out;
        Matcher m = SENTENCE.matcher(text);
        StringBuilder carry = new StringBuilder();
        while (m.find()) {
            String s = m.group().trim();
            if (s.length() == 0) continue;
            if (s.length() > 240) {
                if (carry.length() > 0) { out.add(carry.toString()); carry.setLength(0); }
                for (String part : hardWrap(s, 240)) out.add(part);
                continue;
            }
            if (carry.length() > 0) carry.append(' ');
            carry.append(s);
            if (carry.length() >= 120) { out.add(carry.toString()); carry.setLength(0); }
        }
        if (carry.length() > 0) out.add(carry.toString());
        return out;
    }

    private static List<String> hardWrap(String s, int max) {
        List<String> parts = new ArrayList<String>();
        int i = 0;
        while (i < s.length()) {
            int end = Math.min(i + max, s.length());
            if (end < s.length()) {
                int space = s.lastIndexOf(' ', end);
                if (space > i + 40) end = space;
            }
            parts.add(s.substring(i, end).trim());
            i = end;
        }
        return parts;
    }

    public static String hostOf(String url) {
        if (url == null) return "";
        String u = url.trim();
        int scheme = u.indexOf("://");
        if (scheme >= 0) u = u.substring(scheme + 3);
        int slash = u.indexOf('/');
        if (slash >= 0) u = u.substring(0, slash);
        if (u.startsWith("www.")) u = u.substring(4);
        return u;
    }

    public static String normalizeUrl(String input) {
        if (input == null) return "";
        String u = input.trim();
        if (u.length() == 0) return "";
        if (!u.matches("(?i)^https?://.*")) {
            // bare domain or pasted text that starts with a domain
            Matcher m = Pattern.compile("([\\w.-]+\\.[a-z]{2,}(?:/\\S*)?)", Pattern.CASE_INSENSITIVE).matcher(u);
            if (m.find()) return "https://" + m.group(1);
            return "";
        }
        return u;
    }

    // ---- internals ----

    private static String findBlock(Pattern p, String html) {
        Matcher m = p.matcher(html);
        if (m.find()) return m.group(1);
        return null;
    }

    private static String stripDroppedBlocks(String html) {
        String s = html;
        for (String tag : DROP_BLOCKS) {
            s = s.replaceAll("(?is)<" + tag + "\\b[^>]*>.*?</" + tag + "\\s*>", " ");
            s = s.replaceAll("(?is)<" + tag + "\\b[^>]*/?>", " ");
        }
        return s;
    }

    private static int textLength(String html) {
        return clean(stripDroppedBlocks(html)).length();
    }

    private static List<String> dedupe(List<String> in) {
        List<String> out = new ArrayList<String>();
        for (String s : in) {
            boolean dup = false;
            for (String seen : out) {
                if (seen.equals(s)) { dup = true; break; }
            }
            if (!dup) out.add(s);
        }
        return out;
    }

    /** Tags out, entities decoded, whitespace collapsed. */
    public static String clean(String html) {
        if (html == null) return "";
        String s = BREAK.matcher(html).replaceAll("\n");
        s = TAGS.matcher(s).replaceAll(" ");
        s = decodeEntities(s);
        s = CITE.matcher(s).replaceAll("");
        s = SPACE_PUNCT.matcher(s).replaceAll("$1");
        s = WS.matcher(s).replaceAll(" ");
        s = s.replace('\n', ' ');
        s = WS.matcher(s).replaceAll(" ");
        return s.trim();
    }

    public static String decodeEntities(String s) {
        if (s == null || s.indexOf('&') < 0) return s;
        String r = s;
        r = r.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
             .replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
             .replace("&apos;", "'").replace("&mdash;", "\u2014").replace("&ndash;", "\u2013")
             .replace("&hellip;", "\u2026").replace("&rsquo;", "\u2019").replace("&lsquo;", "\u2018")
             .replace("&ldquo;", "\u201C").replace("&rdquo;", "\u201D");
        Matcher m = Pattern.compile("&#(x?)([0-9a-fA-F]+);").matcher(r);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            try {
                int code = Integer.parseInt(m.group(2), m.group(1).length() > 0 ? 16 : 10);
                if (code > 0 && code <= 0x10FFFF) {
                    m.appendReplacement(sb, Matcher.quoteReplacement(new String(Character.toChars(code))));
                    continue;
                }
            } catch (Exception ignored) { }
            m.appendReplacement(sb, "");
        }
        m.appendTail(sb);
        return sb.toString();
    }

    public static List<String> asList(String... s) {
        return Arrays.asList(s);
    }
}
