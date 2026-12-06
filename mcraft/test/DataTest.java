import com.mdibrahim.mcraft.Data;
import com.mdibrahim.mcraft.Json;

import java.io.FileInputStream;
import java.util.List;
import java.util.Map;

/** Checks the data file on a plain JVM: counts, grid shape, keys, search, version line. */
public class DataTest {

    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] a) throws Exception {
        Data d = Data.load(new FileInputStream("assets/data.json"));
        check(d.crafting.size() >= 60, d.crafting.size() + " recipes");
        check(d.mobs.size() >= 25, d.mobs.size() + " mobs");
        check(d.animals.size() >= 20, d.animals.size() + " animals");
        check(d.enchants.size() >= 40, d.enchants.size() + " enchantments");
        check(d.potions.size() >= 15, d.potions.size() + " potions");
        check(d.game.startsWith("Java Edition"), "the game version is stated: " + d.game);

        int badGrid = 0, badKeys = 0, missingKey = 0;
        for (Data.Recipe r : d.crafting) {
            if (r.grid == null) continue;
            if (r.grid.size() != 3) badGrid++;
            for (String row : r.grid) if (row.length() != 3) badGrid++;
            for (String row : r.grid) {
                for (int i = 0; i < row.length(); i++) {
                    char c = row.charAt(i);
                    if (c == '.' || c == ' ') continue;
                    if (!r.keys.containsKey(String.valueOf(c))) badKeys++;
                }
            }
            for (String k : r.keys.keySet()) {
                boolean used = false;
                for (String row : r.grid) if (row.indexOf(k.charAt(0)) >= 0) used = true;
                if (!used) missingKey++;
            }
        }
        check(badGrid == 0, "every grid is 3 rows of 3 (" + badGrid + " problems)");
        check(badKeys == 0, "every letter in a grid has an ingredient (" + badKeys + " problems)");
        check(missingKey == 0, "every listed ingredient appears in its grid (" + missingKey + " problems)");

        int badMob = 0;
        for (Data.Mob m : d.mobs) {
            if (m.health <= 0 || m.type.length() == 0 || m.weak.length() == 0
                    || m.fears.length() == 0 || m.likes.length() == 0 || m.drops.length() == 0) badMob++;
        }
        check(badMob == 0, "every mob has type, health, weakness, fear, lure and drops (" + badMob + " problems)");

        int badEnch = 0;
        for (Data.Ench e : d.enchants) {
            if (!e.max.matches("I{1,3}|IV|V")) badEnch++;
        }
        check(badEnch == 0, "every max level is a roman numeral I to V (" + badEnch + " problems)");

        int badAnimal = 0;
        for (Data.Animal x : d.animals) {
            if (x.breed.length() == 0 || x.tame.length() == 0 || x.drops.length() == 0) badAnimal++;
        }
        check(badAnimal == 0, "every animal has breeding food, taming and drops (" + badAnimal + " problems)");

        List<Data.Hit> creeper = d.search("creeper");
        check(!creeper.isEmpty() && "Mobs".equals(creeper.get(0).section), "search 'creeper' finds the mob");
        List<Data.Hit> diamond = d.search("diamond");
        check(diamond.size() >= 3, "search 'diamond' finds " + diamond.size() + " entries");
        List<Data.Hit> wheat = d.search("wheat");
        boolean cow = false;
        for (Data.Hit h : wheat) if ("Cow".equals(h.title)) cow = true;
        check(cow, "search 'wheat' finds the cow");
        check(d.search("a").isEmpty(), "one letter does not search");
        check(d.search("zzzzz").isEmpty(), "a word with no match returns nothing");
        List<Data.Hit> sharp = d.search("sharpness");
        check(!sharp.isEmpty() && "Enchantments".equals(sharp.get(0).section), "search 'sharpness' finds the enchantment");

        Map<String, Object> raw = (Map<String, Object>) Json.parse(
                new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("assets/data.json")), "UTF-8"));
        check("M Craft".equals(raw.get("app")), "the data file names the app");

        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
        if (fails != 0) System.exit(1);
    }
}
