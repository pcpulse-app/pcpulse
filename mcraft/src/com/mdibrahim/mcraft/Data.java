package com.mdibrahim.mcraft;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything the app knows: the five sections, read from assets/data.json. */
public final class Data {

    public static final class Recipe {
        public String name, how, note;
        public List<String> grid;              // 3 rows of 3, or null when shapeless
        public Map<String, String> keys = new LinkedHashMap<String, String>();
        public int out = 1;
    }

    public static final class Mob {
        public String name, type, weak, fears, likes, drops, note;
        public int health;
    }

    public static final class Animal {
        public String name, breed, tame, drops, note;
    }

    public static final class Ench {
        public String name, max, effect, bad, items;
    }

    public static final class Potion {
        public String name, recipe, effect, note;
    }

    public final List<Recipe> crafting = new ArrayList<Recipe>();
    public final List<Mob> mobs = new ArrayList<Mob>();
    public final List<Animal> animals = new ArrayList<Animal>();
    public final List<Ench> enchants = new ArrayList<Ench>();
    public final List<Potion> potions = new ArrayList<Potion>();
    public String game = "";
    public String version = "";

    @SuppressWarnings("unchecked")
    static String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? "" : String.valueOf(v);
    }

    static int num(Map<String, Object> m, String k) {
        Object v = m.get(k);
        if (v instanceof Double) return (int) ((Double) v).doubleValue();
        return 0;
    }

    public static Data load(InputStream in) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
        in.close();
        Map<String, Object> root = (Map<String, Object>) Json.parse(new String(b.toByteArray(), "UTF-8"));
        Data d = new Data();
        d.game = str(root, "game");
        d.version = str(root, "version");
        for (Object o : (List<Object>) root.get("crafting")) {
            Map<String, Object> m = (Map<String, Object>) o;
            Recipe r = new Recipe();
            r.name = str(m, "name");
            r.how = str(m, "how");
            r.note = str(m, "note");
            r.out = Math.max(1, num(m, "out"));
            Object g = m.get("grid");
            if (g instanceof List) {
                r.grid = new ArrayList<String>();
                for (Object row : (List<Object>) g) r.grid.add(String.valueOf(row));
            }
            Object k = m.get("keys");
            if (k instanceof Map) {
                for (Map.Entry<String, Object> e : ((Map<String, Object>) k).entrySet()) {
                    r.keys.put(e.getKey(), String.valueOf(e.getValue()));
                }
            }
            d.crafting.add(r);
        }
        for (Object o : (List<Object>) root.get("mobs")) {
            Map<String, Object> m = (Map<String, Object>) o;
            Mob x = new Mob();
            x.name = str(m, "name");
            x.type = str(m, "type");
            x.health = num(m, "health");
            x.weak = str(m, "weak");
            x.fears = str(m, "fears");
            x.likes = str(m, "likes");
            x.drops = str(m, "drops");
            x.note = str(m, "note");
            d.mobs.add(x);
        }
        for (Object o : (List<Object>) root.get("animals")) {
            Map<String, Object> m = (Map<String, Object>) o;
            Animal x = new Animal();
            x.name = str(m, "name");
            x.breed = str(m, "breed");
            x.tame = str(m, "tame");
            x.drops = str(m, "drops");
            x.note = str(m, "note");
            d.animals.add(x);
        }
        for (Object o : (List<Object>) root.get("enchant")) {
            Map<String, Object> m = (Map<String, Object>) o;
            Ench x = new Ench();
            x.name = str(m, "name");
            x.max = str(m, "max");
            x.effect = str(m, "effect");
            x.bad = str(m, "bad");
            x.items = str(m, "items");
            d.enchants.add(x);
        }
        for (Object o : (List<Object>) root.get("potions")) {
            Map<String, Object> m = (Map<String, Object>) o;
            Potion x = new Potion();
            x.name = str(m, "name");
            x.recipe = str(m, "recipe");
            x.effect = str(m, "effect");
            x.note = str(m, "note");
            d.potions.add(x);
        }
        return d;
    }

    /** One search hit: which section it came from, its title, and the line that matched. */
    public static final class Hit {
        public String section, title, line;
        public Hit(String s, String t, String l) { section = s; title = t; line = l; }
    }

    public List<Hit> search(String q) {
        List<Hit> out = new ArrayList<Hit>();
        String s = q == null ? "" : q.trim().toLowerCase();
        if (s.length() < 2) return out;
        for (Recipe r : crafting) {
            String hay = (r.name + " " + r.how + " " + r.note + " " + r.keys.values()).toLowerCase();
            if (hay.indexOf(s) >= 0) out.add(new Hit("Crafting", r.name, r.how));
        }
        for (Mob m : mobs) {
            String hay = (m.name + " " + m.type + " " + m.weak + " " + m.fears + " " + m.likes + " " + m.drops + " " + m.note).toLowerCase();
            if (hay.indexOf(s) >= 0) out.add(new Hit("Mobs", m.name, m.type + " · " + m.health + " health"));
        }
        for (Animal a : animals) {
            String hay = (a.name + " " + a.breed + " " + a.tame + " " + a.drops + " " + a.note).toLowerCase();
            if (hay.indexOf(s) >= 0) out.add(new Hit("Animals", a.name, "Breeds with " + a.breed));
        }
        for (Ench e : enchants) {
            String hay = (e.name + " " + e.effect + " " + e.items + " " + e.bad).toLowerCase();
            if (hay.indexOf(s) >= 0) out.add(new Hit("Enchantments", e.name, "Max " + e.max + " · " + e.items));
        }
        for (Potion p : potions) {
            String hay = (p.name + " " + p.recipe + " " + p.effect + " " + p.note).toLowerCase();
            if (hay.indexOf(s) >= 0) out.add(new Hit("Potions", p.name, p.recipe));
        }
        return out;
    }
}
