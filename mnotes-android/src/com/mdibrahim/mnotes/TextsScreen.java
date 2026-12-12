package com.mdibrahim.mnotes;

import android.app.Dialog;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;

/** Posts, captions and job messages: the three long-text sections. */
public class TextsScreen {
    public static final int POSTS = 0, CAPTIONS = 1, COVERS = 2;

    private final MainActivity a;
    private final int type;

    public TextsScreen(MainActivity a, int type) { this.a = a; this.type = type; }

    ArrayList<Store.Item> list() {
        if (type == POSTS) return a.store.posts;
        if (type == CAPTIONS) return a.store.captions;
        return a.store.covers;
    }

    void save() {
        if (type == POSTS) a.store.savePosts();
        else if (type == CAPTIONS) a.store.saveCaptions();
        else a.store.saveCovers();
    }

    String title() {
        return type == POSTS ? "Posts" : type == CAPTIONS ? "Captions" : "Job messages";
    }

    String hint() {
        return type == POSTS ? "Write anything long" : type == CAPTIONS ? "Advertising caption"
                : "Message you send when applying for a job";
    }

    int tint() { return type == CAPTIONS ? Palette.gold() : Palette.accent(); }

    int icon() { return type == POSTS ? Icon.NOTE : type == CAPTIONS ? Icon.TAG : Icon.BRIEF; }

    public View build() {
        LinearLayout root = UI.col(a);
        root.setBackgroundColor(Palette.bg());
        root.addView(a.header(title(), Icon.PLUS, new View.OnClickListener() {
            public void onClick(View v) { editor(null); }
        }));

        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UI.col(a);
        UI.pad(body, 16, 16, 16, 30);
        scroll.addView(body);

        ArrayList<Store.Item> items = list();
        if (items.isEmpty()) {
            body.addView(emptyState());
        } else {
            int i = 0;
            for (final Store.Item it : items) {
                View row = itemRow(it);
                body.addView(row);
                body.addView(UI.spacer(a, 10));
                UI.fadeUp(row, Math.min(i, 8) * 45, 12);
                i++;
            }
        }
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        return root;
    }

    View emptyState() {
        LinearLayout c = UI.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        UI.pad(c, 10, 60, 10, 20);
        FrameLayout badge = new FrameLayout(a);
        badge.setBackground(UI.round(Palette.alpha(tint(), 0.11f), UI.ip(a, 26)));
        badge.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(a, 74), UI.ip(a, 74)));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(UI.ip(a, 34), UI.ip(a, 34));
        ilp.gravity = Gravity.CENTER;
        badge.addView(new Icon(a, icon(), tint(), 34), ilp);
        c.addView(badge);
        c.addView(UI.spacer(a, 16));
        c.addView(UI.text(a, "Nothing here yet", 17, Palette.ink(), UI.MED));
        c.addView(UI.spacer(a, 6));
        TextView s = UI.text(a, "Tap + and start writing.", 13, Palette.sub(), UI.REG);
        s.setGravity(Gravity.CENTER);
        c.addView(s);
        return c;
    }

    View itemRow(final Store.Item it) {
        LinearLayout card = UI.col(a);
        card.setBackground(UI.ripple(Palette.surf(), UI.ip(a, 18), Palette.alpha(tint(), 0.09f)));
        UI.pad(card, 16, 15, 16, 15);
        card.setElevation(UI.dp(a, 1));
        card.addView(UI.text(a, it.title.isEmpty() ? "Untitled" : it.title, 15.5f, Palette.ink(), UI.MED));
        if (!it.body.trim().isEmpty()) {
            card.addView(UI.spacer(a, 6));
            TextView pv = UI.text(a, it.body.trim().replace("\n", " "), 12.5f, Palette.sub(), UI.REG);
            pv.setMaxLines(2);
            pv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(pv);
        }
        card.addView(UI.spacer(a, 9));
        LinearLayout meta = UI.row(a);
        String date = it.updated > 0
                ? DateFormat.format("d MMM yyyy", it.updated).toString() : "";
        TextView d = UI.text(a, date, 11, Palette.alpha(Palette.sub(), 0.85f), UI.REG);
        meta.addView(d);
        View grow = new View(a);
        grow.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        meta.addView(grow);
        TextView share = UI.text(a, type == COVERS ? "Share" : "Copy", 11.5f, tint(), UI.MED);
        share.setBackground(UI.round(Palette.alpha(tint(), 0.12f), UI.ip(a, 9)));
        share.setPadding(UI.ip(a, 10), UI.ip(a, 4), UI.ip(a, 10), UI.ip(a, 4));
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (type == COVERS) a.shareText(it.body);
                else a.copyText(it.title, it.body);
            }
        });
        UI.press(share);
        meta.addView(share);
        card.addView(meta);

        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { editor(it); }
        });
        return card;
    }

    void editor(final Store.Item existing) {
        final Dialog d = UI.sheet(a, new FrameLayout(a));
        LinearLayout body = UI.col(a);
        UI.pad(body, 20, 18, 20, 26);

        LinearLayout top = UI.row(a);
        top.addView(UI.text(a, existing == null ? "New " + (type == COVERS ? "message" : type == CAPTIONS ? "caption" : "post")
                : "Edit", 18, Palette.ink(), UI.MED));
        View grow = new View(a);
        grow.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(grow);
        if (existing != null) {
            TextView del = UI.flatButton(a, "Delete", Palette.danger());
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    d.dismiss();
                    a.confirm("Delete", "Delete this item?", "Delete", new Runnable() {
                        public void run() {
                            list().remove(existing);
                            save();
                            a.replaceTop(build());
                        }
                    });
                }
            });
            top.addView(del);
        }
        body.addView(top);
        body.addView(UI.spacer(a, 12));

        final android.widget.EditText title = UI.input(a, "Title", false, false);
        if (existing != null) title.setText(existing.title);
        body.addView(title);
        body.addView(UI.spacer(a, 10));

        final android.widget.EditText text = UI.input(a, hint(), true, false);
        text.setMinLines(8);
        text.setGravity(Gravity.TOP | Gravity.START);
        if (existing != null) text.setText(existing.body);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, 0, 1f);
        tlp.topMargin = UI.ip(a, 2);
        body.addView(text, tlp);

        final TextView count = UI.text(a, "", 11, Palette.sub(), UI.REG);
        count.setGravity(Gravity.END);
        body.addView(UI.spacer(a, 6));
        body.addView(count);
        final Runnable counter = new Runnable() {
            public void run() {
                String s = text.getText().toString().trim();
                int words = s.isEmpty() ? 0 : s.split("\\s+").length;
                count.setText(words + (words == 1 ? " word · " : " words · ") + s.length() + " characters");
            }
        };
        counter.run();
        text.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a1, int b, int c) {}
            public void onTextChanged(CharSequence s, int a1, int b, int c) { counter.run(); }
            public void afterTextChanged(android.text.Editable e) {}
        });

        LinearLayout btns = UI.row(a);
        btns.setGravity(Gravity.END);
        btns.setPadding(0, UI.ip(a, 12), 0, 0);
        TextView copy = UI.flatButton(a, "Copy", Palette.gold());
        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.copyText("text", text.getText().toString()); }
        });
        TextView share = UI.flatButton(a, "Share", Palette.gold());
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.shareText(text.getText().toString()); }
        });
        TextView saveBtn = UI.flatButton(a, "Save", Palette.accent());
        saveBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String b = text.getText().toString();
                String t = title.getText().toString().trim();
                if (b.trim().isEmpty() && t.isEmpty()) { d.dismiss(); return; }
                Store.Item it = existing == null ? Store.Item.make() : existing;
                it.title = t.isEmpty() ? firstLine(b) : t;
                it.body = b;
                it.updated = System.currentTimeMillis();
                if (existing == null) list().add(0, it);
                save();
                d.dismiss();
                a.replaceTop(build());
            }
        });
        btns.addView(copy);
        btns.addView(share);
        btns.addView(saveBtn);
        body.addView(btns);

        FrameLayout c = (FrameLayout) d.findViewById(android.R.id.content);
        c.removeAllViews();
        c.addView(body);
        d.show();
        if (existing == null) title.requestFocus();
    }

    static String firstLine(String s) {
        String t = s.trim();
        int nl = t.indexOf('\n');
        if (nl > 0) t = t.substring(0, nl);
        if (t.length() > 48) t = t.substring(0, 48) + "…";
        return t;
    }
}
