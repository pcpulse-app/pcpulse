package com.mdibrahim.mnotes;

import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.UUID;

/** The 18+ section: links and notes in one list, always locked, private to him. */
public class AdultScreen {
    private final MainActivity a;
    private String filter = "";

    public AdultScreen(MainActivity a) { this.a = a; }

    boolean open() { return a.adultLock.isUnlocked(); }

    public View build() {
        LinearLayout root = UI.col(a);
        root.setBackgroundColor(Palette.bg());
        if (!a.adultReady()) {
            root.addView(a.header("18+", -1, null));
            root.addView(setupScreen());
            return root;
        }
        if (!open()) {
            root.addView(a.header("18+", -1, null));
            root.addView(lockScreen());
            return root;
        }
        root.addView(a.header("18+", Icon.PLUS, new View.OnClickListener() {
            public void onClick(View v) { chooser(); }
        }, Icon.LOCK, new View.OnClickListener() {
            public void onClick(View v) {
                a.saveAdult();
                a.adultLock.lock();
                a.resetAdult();
                a.replaceTop(build());
            }
        }));
        root.addView(banner());
        root.addView(folderBar());

        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UI.col(a);
        UI.pad(body, 16, 12, 16, 30);
        scroll.addView(body);

        ArrayList<Store.Item> items = new ArrayList<Store.Item>();
        for (Store.Item it : a.adultItems()) if (filter.isEmpty() || it.folder.equals(filter)) items.add(it);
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
            body.addView(UI.spacer(a, 16));
            LinearLayout add = UI.buttonRow(a, "New entry", Palette.accent(),
                    Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.PLUS);
            add.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { chooser(); }
            });
            body.addView(add);
        }
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        return root;
    }

    View banner() {
        LinearLayout bar = UI.row(a);
        bar.setBackground(UI.round(Palette.alpha(Palette.danger(), 0.12f), UI.ip(a, 14)));
        UI.pad(bar, 12, 9, 12, 9);
        bar.addView(new Icon(a, Icon.LOCK, Palette.danger(), 15));
        TextView t = UI.text(a, "18+  ·  private to you, locked on this phone", 12, Palette.danger(), UI.MED);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = UI.ip(a, 8);
        t.setLayoutParams(lp);
        bar.addView(t);
        LinearLayout wrap = UI.col(a);
        UI.pad(wrap, 16, 10, 16, 2);
        wrap.addView(bar);
        return wrap;
    }

    // ---------- locked ----------

    View badge(int icon, int tint, String label) {
        LinearLayout c = UI.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout b = new FrameLayout(a);
        b.setBackground(UI.round(Palette.alpha(tint, 0.13f), UI.ip(a, 26)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(UI.ip(a, 76), UI.ip(a, 76));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        b.setLayoutParams(lp);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(UI.ip(a, 36), UI.ip(a, 36));
        ilp.gravity = Gravity.CENTER;
        b.addView(new Icon(a, icon, tint, 36), ilp);
        c.addView(b);
        c.addView(UI.spacer(a, 18));
        TextView h = UI.text(a, label, 21, Palette.ink(), UI.MED);
        h.setGravity(Gravity.CENTER);
        c.addView(h);
        return c;
    }

    View setupScreen() {
        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UI.col(a);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        UI.pad(body, 22, 56, 22, 30);
        scroll.addView(body);
        body.addView(badge(Icon.LOCK, Palette.danger(), "18+"));
        body.addView(UI.spacer(a, 10));
        TextView sub = UI.text(a, "A private section for links and notes, adults only. It is locked from the "
                + "start: set a password and nothing in it is readable without that password.", 13.5f, Palette.sub(), UI.REG);
        sub.setGravity(Gravity.CENTER);
        body.addView(sub);
        body.addView(UI.spacer(a, 24));
        LinearLayout start = UI.buttonRow(a, "Set up the lock", Palette.accent(),
                Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.KEY);
        start.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.setupAdultLock(); }
        });
        body.addView(start);
        return scroll;
    }

    View lockScreen() {
        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UI.col(a);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        UI.pad(body, 22, 56, 22, 30);
        scroll.addView(body);
        body.addView(badge(Icon.LOCK, Palette.danger(), "18+"));
        body.addView(UI.spacer(a, 10));
        TextView sub = UI.text(a, "Private to you. Enter your password to open this section.", 13.5f, Palette.sub(), UI.REG);
        sub.setGravity(Gravity.CENTER);
        body.addView(sub);
        body.addView(UI.spacer(a, 22));
        final EditText pw = UI.input(a, "Password", false, true);
        body.addView(pw);
        body.addView(Pad.forPassword(a, pw));
        body.addView(UI.spacer(a, 16));
        LinearLayout unlock = UI.buttonRow(a, "Unlock", Palette.accent(),
                Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.KEY);
        unlock.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (a.adultLock.unlock(pw.getText().toString())) {
                    a.resetAdult();
                    a.buzz(16);
                    a.replaceTop(build());
                } else {
                    UI.shake(pw);
                    a.buzz(40);
                    UI.toast(a, "Wrong password");
                }
            }
        });
        body.addView(unlock);
        return scroll;
    }

    // ---------- folders ----------

    View folderBar() {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout bar = UI.row(a);
        UI.pad(bar, 14, 6, 14, 8);
        bar.addView(chip("All", filter.isEmpty(), new View.OnClickListener() {
            public void onClick(View v) { filter = ""; a.replaceTop(build()); }
        }));
        for (final Store.Folder f : a.adultFolders()) {
            View c = chip(f.name, f.id.equals(filter), new View.OnClickListener() {
                public void onClick(View v) { filter = f.id; a.replaceTop(build()); }
            });
            c.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    a.confirmDelete("Delete folder", f.name, "The entries inside stay, they just move to All.",
                            new Runnable() {
                                public void run() {
                                    a.adultFolders().remove(f);
                                    for (Store.Item it : a.adultItems()) if (it.folder.equals(f.id)) it.folder = "";
                                    a.saveAdult();
                                    filter = "";
                                    a.replaceTop(build());
                                }
                            });
                    return true;
                }
            });
            bar.addView(c);
        }
        bar.addView(chip("+ Folder", false, new View.OnClickListener() {
            public void onClick(View v) { newFolder(); }
        }));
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

    void newFolder() {
        a.prompt("New folder", "Folder name", "", false, new MainActivity.TextCallback() {
            public void onText(String text) {
                String n = text.trim();
                if (n.isEmpty()) return;
                a.adultFolders().add(new Store.Folder(UUID.randomUUID().toString(), n));
                a.saveAdult();
                a.replaceTop(build());
            }
        });
    }

    // ---------- list ----------

    View emptyState() {
        LinearLayout c = UI.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        UI.pad(c, 10, 30, 10, 16);
        c.addView(UI.text(a, "Nothing here yet", 17, Palette.ink(), UI.MED));
        c.addView(UI.spacer(a, 6));
        TextView s = UI.text(a, "Add a link or a note. Nothing is required.", 13, Palette.sub(), UI.REG);
        s.setGravity(Gravity.CENTER);
        c.addView(s);
        c.addView(UI.spacer(a, 18));
        LinearLayout start = UI.buttonRow(a, "New entry", Palette.accent(),
                Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.PLUS);
        start.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        start.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooser(); }
        });
        c.addView(start);
        return c;
    }

    boolean isLink(Store.Item it) { return "link".equals(it.kind) || (!it.url.isEmpty() && !"note".equals(it.kind)); }

    View itemRow(final Store.Item it) {
        LinearLayout card = UI.col(a);
        card.setBackground(UI.ripple(Palette.surf(), UI.ip(a, 18), Palette.alpha(Palette.danger(), 0.09f)));
        UI.pad(card, 16, 14, 16, 14);
        card.setElevation(UI.dp(a, 1));
        LinearLayout top = UI.row(a);
        top.addView(new Icon(a, isLink(it) ? Icon.LINK : Icon.NOTE, Palette.danger(), 17));
        TextView name = UI.text(a, it.title.isEmpty() ? (isLink(it) ? it.url : "Untitled") : it.title,
                15.5f, Palette.ink(), UI.MED);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = UI.ip(a, 10);
        name.setLayoutParams(tlp);
        name.setTextDirection(android.view.View.TEXT_DIRECTION_FIRST_STRONG);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(name);
        card.addView(top);
        if (isLink(it) && !it.url.isEmpty()) {
            card.addView(UI.spacer(a, 5));
            card.addView(UI.ltrLine(a, it.url, 12, Palette.accent()));
        } else if (!it.body.trim().isEmpty()) {
            card.addView(UI.spacer(a, 5));
            TextView pv = UI.text(a, it.body.trim().replace("\n", " "), 12.5f, Palette.sub(), UI.REG);
            pv.setMaxLines(2);
            pv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(pv);
        }
        String fn = "";
        for (Store.Folder f : a.adultFolders()) if (f.id.equals(it.folder)) fn = f.name;
        if (!fn.isEmpty()) {
            card.addView(UI.spacer(a, 8));
            TextView tag = UI.text(a, fn, 11, Palette.gold(), UI.MED);
            tag.setBackground(UI.round(Palette.alpha(Palette.gold(), 0.12f), UI.ip(a, 8)));
            tag.setPadding(UI.ip(a, 8), UI.ip(a, 3), UI.ip(a, 8), UI.ip(a, 3));
            LinearLayout wrap = UI.row(a);
            wrap.addView(tag);
            card.addView(wrap);
        }
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (isLink(it)) a.openUrl(it.url);
                else noteEditor(it);   // a note opens the note editor, never the link sheet
            }
        });
        card.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                a.confirmDelete("Delete entry", it.title.isEmpty() ? (isLink(it) ? it.url : "Untitled") : it.title,
                        isLink(it) ? it.url : "", new Runnable() {
                            public void run() {
                                a.adultItems().remove(it);
                                a.saveAdult();
                                a.replaceTop(build());
                            }
                        });
                return true;
            }
        });
        return card;
    }

    // ---------- editors ----------

    void chooser() {
        LinearLayout body = a.panel();
        UI.pad(body, 20, 16, 20, 22);
        body.addView(UI.text(a, "New entry", 17, Palette.ink(), UI.MED));
        body.addView(UI.spacer(a, 14));
        body.addView(choice(Icon.LINK, "Link", new Runnable() { public void run() { edit(null); } }));
        body.addView(UI.spacer(a, 8));
        body.addView(choice(Icon.NOTE, "Note", new Runnable() { public void run() { noteEditor(null); } }));
        a.showSheet(body);
    }

    LinearLayout choice(int icon, String label, final Runnable action) {
        LinearLayout row = UI.row(a);
        row.setBackground(UI.ripple(Palette.surf2(), UI.ip(a, 16), Palette.alpha(Palette.accent(), 0.10f)));
        UI.pad(row, 16, 14, 16, 14);
        row.addView(new Icon(a, icon, Palette.danger(), 19));
        TextView t = UI.text(a, label, 15, Palette.ink(), UI.MED);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = UI.ip(a, 12);
        t.setLayoutParams(lp);
        row.addView(t);
        row.addView(new Icon(a, Icon.CHEV, Palette.sub(), 16));
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.closeOverlayNow(); action.run(); }
        });
        UI.press(row);
        return row;
    }

    void folderChips(LinearLayout parent, final String[] chosen) {
        parent.addView(UI.spacer(a, 12));
        parent.addView(UI.text(a, "Folder (optional)", 12, Palette.sub(), UI.MED));
        parent.addView(UI.spacer(a, 6));
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        final LinearLayout chips = UI.row(a);
        hs.addView(chips);
        parent.addView(hs);
        fillChips(chips, chosen);
    }

    void fillChips(final LinearLayout chips, final String[] chosen) {
        chips.removeAllViews();
        chips.addView(chip("None", chosen[0].isEmpty(), new View.OnClickListener() {
            public void onClick(View v) { chosen[0] = ""; fillChips(chips, chosen); }
        }));
        for (final Store.Folder f : a.adultFolders()) {
            chips.addView(chip(f.name, f.id.equals(chosen[0]), new View.OnClickListener() {
                public void onClick(View v) { chosen[0] = f.id; fillChips(chips, chosen); }
            }));
        }
        chips.addView(chip("+ New", false, new View.OnClickListener() {
            public void onClick(View v) {
                a.prompt("New folder", "Folder name", "", false, new MainActivity.TextCallback() {
                    public void onText(String txt) {
                        String n = txt.trim();
                        if (n.isEmpty()) return;
                        Store.Folder f = new Store.Folder(UUID.randomUUID().toString(), n);
                        a.adultFolders().add(f);
                        chosen[0] = f.id;
                        a.saveAdult();
                        fillChips(chips, chosen);
                    }
                });
            }
        }));
    }

    void edit(final Store.Item existing) {
        LinearLayout body = a.panel();
        UI.pad(body, 20, 18, 20, 24);
        body.addView(UI.text(a, existing == null ? "New link" : "Edit link", 18, Palette.ink(), UI.MED));
        body.addView(UI.spacer(a, 12));
        final EditText title = UI.input(a, "Title", false, false);
        if (existing != null) title.setText(existing.title);
        body.addView(title);
        body.addView(UI.spacer(a, 10));
        final EditText url = UI.input(a, "https://…", false, false);
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        if (existing != null) url.setText(existing.url);
        body.addView(url);
        final String[] chosen = new String[]{ existing == null ? filter : existing.folder };
        folderChips(body, chosen);

        LinearLayout btns = UI.row(a);
        btns.setGravity(Gravity.END);
        btns.setPadding(0, UI.ip(a, 16), 0, 0);
        if (existing != null) {
            TextView del = UI.flatButton(a, "Delete", Palette.danger());
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    a.closeOverlayNow();
                    a.confirmDelete("Delete entry", existing.title.isEmpty() ? existing.url : existing.title,
                            existing.url, new Runnable() {
                                public void run() {
                                    a.adultItems().remove(existing);
                                    a.saveAdult();
                                    a.replaceTop(build());
                                }
                            });
                }
            });
            btns.addView(del);
        }
        TextView cancel = UI.flatButton(a, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { a.closeOverlay(); } });
        TextView save = UI.flatButton(a, "Save", Palette.accent());
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String u = url.getText().toString().trim();
                if (u.isEmpty()) { UI.shake(url); return; }
                String t = title.getText().toString().trim();
                if (t.isEmpty()) t = u.replaceFirst("^https?://", "").replaceFirst("/.*$", "");
                Store.Item it = existing == null ? Store.Item.make() : existing;
                it.kind = "link";
                it.title = t;
                it.url = u;
                it.folder = chosen[0];
                it.updated = System.currentTimeMillis();
                if (existing == null) a.adultItems().add(0, it);
                a.saveAdult();
                a.closeOverlayNow();
                a.replaceTop(build());
            }
        });
        btns.addView(cancel);
        btns.addView(save);
        body.addView(btns);
        a.showSheet(body);
        title.requestFocus();
    }

    void noteEditor(final Store.Item existing) {
        LinearLayout body = a.panel();
        UI.pad(body, 20, 18, 20, 24);
        body.addView(UI.text(a, existing == null ? "New note" : "Edit note", 18, Palette.ink(), UI.MED));
        body.addView(UI.spacer(a, 12));
        final EditText title = UI.input(a, "Title (optional)", false, false);
        if (existing != null) title.setText(existing.title);
        body.addView(title);
        body.addView(UI.spacer(a, 10));
        final EditText text = UI.input(a, "Write anything you like", true, false);
        text.setMinLines(8);
        text.setGravity(Gravity.TOP | Gravity.START);
        if (existing != null) text.setText(existing.body);
        body.addView(text, new LinearLayout.LayoutParams(-1, 0, 1f));
        final String[] chosen = new String[]{ existing == null ? filter : existing.folder };
        folderChips(body, chosen);

        LinearLayout btns = UI.row(a);
        btns.setGravity(Gravity.END);
        btns.setPadding(0, UI.ip(a, 14), 0, 0);
        if (existing != null) {
            TextView del = UI.flatButton(a, "Delete", Palette.danger());
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    a.closeOverlayNow();
                    a.confirmDelete("Delete entry", existing.title.isEmpty() ? "Untitled" : existing.title, "",
                            new Runnable() {
                                public void run() {
                                    a.adultItems().remove(existing);
                                    a.saveAdult();
                                    a.replaceTop(build());
                                }
                            });
                }
            });
            btns.addView(del);
        }
        TextView cancel = UI.flatButton(a, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { a.closeOverlay(); } });
        TextView save = UI.flatButton(a, "Save", Palette.accent());
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String b = text.getText().toString();
                String t = title.getText().toString().trim();
                Store.Item it = existing == null ? Store.Item.make() : existing;
                it.kind = "note";
                it.title = t.isEmpty() ? TextsScreen.firstLine(b) : t;
                it.body = b;
                it.url = "";
                it.folder = chosen[0];
                it.updated = System.currentTimeMillis();
                if (existing == null) a.adultItems().add(0, it);
                a.saveAdult();
                a.closeOverlayNow();
                a.replaceTop(build());
            }
        });
        btns.addView(cancel);
        btns.addView(save);
        body.addView(btns);
        a.showSheet(body);
        if (existing == null) text.requestFocus();
    }
}
