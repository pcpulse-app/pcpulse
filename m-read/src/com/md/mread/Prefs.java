package com.md.mread;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Everything the app remembers. */
public class Prefs {

    private static Prefs instance;

    private final SharedPreferences sp;

    private Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("mread", Context.MODE_PRIVATE);
    }

    public static synchronized Prefs get(Context c) {
        if (instance == null) instance = new Prefs(c);
        return instance;
    }

    public boolean master() {
        return sp.getBoolean("master", true);
    }

    public void setMaster(boolean v) {
        sp.edit().putBoolean("master", v).apply();
    }

    public boolean isFemale() {
        return sp.getBoolean("female", false);
    }

    public void setFemale(boolean v) {
        sp.edit().putBoolean("female", v).apply();
    }

    public boolean skipCodes() {
        return sp.getBoolean("skip_codes", true);
    }

    public void setSkipCodes(boolean v) {
        sp.edit().putBoolean("skip_codes", v).apply();
    }

    public boolean networkConfirmed() {
        return sp.getBoolean("net_confirmed", false);
    }

    public void setNetworkConfirmed(boolean v) {
        sp.edit().putBoolean("net_confirmed", v).apply();
    }

    public String voiceName() {
        return sp.getString("voice", "");
    }

    public void setVoiceName(String name) {
        sp.edit().putString("voice", name == null ? "" : name).apply();
    }

    public Set<String> selected() {
        return new HashSet<>(sp.getStringSet("pkgs", new HashSet<String>()));
    }

    public boolean isSelected(String pkg) {
        return selected().contains(pkg);
    }

    public boolean toggle(String pkg) {
        Set<String> s = selected();
        boolean now;
        if (s.contains(pkg)) {
            s.remove(pkg);
            now = false;
        } else {
            s.add(pkg);
            now = true;
        }
        sp.edit().putStringSet("pkgs", s).apply();
        return now;
    }

    public void selectAll(Collection<String> pkgs) {
        Set<String> s = selected();
        s.addAll(pkgs);
        sp.edit().putStringSet("pkgs", s).apply();
    }

    public void clearAll() {
        sp.edit().putStringSet("pkgs", new HashSet<String>()).apply();
    }

    public int selectedCount() {
        return selected().size();
    }

    public void addRecent(String label, String text) {
        String line = System.currentTimeMillis() + "\t" + clean(label) + "\t" + clean(text);
        List<String> lines = new ArrayList<>();
        lines.add(line);
        String[] old = sp.getString("recent", "").split("\n");
        for (String o : old) {
            if (o.trim().length() == 0) continue;
            lines.add(o);
            if (lines.size() >= 12) break;
        }
        sp.edit().putString("recent", join(lines)).apply();
    }

    public List<String[]> recent() {
        List<String[]> out = new ArrayList<>();
        for (String line : sp.getString("recent", "").split("\n")) {
            if (line.trim().length() == 0) continue;
            String[] parts = line.split("\t", 3);
            if (parts.length == 3) out.add(parts);
        }
        return out;
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace("\t", " ").replace("\n", " ");
    }

    private static String join(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(lines.get(i));
        }
        return sb.toString();
    }
}
