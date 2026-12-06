package com.mdibrahim.mcheats;

import android.app.Activity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Runs the app's real screen-building code on the JVM against a minimal Android stand-in.
 * Opens every game and checks the table it builds.
 */
public class Harness {

    static Object get(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    static void set(Object o, String name, Object v) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(o, v);
    }

    static Object call(Object o, String name, Object... args) throws Exception {
        for (Method m : o.getClass().getDeclaredMethods()) {
            if (!m.getName().equals(name)) continue;
            if (m.getParameterTypes().length != args.length) continue;
            m.setAccessible(true);
            return m.invoke(o, args);
        }
        throw new NoSuchMethodException(name);
    }

    public static void main(String[] a) throws Exception {
        MainActivity act = new MainActivity();

        LinearLayout headerBig = new LinearLayout(act);
        LinearLayout headerSmall = new LinearLayout(act);
        LinearLayout contentBox = new LinearLayout(act);
        ScrollView scroll = new ScrollView(act);
        LinearLayout selectBox = new LinearLayout(act);
        LinearLayout chevron = new LinearLayout(act);
        TextView gameTitle = new TextView(act);
        TextView updateBtn = new TextView(act);
        TextView versionText = new TextView(act);

        set(act, "headerBig", headerBig);
        set(act, "headerSmall", headerSmall);
        set(act, "contentBox", contentBox);
        set(act, "contentScroll", scroll);
        set(act, "selectBox", selectBox);
        set(act, "chevronIcon", chevron);
        set(act, "gameTitle", gameTitle);
        set(act, "updateBtn", updateBtn);
        set(act, "versionText", versionText);

        call(act, "loadData");
        List<?> games = (List<?>) get(act, "games");
        System.out.println("games loaded: " + games.size());
        if (games.isEmpty()) { System.out.println("FAIL: no games"); System.exit(1); }

        call(act, "buildGameList");

        int fails = 0, codesTotal = 0;
        for (Object g : games) {
            String name = (String) get(g, "name");
            String console = (String) get(g, "console");
            List<?> codes = (List<?>) get(g, "codes");
            contentBox.removeAllViews();
            try {
                call(act, "openGame", g);
            } catch (Throwable t) {
                fails++;
                System.out.println("FAIL open " + name + " -> " + t);
                t.printStackTrace(System.out);
                continue;
            }
            int expect = codes.size() + 1 + ((console == null || console.isEmpty()) ? 0 : 1);
            int got = contentBox.getChildCount();
            if (got != expect) {
                fails++;
                System.out.println("FAIL layout " + name + ": expected " + expect + " blocks, got " + got);
            }
            for (Object c : codes) {
                String[] pair = (String[]) c;
                if (pair.length != 2 || pair[0] == null || pair[0].isEmpty()
                        || pair[1] == null || pair[1].isEmpty()) {
                    fails++;
                    System.out.println("FAIL bad code entry in " + name + ": " + java.util.Arrays.toString(pair));
                }
            }
            codesTotal += codes.size();
        }
        System.out.println("opened " + games.size() + " games, " + codesTotal + " codes");

        // exercise the inline list: expand, pick a game, expand again, collapse
        call(act, "showHome");
        try {
            call(act, "toggleList");
            Object gameList = get(act, "gameList");
            if (((LinearLayout) gameList).getChildCount() != games.size()) {
                fails++;
                System.out.println("FAIL list rows: " + ((LinearLayout) gameList).getChildCount());
            }
            call(act, "toggleList");
            call(act, "toggleList");
            call(act, "pickGame", games.get(0));
            call(act, "showHome");
            call(act, "toggleList");
            call(act, "toggleList");
        } catch (Throwable t) {
            fails++;
            System.out.println("FAIL inline list -> " + t);
            t.printStackTrace(System.out);
        }

        if (fails > 0) { System.out.println("FAILED with " + fails + " problem(s)"); System.exit(1); }
        System.out.println("ALL PASS");
    }
}
