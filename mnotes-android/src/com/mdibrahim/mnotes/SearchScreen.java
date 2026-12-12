package com.mdibrahim.mnotes;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;

/** One search box over every section. Locked entries stay out of the results. */
public class SearchScreen {
    private final MainActivity a;
    private String query = "";

    public SearchScreen(MainActivity a) { this.a = a; }

    public View build() {
        LinearLayout root = UI.col(a);
        root.setBackgroundColor(Palette.bg());
        root.addView(a.header("Search", -1, null));

        LinearLayout bar = UI.row(a);
        bar.setBackground(UI.round(Palette.surf(), UI.ip(a, 16)));
        UI.pad(bar, 14, 12, 14, 12);
        bar.addView(new Icon(a, Icon.SEARCH, Palette.sub(), 18));
        final android.widget.EditText input = UI.input(a, "Search all sections", false, false);
        input.setBackground(null);
        input.setPadding(UI.ip(a, 10), 0, 0, 0);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, -2, 1f);
        input.setLayoutParams(ilp);
        bar.addView(input);
        LinearLayout wrap = UI.col(a);
        UI.pad(wrap, 16, 12, 16, 4);
        wrap.addView(bar);
        root.addView(wrap);

        final ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout body = UI.col(a);
        UI.pad(body, 16, 8, 16, 30);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));

        final Runnable render = new Runnable() {
            public void run() {
                body.removeAllViews();
                String q = query.trim().toLowerCase();
                if (q.isEmpty()) {
                    body.addView(hintText());
                    return;
                }
                int found = 0;
                found += section(body, "Links", a.store.links, q, 100);
                found += section(body, "Design material", a.store.designLinks, q, 101);
                found += section(body, "Important data", importantItems(), q, -1);
                found += section(body, "Posts", a.store.posts, q, TextsScreen.POSTS);
                found += section(body, "Captions", a.store.captions, q, TextsScreen.CAPTIONS);
                found += section(body, "Job messages", a.store.covers, q, TextsScreen.COVERS);
                found += section(body, "PC", a.store.pc, q, TextsScreen.PC);
                found += section(body, "Games", a.store.games, q, TextsScreen.GAMES);
                found += section(body, "Medicines & treatment", a.medItems(), q, TextsScreen.MEDICINES);
                found += section(body, "Music", a.store.music, q, TextsScreen.MUSIC);
                if (found == 0) body.addView(noResults());
            }
        };
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) { query = s.toString(); render.run(); }
            public void afterTextChanged(Editable e) {}
        });
        render.run();
        input.requestFocus();
        return root;
    }

    ArrayList<Store.Item> importantItems() {
        ArrayList<Store.Item> out = new ArrayList<Store.Item>();
        if (!a.lock.isUnlocked() || a.lock.plain() == null) return out;
        out.addAll(Store.itemsFrom(a.lock.plain().optJSONArray("items")));
        return out;
    }

    int section(LinearLayout body, String name, ArrayList<Store.Item> items, String q, int sectionType) {
        ArrayList<Store.Item> hits = new ArrayList<Store.Item>();
        for (Store.Item it : items) {
            if (matches(it, q)) hits.add(it);
        }
        if (hits.isEmpty()) return 0;
        body.addView(UI.spacer(a, 12));
        TextView head = UI.text(a, name + " · " + hits.size(), 12, Palette.gold(), UI.MED);
        body.addView(head);
        body.addView(UI.spacer(a, 8));
        for (final Store.Item it : hits) {
            body.addView(resultRow(it, sectionType));
            body.addView(UI.spacer(a, 8));
        }
        return hits.size();
    }

    boolean matches(Store.Item it, String q) {
        return (it.title + " " + it.url + " " + it.body + " " + it.notes + " " + fieldsText(it)).toLowerCase().contains(q);
    }

    static String fieldsText(Store.Item it) {
        StringBuilder b = new StringBuilder();
        for (Store.Field f : it.fields) b.append(f.label).append(' ').append(f.value).append(' ');
        return b.toString();
    }

    View resultRow(final Store.Item it, final int sectionType) {
        LinearLayout card = UI.col(a);
        card.setBackground(UI.ripple(Palette.surf(), UI.ip(a, 16), Palette.alpha(Palette.accent(), 0.09f)));
        UI.pad(card, 14, 12, 14, 12);
        card.addView(UI.text(a, it.title.isEmpty() ? (it.url.isEmpty() ? "Untitled" : it.url) : it.title,
                14.5f, Palette.ink(), UI.MED));
        String snippet;
        if (sectionType == -1) {
            // never show a stored secret in a search snippet, only what the entry holds
            StringBuilder labels = new StringBuilder();
            for (Store.Field f : it.fields) {
                if (f.label.trim().isEmpty()) continue;
                if (labels.length() > 0) labels.append(" · ");
                labels.append(f.label.trim());
            }
            snippet = labels.length() > 0 ? labels.toString() : "Locked entry";
        } else if (!it.url.isEmpty()) {
            snippet = it.url;
        } else if (!it.body.trim().isEmpty()) {
            snippet = it.body.trim();
        } else {
            snippet = it.notes.trim();
        }
        if (!snippet.isEmpty()) {
            card.addView(UI.spacer(a, 5));
            TextView sv = UI.text(a, snippet.replace("\n", " "), 12, Palette.sub(), UI.REG);
            sv.setMaxLines(2);
            sv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(sv);
        }
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!it.url.isEmpty()) { a.openUrl(it.url); return; }
                if (sectionType == -1) {
                    a.push(new ImportantScreen(a).build(), null);
                } else if (sectionType == 100) {
                    a.push(new LinksScreen(a).build(), null);
                } else if (sectionType == 101) {
                    a.push(new LinksScreen(a, true).build(), null);
                } else {
                    a.push(new TextsScreen(a, sectionType).build(), null);
                }
            }
        });
        UI.press(card);
        return card;
    }

    View hintText() {
        LinearLayout c = UI.col(a);
        UI.pad(c, 6, 40, 6, 10);
        TextView t = UI.text(a, "Type to search links, posts, captions, job messages and your important data.",
                13, Palette.sub(), UI.REG);
        t.setGravity(Gravity.CENTER);
        c.addView(t);
        return c;
    }

    View noResults() {
        LinearLayout c = UI.col(a);
        UI.pad(c, 6, 40, 6, 10);
        TextView t = UI.text(a, "Nothing found", 15, Palette.ink(), UI.MED);
        t.setGravity(Gravity.CENTER);
        c.addView(t);
        return c;
    }
}
