package com.mdibrahim.mblocker;

import java.util.HashSet;
import java.util.Set;

/**
 * The domains we block. Parsed from the bundled list (plain domains or a hosts file) and from
 * an updated list downloaded later. Matching is by domain and by any parent domain, so
 * blocking "doubleclick.net" also blocks "ads.doubleclick.net".
 */
public final class BlockList {

    private final Set<String> domains = new HashSet<String>();

    public int size() {
        return domains.size();
    }

    public void clear() {
        domains.clear();
    }

    /** Adds every valid domain in the text. Returns how many new domains were added. */
    public int parse(String text) {
        if (text == null) return 0;
        int added = 0;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String host = hostOf(lines[i]);
            if (host == null) continue;
            if (domains.add(host)) added++;
        }
        return added;
    }

    /** Pulls the host out of one line, or null when the line carries no usable domain. */
    static String hostOf(String raw) {
        if (raw == null) return null;
        String line = raw.trim();
        if (line.isEmpty()) return null;
        if (line.charAt(0) == '#' || line.charAt(0) == '!') return null;
        if (line.startsWith("//")) return null;
        int cut = indexOfAny(line, " \t");
        if (cut > 0) {
            String first = line.substring(0, cut).trim();
            String rest = line.substring(cut + 1).trim();
            int cut2 = indexOfAny(rest, " \t");
            if (cut2 > 0) rest = rest.substring(0, cut2);
            if (first.equals("0.0.0.0") || first.equals("127.0.0.1") || first.equals("::1")) {
                return normalize(rest);
            }
            return null; // some other hosts line we do not want
        }
        return normalize(line);
    }

    static int indexOfAny(String s, String chars) {
        for (int i = 0; i < s.length(); i++) {
            if (chars.indexOf(s.charAt(i)) >= 0) return i;
        }
        return -1;
    }

    /** Lowercases, drops www./wildcards and trailing dots, rejects anything malformed. */
    static String normalize(String host) {
        if (host == null) return null;
        String h = host.trim().toLowerCase();
        while (h.startsWith("*.")) h = h.substring(2);
        if (h.startsWith("www.")) h = h.substring(4);
        while (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        if (h.isEmpty() || h.length() > 253) return null;
        if (h.indexOf('.') < 0) return null;
        if (h.startsWith(".") || h.contains("..")) return null;
        for (int i = 0; i < h.length(); i++) {
            char c = h.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '.' || c == '-' || c == '_';
            if (!ok) return null;
        }
        return h;
    }

    public boolean blocked(String host) {
        String h = normalize(host);
        if (h == null) return false;
        while (true) {
            if (domains.contains(h)) return true;
            int dot = h.indexOf('.');
            if (dot < 0) return false;
            h = h.substring(dot + 1);
            if (h.indexOf('.') < 0) return false;
        }
    }
}
