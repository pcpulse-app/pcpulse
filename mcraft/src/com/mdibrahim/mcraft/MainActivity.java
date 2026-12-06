package com.mdibrahim.mcraft;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** M Craft: an offline Minecraft reference. One activity, screens built from the data file. */
public class MainActivity extends Activity {

    public static final String VERSION = "1.0.0";
    static final String PREF = "mcraft";
    static final String KEY_UPDATE = "update_note";
    static final String[] SECTIONS = {"crafting", "mobs", "animals", "enchant", "potions"};
    static final String[] TITLES = {"Crafting", "Mobs", "Animals & breeding", "Enchantments", "Potions & brewing"};

    Data data;
    BgView bg;
    SparkView spark;
    LinearLayout root;
    LinearLayout content;
    ScrollView scroll;
    TextView statusLine;

    /** The screen stack: each entry is {kind, arg}. */
    final List<String[]> stack = new ArrayList<String[]>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        bg = (BgView) findViewById(R.id.bg);
        spark = (SparkView) findViewById(R.id.spark);
        root = (LinearLayout) findViewById(R.id.root);

        try {
            data = Data.load(getAssets().open("data.json"));
        } catch (Exception e) {
            data = new Data();
        }

        buildHeader();
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        content = Ui.column(this);
        content.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 22));
        scroll.addView(content);
        root.addView(scroll);

        show("home", null, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (bg != null) bg.start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (bg != null) bg.stop();
    }

    private void buildHeader() {
        LinearLayout head = Ui.row(this);
        head.setPadding(Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 10));
        head.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView logo = new ImageView(this);
        int s = Ui.dp(this, 38);
        logo.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        logo.setImageResource(R.mipmap.ic_launcher);
        head.addView(logo);

        LinearLayout col = Ui.column(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = Ui.dp(this, 12);
        col.setLayoutParams(lp);
        TextView title = Ui.text(this, "M CRAFT", 20f, Ui.TEXT, true);
        title.setLetterSpacing(0.08f);
        col.addView(title);
        TextView sub = Ui.text(this, "Minecraft reference · offline", 12f, Ui.DIM, false);
        col.addView(sub);
        head.addView(col);

        root.addView(head);
    }

    // ---------------------------------------------------------------- screens

    void show(String kind, String arg, boolean push) {
        if (push) stack.add(new String[]{kind, arg});
        else {
            stack.clear();
            stack.add(new String[]{kind, arg});
        }
        render();
    }

    void back() {
        if (stack.size() > 1) {
            stack.remove(stack.size() - 1);
            render();
        }
    }

    void render() {
        content.removeAllViews();
        String[] top = stack.get(stack.size() - 1);
        String kind = top[0];
        String arg = top[1];
        if ("home".equals(kind)) renderHome();
        else if ("section".equals(kind)) renderSection(arg);
        else if ("search".equals(kind)) renderSearch();
        else renderDetail(kind, arg);
        Ui.stagger(content);
        if (scroll != null) scroll.scrollTo(0, 0);
        boolean detail = !("home".equals(kind) || "section".equals(kind) || "search".equals(kind));
        if (detail && spark != null) spark.burst();
    }

    @Override
    public void onBackPressed() {
        if (stack.size() > 1) {
            back();
            return;
        }
        super.onBackPressed();
    }

    private void renderHome() {
        content.addView(searchBox());

        int[] counts = {data.crafting.size(), data.mobs.size(), data.animals.size(),
                data.enchants.size(), data.potions.size()};
        String[] suffixes = {
                " recipes with the exact grid",
                " mobs: what hurts them, what they fear, what they go for",
                " animals: breeding food, taming, drops",
                " enchantments with max level and conflicts",
                " potions, brewing steps and modifiers"};
        for (int i = 0; i < SECTIONS.length; i++) {
            final String id = SECTIONS[i];
            final TextView sub = Ui.text(this, "", 12.5f, Ui.DIM, false);
            Ui.countUp(sub, "", counts[i], suffixes[i]);
            content.addView(Ui.listRow(this, TITLES[i], sub, Ui.colorFor(TITLES[i].split(" ")[0]),
                    new Runnable() {
                        public void run() {
                            show("section", id, true);
                        }
                    }));
        }

        LinearLayout about = Ui.column(this);
        about.setPadding(0, Ui.dp(this, 14), 0, 0);
        TextView g = Ui.text(this, "Facts checked against " + data.game + ".", 12f, Ui.DIM, false);
        g.setGravity(android.view.Gravity.CENTER);
        about.addView(g);

        TextView upd = Ui.text(this, "Check for updates", 13f, Ui.GRASS, true);
        upd.setGravity(android.view.Gravity.CENTER);
        upd.setPadding(0, Ui.dp(this, 14), 0, 0);
        upd.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                checkUpdates((TextView) v);
            }
        });
        about.addView(upd);

        statusLine = Ui.text(this, "", 12f, Ui.DIM, false);
        statusLine.setGravity(android.view.Gravity.CENTER);
        about.addView(statusLine);
        content.addView(about);

        content.addView(creditBlock());
    }

    private View searchBox() {
        Ui.Card card = new Ui.Card(this);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 13), Ui.dp(this, 14), Ui.dp(this, 13));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 12);
        card.setLayoutParams(lp);
        TextView t = Ui.text(this, "Search: diamond, creeper, breeding, sharpness...", 14f, Ui.DIM, false);
        card.addView(t);
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Ui.press(v);
                show("search", null, true);
            }
        });
        return card;
    }

    private void renderSection(String id) {
        content.addView(backRow(TITLES[indexOf(id)]));
        if ("crafting".equals(id)) {
            for (final Data.Recipe r : data.crafting) {
                content.addView(Ui.listRow(this, r.name, r.how, Ui.GRASS, new Runnable() {
                    public void run() {
                        show("recipe", r.name, true);
                    }
                }));
            }
        } else if ("mobs".equals(id)) {
            for (final Data.Mob m : data.mobs) {
                content.addView(Ui.listRow(this, m.name, m.type + " · " + m.health + " health",
                        Ui.colorFor("Mobs"), new Runnable() {
                            public void run() {
                                show("mob", m.name, true);
                            }
                        }));
            }
        } else if ("animals".equals(id)) {
            for (final Data.Animal a : data.animals) {
                content.addView(Ui.listRow(this, a.name, "Breeds with " + a.breed,
                        Ui.colorFor("Animals"), new Runnable() {
                            public void run() {
                                show("animal", a.name, true);
                            }
                        }));
            }
        } else if ("enchant".equals(id)) {
            for (final Data.Ench e : data.enchants) {
                content.addView(Ui.listRow(this, e.name, "Max " + e.max + " · " + e.items,
                        Ui.colorFor("Enchantments"), new Runnable() {
                            public void run() {
                                show("ench", e.name, true);
                            }
                        }));
            }
        } else {
            for (final Data.Potion p : data.potions) {
                content.addView(Ui.listRow(this, p.name, p.recipe, Ui.colorFor("Potions"), new Runnable() {
                    public void run() {
                        show("potion", p.name, true);
                    }
                }));
            }
        }
    }

    private View backRow(String title) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        TextView b = Ui.text(this, "< Back", 13f, Ui.GRASS, true);
        b.setPadding(0, 0, Ui.dp(this, 12), 0);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Ui.press(v);
                back();
            }
        });
        row.addView(b);
        TextView t = Ui.text(this, title, 15f, Ui.TEXT, true);
        row.addView(t);
        return row;
    }

    private void renderSearch() {
        content.addView(backRow("Search"));
        final EditText input = new EditText(this);
        input.setHint("Type a name, an item or a mob");
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.DIM);
        input.setTextSize(15f);
        input.setSingleLine(true);
        input.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(input);

        final LinearLayout results = Ui.column(this);
        results.setPadding(0, Ui.dp(this, 10), 0, 0);
        content.addView(results);

        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {
                fillResults(results, e.toString());
            }
        });
        fillResults(results, "");
        input.requestFocus();
    }

    void fillResults(LinearLayout results, String q) {
        results.removeAllViews();
        if (q == null || q.trim().length() < 2) {
            results.addView(Ui.text(this, "Two letters is enough.", 13f, Ui.DIM, false));
            return;
        }
        List<Data.Hit> hits = data.search(q);
        if (hits.isEmpty()) {
            results.addView(Ui.text(this, "Nothing matches \"" + q.trim() + "\".", 13f, Ui.DIM, false));
            return;
        }
        results.addView(Ui.text(this, hits.size() + " result" + (hits.size() == 1 ? "" : "s"),
                12f, Ui.DIM, false));
        for (final Data.Hit h : hits) {
            results.addView(Ui.listRow(this, h.title, h.section + " · " + h.line,
                    Ui.colorFor(h.section), new Runnable() {
                        public void run() {
                            openHit(h);
                        }
                    }));
        }
    }

    void openHit(Data.Hit h) {
        if ("Crafting".equals(h.section)) show("recipe", h.title, true);
        else if ("Mobs".equals(h.section)) show("mob", h.title, true);
        else if ("Animals".equals(h.section)) show("animal", h.title, true);
        else if ("Enchantments".equals(h.section)) show("ench", h.title, true);
        else show("potion", h.title, true);
    }

    private void renderDetail(String kind, String name) {
        content.addView(backRow(name));
        if ("recipe".equals(kind)) recipe(name);
        else if ("mob".equals(kind)) mob(name);
        else if ("animal".equals(kind)) animal(name);
        else if ("ench".equals(kind)) ench(name);
        else potion(name);
    }

    private void recipe(String name) {
        for (Data.Recipe r : data.crafting) {
            if (!r.name.equals(name)) continue;
            content.addView(badge("Makes " + r.out + (r.out > 1 ? " items" : " item"), Ui.GRASS));
            content.addView(body("How", r.how));
            if (r.grid != null) content.addView(gridView(r));
            if (r.grid == null) content.addView(body("Ingredients", ingredients(r)));
            if (r.note.length() > 0) content.addView(body("Note", r.note));
            return;
        }
    }

    private String ingredients(Data.Recipe r) {
        StringBuilder b = new StringBuilder();
        for (String v : r.keys.values()) {
            if (b.length() > 0) b.append(", ");
            b.append(v);
        }
        return b.length() == 0 ? "See the recipe" : b.toString();
    }

    /** The 3x3 crafting grid, with the letter that stands for each ingredient. */
    private View gridView(Data.Recipe r) {
        Ui.Card card = new Ui.Card(this).fill(Ui.PANEL2);
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        card.setLayoutParams(lp);

        int cell = Ui.dp(this, 46);
        for (int row = 0; row < 3; row++) {
            LinearLayout line = Ui.row(this);
            String cells = row < r.grid.size() ? r.grid.get(row) : "...";
            for (int col = 0; col < 3; col++) {
                char ch = col < cells.length() ? cells.charAt(col) : '.';
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(cell, cell);
                clp.rightMargin = Ui.dp(this, 6);
                clp.bottomMargin = Ui.dp(this, 6);
                if (ch == '.' || ch == ' ') {
                    View empty = new View(this);
                    empty.setLayoutParams(clp);
                    empty.setBackgroundColor(Ui.PANEL);
                    line.addView(empty);
                } else {
                    Ui.Tile tile = new Ui.Tile(this);
                    tile.setLayoutParams(clp);
                    tile.set(String.valueOf(ch), Ui.GRASS_DIM);
                    line.addView(tile);
                }
            }
            card.addView(line);
        }
        StringBuilder legend = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : r.keys.entrySet()) {
            if (legend.length() > 0) legend.append("   ");
            legend.append(e.getKey()).append(" = ").append(e.getValue());
        }
        TextView l = Ui.text(this, legend.toString(), 12f, Ui.DIM, false);
        l.setPadding(0, Ui.dp(this, 4), 0, 0);
        card.addView(l);
        return card;
    }

    private void mob(String name) {
        for (Data.Mob m : data.mobs) {
            if (!m.name.equals(name)) continue;
            content.addView(badge(m.type + " · " + m.health + " health", Ui.colorFor("Mobs")));
            content.addView(body("What damages it", m.weak));
            content.addView(body("What it fears", m.fears));
            content.addView(body("What it goes for", m.likes));
            content.addView(body("Drops", m.drops));
            if (m.note.length() > 0) content.addView(body("Good to know", m.note));
            return;
        }
    }

    private void animal(String name) {
        for (Data.Animal a : data.animals) {
            if (!a.name.equals(name)) continue;
            content.addView(badge(a.tame, Ui.colorFor("Animals")));
            content.addView(body("Breeds with", a.breed));
            content.addView(body("Taming", a.tame));
            content.addView(body("Drops", a.drops));
            if (a.note.length() > 0) content.addView(body("Good to know", a.note));
            return;
        }
    }

    private void ench(String name) {
        for (Data.Ench e : data.enchants) {
            if (!e.name.equals(name)) continue;
            content.addView(badge("Max level " + e.max, Ui.colorFor("Enchantments")));
            content.addView(body("Effect", e.effect));
            content.addView(body("Applies to", e.items));
            content.addView(body("Cannot be combined with", e.bad));
            return;
        }
    }

    private void potion(String name) {
        for (Data.Potion p : data.potions) {
            if (!p.name.equals(name)) continue;
            content.addView(badge("Brewing", Ui.colorFor("Potions")));
            content.addView(body("Recipe", p.recipe));
            content.addView(body("Effect", p.effect));
            if (p.note.length() > 0) content.addView(body("Modifiers", p.note));
            return;
        }
    }

    private View badge(String text, int color) {
        Ui.Card card = new Ui.Card(this).fill(Ui.PANEL2).radius(10f);
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 10);
        card.setLayoutParams(lp);
        card.addView(Ui.text(this, text, 12.5f, color, true));
        return card;
    }

    private View body(String label, String value) {
        Ui.Card card = new Ui.Card(this);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 8);
        card.setLayoutParams(lp);
        TextView l = Ui.text(this, label.toUpperCase(), 10.5f, Ui.GRASS, true);
        card.addView(l);
        TextView v = Ui.text(this, value, 14f, Ui.TEXT, false);
        v.setPadding(0, Ui.dp(this, 4), 0, 0);
        v.setLineSpacing(Ui.dp(this, 2), 1f);
        card.addView(v);
        return card;
    }

    private View creditBlock() {
        LinearLayout col = Ui.column(this);
        col.setPadding(0, Ui.dp(this, 26), 0, 0);
        String[] lines = {"Designed by Mohamed Ibrahim", "© 2027 All rights reserved", "Version " + VERSION};
        for (int i = 0; i < lines.length; i++) {
            TextView t = Ui.text(this, lines[i], i == 2 ? 11.5f : 12.5f, Ui.TEXT, false);
            t.setGravity(android.view.Gravity.CENTER);
            t.setTypeface(Typeface.DEFAULT);
            col.addView(t);
        }
        return col;
    }

    private int indexOf(String id) {
        for (int i = 0; i < SECTIONS.length; i++) if (SECTIONS[i].equals(id)) return i;
        return 0;
    }

    // ---------------------------------------------------------------- updates

    void checkUpdates(final TextView label) {
        label.setText("Checking...");
        new Thread(new Runnable() {
            public void run() {
                final String note = Update.check(VERSION);
                runOnUiThread(new Runnable() {
                    public void run() {
                        label.setText(note);
                        if (statusLine != null) statusLine.setText(note);
                    }
                });
            }
        }).start();
    }
}
