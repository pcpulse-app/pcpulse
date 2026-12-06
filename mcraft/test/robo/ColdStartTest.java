package com.mdibrahim.mcraft;

import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Drives the real app on the real Android framework: cold start, every section, a detail, search. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ColdStartTest {

    private static void collect(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static List<String> texts(MainActivity a) {
        List<TextView> all = new ArrayList<TextView>();
        collect(a.getWindow().getDecorView(), all);
        List<String> out = new ArrayList<String>();
        for (TextView t : all) out.add(t.getText() == null ? "" : t.getText().toString());
        return out;
    }

    private static boolean has(MainActivity a, String s) {
        for (String t : texts(a)) if (t.contains(s)) return true;
        return false;
    }

    /** The row that holds this label, which is the view carrying the click listener. */
    private static View rowOf(MainActivity a, String label) {
        List<TextView> all = new ArrayList<TextView>();
        collect(a.getWindow().getDecorView(), all);
        for (TextView t : all) {
            String s = t.getText() == null ? "" : t.getText().toString();
            if (!s.equals(label) && !s.contains(label)) continue;
            View v = t;
            for (int i = 0; i < 6 && v != null; i++) {
                if (v.isClickable()) return v;
                if (!(v.getParent() instanceof View)) break;
                v = (View) v.getParent();
            }
            return t;
        }
        return null;
    }

    @Test
    public void coldStartEverySectionAndSearch() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class);
        MainActivity a = controller.create().start().resume().visible().get();
        ShadowLooper.idleMainLooper();

        assertNotNull("the layout inflated", a.findViewById(R.id.bg));
        assertNotNull("the data file loaded", a.data);
        assertTrue("recipes loaded: " + a.data.crafting.size(), a.data.crafting.size() >= 60);

        // home
        for (String s : new String[]{"Crafting", "Mobs", "Animals & breeding", "Enchantments", "Potions & brewing"}) {
            assertTrue("home shows " + s, has(a, s));
        }
        assertTrue("credit line 1", has(a, "Designed by Mohamed Ibrahim"));
        assertTrue("credit line 2", has(a, "© 2027 All rights reserved"));
        assertTrue("version line", has(a, "Version " + MainActivity.VERSION));

        // every section opens and lists entries
        String[][] sections = {
                {"Crafting", "Crafting Table"},
                {"Mobs", "Creeper"},
                {"Animals & breeding", "Cow"},
                {"Enchantments", "Sharpness"},
                {"Potions & brewing", "Potion of Healing"},
        };
        for (String[] s : sections) {
            a.stack.clear();
            a.stack.add(new String[]{"home", null});
            a.render();
            View row = rowOf(a, s[0]);
            assertNotNull("home row for " + s[0], row);
            row.performClick();
            ShadowLooper.idleMainLooper();
            assertTrue(s[0] + " opens its list", has(a, s[1]));
        }

        // a recipe detail shows the grid and the legend
        a.stack.clear();
        a.stack.add(new String[]{"home", null});
        a.render();
        rowOf(a, "Crafting").performClick();
        ShadowLooper.idleMainLooper();
        rowOf(a, "Anvil").performClick();
        ShadowLooper.idleMainLooper();
        assertTrue("the recipe detail shows what it makes", has(a, "Makes 1 item"));
        assertTrue("the recipe detail shows the ingredients", has(a, "Three iron blocks and four iron ingots"));
        assertTrue("the grid legend is there", has(a, "B = Iron Block"));

        // back out to the home screen
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertTrue("back returns to the crafting list", has(a, "Crafting Table"));
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertTrue("back returns home", has(a, "Animals & breeding"));

        // search
        rowOf(a, "Search:").performClick();
        ShadowLooper.idleMainLooper();
        EditText box = null;
        List<View> stack = new ArrayList<View>();
        stack.add(a.getWindow().getDecorView());
        while (!stack.isEmpty()) {
            View v = stack.remove(0);
            if (v instanceof EditText) { box = (EditText) v; break; }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) stack.add(g.getChildAt(i));
            }
        }
        assertNotNull("the search field is on screen", box);
        box.setText("creeper");
        ShadowLooper.idleMainLooper();
        assertTrue("search finds the creeper", has(a, "Creeper"));
        assertTrue("search shows a count", has(a, "result"));
        box.setText("zzzz");
        ShadowLooper.idleMainLooper();
        assertTrue("a miss says so", has(a, "Nothing matches"));
    }
}
