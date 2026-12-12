package com.mdibrahim.mnotes;

import android.app.Dialog;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.UUID;

/** Links, sorted into folders he names himself. */
public class LinksScreen {
    private final MainActivity a;
    private final boolean design;
    private String filter = "";   // folder id, "" = all

    public LinksScreen(MainActivity a) { this(a, false); }

    public LinksScreen(MainActivity a, boolean design) { this.a = a; this.design = design; }

    ArrayList<Store.Folder> folders() { return a.store.linkFolders(design); }

    ArrayList<Store.Item> items() { return a.store.linkItems(design); }

    void save() { a.store.saveLinkSection(design); }

    String folderName(String id) { return a.store.linkFolderName(design, id); }

    String title() { return design ? "Design material" : "Links"; }

    public View build() {
        LinearLayout root = UI.col(a);
        root.setBackgroundColor(Palette.bg());
        root.addView(a.header(title(), Icon.PLUS, new View.OnClickListener() {
            public void onClick(View v) { edit(null); }
        }));

        root.addView(folderBar());

        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UI.col(a);
        UI.pad(body, 16, 16, 16, 30);
        scroll.addView(body, new FrameLayout.LayoutParams(-1, -2));

        ArrayList<Store.Item> list = new ArrayList<Store.Item>();
        for (Store.Item it : items()) if (filter.isEmpty() || it.folder.equals(filter)) list.add(it);

        if (list.isEmpty()) {
            body.addView(emptyState());
        } else {
            int i = 0;
            for (final Store.Item it : list) {
                View row = linkRow(it);
                body.addView(row);
                body.addView(UI.spacer(a, 10));
                UI.fadeUp(row, Math.min(i, 8) * 45, 12);
                i++;
            }
        }
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        return root;
    }

    View folderBar() {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setBackgroundColor(Palette.bg());
        LinearLayout bar = UI.row(a);
        UI.pad(bar, 14, 10, 14, 10);

        bar.addView(chip("All", filter.isEmpty(), new View.OnClickListener() {
            public void onClick(View v) { filter = ""; refresh(); }
        }));
        for (final Store.Folder f : folders()) {
            View c = chip(f.name, f.id.equals(filter), new View.OnClickListener() {
                public void onClick(View v) { filter = f.id; refresh(); }
            });
            c.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) { folderMenu(f); return true; }
            });
            bar.addView(c);
        }
        View add = chip("+ Folder", false, new View.OnClickListener() {
            public void onClick(View v) { newFolder(); }
        });
        bar.addView(add);
        hs.addView(bar);
        return hs;
    }

    View chip(String label, boolean on, View.OnClickListener click) {
        TextView t = UI.text(a, label, 13, on ? (Palette.dark ? 0xFF1A100F : 0xFFFFFFFF) : Palette.sub(), UI.MED);
        t.setSingleLine(true);
        t.setBackground(UI.ripple(on ? Palette.accent() : Palette.surf(), UI.ip(a, 14),
                Palette.alpha(Palette.accent(), 0.16f)));
        UI.pad(t, 14, 9, 14, 9);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = UI.ip(a, 8);
        t.setLayoutParams(lp);
        t.setOnClickListener(click);
        UI.press(t);
        return t;
    }

    View emptyState() {
        LinearLayout c = UI.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        UI.pad(c, 10, 60, 10, 10);
        FrameLayout badge = new FrameLayout(a);
        badge.setBackground(UI.round(Palette.alpha(Palette.accent(), 0.10f), UI.ip(a, 26)));
        badge.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(a, 74), UI.ip(a, 74)));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(UI.ip(a, 34), UI.ip(a, 34));
        ilp.gravity = Gravity.CENTER;
        badge.addView(new Icon(a, Icon.FOLDER, Palette.accent(), 34), ilp);
        c.addView(badge);
        c.addView(UI.spacer(a, 16));
        TextView t = UI.text(a, design ? "No design links yet" : "No links here yet", 17, Palette.ink(), UI.MED);
        t.setGravity(Gravity.CENTER);
        c.addView(t);
        c.addView(UI.spacer(a, 6));
        TextView s = UI.text(a, design ? "Save the links you use for design work, in folders you name."
                : "Save a link and put it in whatever folder you like.", 13, Palette.sub(), UI.REG);
        s.setGravity(Gravity.CENTER);
        c.addView(s);
        c.addView(UI.spacer(a, 18));
        LinearLayout start = UI.buttonRow(a, "New link", Palette.accent(),
                Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.PLUS);
        start.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        start.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { edit(null); }
        });
        c.addView(start);
        return c;
    }

    View linkRow(final Store.Item it) {
        LinearLayout card = UI.col(a);
        card.setBackground(UI.ripple(Palette.surf(), UI.ip(a, 18), Palette.alpha(Palette.accent(), 0.09f)));
        UI.pad(card, 16, 14, 10, 14);
        card.setElevation(UI.dp(a, 1));

        LinearLayout top = UI.row(a);
        LinearLayout texts = UI.col(a);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        texts.addView(UI.text(a, it.title.isEmpty() ? it.url : it.title, 15.5f, Palette.ink(), UI.MED));
        texts.addView(UI.spacer(a, 5));
        TextView url = UI.text(a, it.url, 12.5f, Palette.accent(), UI.REG);
        url.setSingleLine(true);
        url.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        texts.addView(url);
        String fn = folderName(it.folder);
        if (!fn.isEmpty()) {
            texts.addView(UI.spacer(a, 7));
            TextView tag = UI.text(a, fn, 11, Palette.gold(), UI.MED);
            tag.setBackground(UI.round(Palette.alpha(Palette.gold(), 0.13f), UI.ip(a, 8)));
            tag.setPadding(UI.ip(a, 8), UI.ip(a, 3), UI.ip(a, 8), UI.ip(a, 3));
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
            tag.setLayoutParams(tlp);
            LinearLayout wrap = UI.row(a);
            wrap.addView(tag);
            texts.addView(wrap);
        }
        top.addView(texts);

        LinearLayout dots = UI.row(a);
        dots.setGravity(Gravity.CENTER);
        dots.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(a, 38), UI.ip(a, 38)));
        dots.setBackground(UI.ripple(android.graphics.Color.TRANSPARENT, UI.ip(a, 14), Palette.alpha(Palette.ink(), 0.08f)));
        dots.addView(new Icon(a, Icon.DOTS, Palette.sub(), 18));
        dots.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { itemMenu(it); }
        });
        UI.press(dots);
        top.addView(dots);
        card.addView(top);

        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.openUrl(it.url); }
        });
        return card;
    }

    void refresh() { a.replaceTop(build()); }

    // ---------- actions ----------

    void itemMenu(final Store.Item it) {
        final Dialog d = UI.sheet(a, new FrameLayout(a));
        LinearLayout body = UI.col(a);
        UI.pad(body, 20, 16, 20, 26);
        TextView title = UI.text(a, it.title.isEmpty() ? it.url : it.title, 16, Palette.ink(), UI.MED);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        body.addView(title);
        body.addView(UI.spacer(a, 14));
        body.addView(menuRow(d, Icon.EDIT, "Edit link", new Runnable() { public void run() { edit(it); } }));
        body.addView(menuRow(d, Icon.FOLDER, "Move to folder", new Runnable() { public void run() { moveDialog(it); } }));
        body.addView(menuRow(d, Icon.COPY, "Copy link", new Runnable() { public void run() { a.copyText("link", it.url); } }));
        body.addView(menuRow(d, Icon.TRASH, "Delete", new Runnable() { public void run() {
            a.confirm("Delete link", "Remove \"" + (it.title.isEmpty() ? it.url : it.title) + "\"?", "Delete",
                    new Runnable() { public void run() {
                        items().remove(it);
                        save();
                        refresh();
                    } });
        } }));
        FrameLayout c = (FrameLayout) d.findViewById(android.R.id.content);
        c.removeAllViews();
        c.addView(body);
        d.show();
    }

    LinearLayout menuRow(final Dialog d, int icon, String label, final Runnable action) {
        LinearLayout row = UI.row(a);
        row.setBackground(UI.ripple(Palette.surf2(), UI.ip(a, 14), Palette.alpha(Palette.accent(), 0.10f)));
        UI.pad(row, 14, 14, 14, 14);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = UI.ip(a, 8);
        row.setLayoutParams(lp);
        row.addView(new Icon(a, icon, icon == Icon.TRASH ? Palette.danger() : Palette.gold(), 19));
        TextView t = UI.text(a, label, 15, icon == Icon.TRASH ? Palette.danger() : Palette.ink(), UI.MED);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = UI.ip(a, 12);
        t.setLayoutParams(tlp);
        row.addView(t);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); action.run(); }
        });
        UI.press(row);
        return row;
    }

    void folderMenu(final Store.Folder f) {
        final Dialog d = UI.sheet(a, new FrameLayout(a));
        LinearLayout body = UI.col(a);
        UI.pad(body, 20, 16, 20, 26);
        body.addView(UI.text(a, "Folder: " + f.name, 16, Palette.ink(), UI.MED));
        body.addView(UI.spacer(a, 14));
        body.addView(menuRow(d, Icon.EDIT, "Rename folder", new Runnable() {
            public void run() {
                a.prompt("Rename folder", "Folder name", f.name, false, new MainActivity.TextCallback() {
                    public void onText(String text) {
                        String n = text.trim();
                        if (n.isEmpty()) return;
                        f.name = n;
                        save();
                        refresh();
                    }
                });
            }
        }));
        body.addView(menuRow(d, Icon.TRASH, "Delete folder", new Runnable() {
            public void run() {
                a.confirm("Delete folder", "The links inside stay, they just move to All.", "Delete", new Runnable() {
                    public void run() {
                        a.store.deleteLinkFolder(design, f.id);
                        filter = "";
                        refresh();
                    }
                });
            }
        }));
        FrameLayout c = (FrameLayout) d.findViewById(android.R.id.content);
        c.removeAllViews();
        c.addView(body);
        d.show();
    }

    void newFolder() {
        a.prompt("New folder", "Folder name", "", false, new MainActivity.TextCallback() {
            public void onText(String text) {
                String n = text.trim();
                if (n.isEmpty()) return;
                folders().add(new Store.Folder(UUID.randomUUID().toString(), n));
                save();
                refresh();
            }
        });
    }

    void moveDialog(final Store.Item it) {
        final Dialog d = UI.sheet(a, new FrameLayout(a));
        LinearLayout body = UI.col(a);
        UI.pad(body, 20, 16, 20, 26);
        body.addView(UI.text(a, "Move to", 16, Palette.ink(), UI.MED));
        body.addView(UI.spacer(a, 14));
        body.addView(menuRow(d, Icon.FOLDER, "No folder", new Runnable() {
            public void run() { it.folder = ""; save(); refresh(); }
        }));
        for (final Store.Folder f : folders()) {
            body.addView(menuRow(d, Icon.FOLDER, f.name, new Runnable() {
                public void run() { it.folder = f.id; save(); refresh(); }
            }));
        }
        body.addView(menuRow(d, Icon.PLUS, "New folder…", new Runnable() {
            public void run() { newFolderFor(it); }
        }));
        FrameLayout c = (FrameLayout) d.findViewById(android.R.id.content);
        c.removeAllViews();
        c.addView(body);
        d.show();
    }

    void newFolderFor(final Store.Item it) {
        a.prompt("New folder", "Folder name", "", false, new MainActivity.TextCallback() {
            public void onText(String text) {
                String n = text.trim();
                if (n.isEmpty()) return;
                Store.Folder f = new Store.Folder(UUID.randomUUID().toString(), n);
                folders().add(f);
                it.folder = f.id;
                save();
                refresh();
            }
        });
    }

    void edit(final Store.Item existing) {
        final Dialog d = UI.sheet(a, new FrameLayout(a));
        LinearLayout body = UI.col(a);
        UI.pad(body, 20, 18, 20, 26);
        body.addView(UI.text(a, existing == null ? "New link" : "Edit link", 18, Palette.ink(), UI.MED));
        body.addView(UI.spacer(a, 14));

        final android.widget.EditText title = UI.input(a, "Title", false, false);
        if (existing != null) title.setText(existing.title);
        body.addView(title);
        body.addView(UI.spacer(a, 10));
        final android.widget.EditText url = UI.input(a, "https://…", false, false);
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        if (existing != null) url.setText(existing.url);
        body.addView(url);

        body.addView(UI.spacer(a, 16));
        body.addView(UI.text(a, "Folder", 13, Palette.sub(), UI.MED));
        body.addView(UI.spacer(a, 8));
        final String[] chosen = new String[]{ existing == null ? filter : existing.folder };
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        final LinearLayout chips = UI.row(a);
        hs.addView(chips);
        body.addView(hs);

        final Runnable drawChips = new Runnable() {
            public void run() {
                chips.removeAllViews();
                chips.addView(chip("No folder", chosen[0].isEmpty(), new View.OnClickListener() {
                    public void onClick(View v) { chosen[0] = ""; }
                }));
                for (final Store.Folder f : folders()) {
                    View c = chip(f.name, f.id.equals(chosen[0]), new View.OnClickListener() {
                        public void onClick(View v) { chosen[0] = f.id; redraw(); }
                    });
                    chips.addView(c);
                }
                chips.addView(chip("+ New", false, new View.OnClickListener() {
                    public void onClick(View v) {
                        a.prompt("New folder", "Folder name", "", false, new MainActivity.TextCallback() {
                            public void onText(String text) {
                                String n = text.trim();
                                if (n.isEmpty()) return;
                                Store.Folder f = new Store.Folder(UUID.randomUUID().toString(), n);
                                folders().add(f);
                                chosen[0] = f.id;
                                redraw();
                            }
                        });
                    }
                }));
            }
            void redraw() { run(); }
        };
        drawChips.run();

        body.addView(UI.spacer(a, 20));
        LinearLayout btns = UI.row(a);
        btns.setGravity(Gravity.END);
        TextView cancel = UI.flatButton(a, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); }
        });
        TextView save = UI.flatButton(a, "Save", Palette.accent());
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String u = url.getText().toString().trim();
                if (u.isEmpty()) { UI.shake(url); return; }
                String t = title.getText().toString().trim();
                if (t.isEmpty()) t = u.replaceFirst("^https?://", "").replaceFirst("/.*$", "");
                Store.Item it = existing == null ? Store.Item.make() : existing;
                it.title = t;
                it.url = u;
                it.folder = chosen[0];
                it.updated = System.currentTimeMillis();
                if (existing == null) items().add(0, it);
                save();
                d.dismiss();
                refresh();
            }
        });
        btns.addView(cancel);
        btns.addView(save);
        body.addView(btns);

        FrameLayout c = (FrameLayout) d.findViewById(android.R.id.content);
        c.removeAllViews();
        c.addView(body);
        d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        title.requestFocus();
    }
}
