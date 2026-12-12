package com.mdibrahim.mnotes;

import android.app.Dialog;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.UUID;

/** The writing sections: Posts, Captions, Job messages, PC, Games.
 *  A title and free text, folders if he wants them, nothing required, nothing blocking. */
public class TextsScreen {
    public static final int POSTS = 0, CAPTIONS = 1, COVERS = 2, PC = 3, GAMES = 4, MEDICINES = 5, MUSIC = 6;

    private final MainActivity a;
    private final int type;
    private String filter = "";

    public TextsScreen(MainActivity a, int type) { this.a = a; this.type = type; }

    ArrayList<Store.Item> list() {
        if (type == POSTS) return a.store.posts;
        if (type == CAPTIONS) return a.store.captions;
        if (type == PC) return a.store.pc;
        if (type == GAMES) return a.store.games;
        if (type == MEDICINES) return a.medItems();
        if (type == MUSIC) return a.store.music;
        return a.store.covers;
    }

    String key() {
        if (type == POSTS) return "posts";
        if (type == CAPTIONS) return "captions";
        if (type == PC) return "pc";
        if (type == GAMES) return "games";
        if (type == MEDICINES) return "medicines";
        if (type == MUSIC) return "music";
        return "covers";
    }

    void save() {
        if (type == MEDICINES) { a.saveMed(); return; }
        if (type == MUSIC) { a.store.saveMusic(); return; }
        if (type == PC || type == GAMES) a.store.savePc();
        else a.store.saveText(key(), list());
    }

    ArrayList<Store.Folder> folders() {
        if (type == MEDICINES) return a.medFolders();
        return a.store.foldersOf(key());
    }

    String title() {
        if (type == POSTS) return "Posts";
        if (type == CAPTIONS) return "Captions";
        if (type == PC) return "PC";
        if (type == GAMES) return "Games";
        if (type == MEDICINES) return "Medicines & treatment";
        if (type == MUSIC) return "Music";
        return "Job messages";
    }

    String noun() {
        if (type == POSTS) return "post";
        if (type == CAPTIONS) return "caption";
        if (type == PC) return "note";
        if (type == GAMES) return "game";
        if (type == MEDICINES || type == MUSIC) return "note";
        return "message";
    }

    String hint() {
        if (type == POSTS) return "Write anything you like";
        if (type == CAPTIONS) return "Write anything you like";
        if (type == PC) return "Your machine, whatever you want to write about it";
        if (type == GAMES) return "The game, its size, requirements, your notes";
        if (type == MEDICINES) return "The medicine, the dose, what it is for, anything";
        if (type == MUSIC) return "A song, an artist, a mix, a lyric, anything";
        return "Write anything you like";
    }

    int tint() {
        return (type == CAPTIONS || type == PC || type == GAMES || type == MEDICINES || type == MUSIC)
                ? Palette.gold() : Palette.accent();
    }

    int icon() {
        if (type == POSTS) return Icon.NOTE;
        if (type == CAPTIONS) return Icon.TAG;
        if (type == PC) return Icon.MONITOR;
        if (type == GAMES) return Icon.GAMEPAD;
        if (type == MEDICINES) return Icon.CROSS;
        if (type == MUSIC) return Icon.MUSIC;
        return Icon.BRIEF;
    }

    boolean locked() { return type == MEDICINES && a.medLocked() && !a.medLock.isUnlocked(); }

    public View build() {
        LinearLayout root = UI.col(a);
        root.setBackgroundColor(Palette.bg());
        if (locked()) {
            root.addView(a.header(title(), -1, null, Icon.LOCK, null));
            root.addView(lockScreen());
            return root;
        }
        if (type == MEDICINES) {
            root.addView(a.header(title(), Icon.PLUS, new View.OnClickListener() {
                public void onClick(View v) { editor(null); }
            }, a.medLocked() ? Icon.LOCK : Icon.SHIELD, new View.OnClickListener() {
                public void onClick(View v) {
                    if (a.medLocked()) { a.medLock.lock(); a.resetMed(); a.replaceTop(build()); }
                    else a.setupMedLock();
                }
            }));
        } else {
            root.addView(a.header(title(), Icon.PLUS, new View.OnClickListener() {
                public void onClick(View v) { editor(null); }
            }));
        }
        root.addView(folderBar());

        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UI.col(a);
        UI.pad(body, 16, 14, 16, 30);
        scroll.addView(body);

        ArrayList<Store.Item> items = new ArrayList<Store.Item>();
        for (Store.Item it : list()) if (filter.isEmpty() || it.folder.equals(filter)) items.add(it);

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
        if (!items.isEmpty()) {
            body.addView(UI.spacer(a, 18));
            LinearLayout add = UI.buttonRow(a, "New " + noun(), Palette.accent(),
                    Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.PLUS);
            add.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { editor(null); }
            });
            body.addView(add);
        }
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        return root;
    }

    /** Shown when the medicines section is locked and not yet opened. */
    View lockScreen() {
        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UI.col(a);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        UI.pad(body, 22, 60, 22, 30);
        scroll.addView(body);
        FrameLayout badge = new FrameLayout(a);
        badge.setBackground(UI.round(Palette.alpha(Palette.gold(), 0.13f), UI.ip(a, 26)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(UI.ip(a, 76), UI.ip(a, 76));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        badge.setLayoutParams(lp);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(UI.ip(a, 36), UI.ip(a, 36));
        ilp.gravity = Gravity.CENTER;
        badge.addView(new Icon(a, Icon.LOCK, Palette.gold(), 36), ilp);
        body.addView(badge);
        body.addView(UI.spacer(a, 18));
        TextView head = UI.text(a, "Locked", 21, Palette.ink(), UI.MED);
        head.setGravity(Gravity.CENTER);
        body.addView(head);
        body.addView(UI.spacer(a, 8));
        TextView sub = UI.text(a, "Enter your password to open your medicines and treatment notes.", 13.5f, Palette.sub(), UI.REG);
        sub.setGravity(Gravity.CENTER);
        body.addView(sub);
        body.addView(UI.spacer(a, 22));
        final android.widget.EditText pw = UI.input(a, "Password", false, true);
        body.addView(pw);
        body.addView(Pad.forPassword(a, pw));
        body.addView(UI.spacer(a, 16));
        LinearLayout unlock = UI.buttonRow(a, "Unlock", Palette.accent(),
                Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.KEY);
        unlock.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (a.medLock.unlock(pw.getText().toString())) {
                    a.resetMed();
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
        body.addView(UI.spacer(a, 18));
        TextView off = UI.text(a, "Remove the lock", 13, Palette.danger(), UI.MED);
        off.setGravity(Gravity.CENTER);
        off.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.turnOffMedLock(); }
        });
        UI.press(off);
        body.addView(off);
        return scroll;
    }

    // ---------- folders ----------

    View folderBar() {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout bar = UI.row(a);
        UI.pad(bar, 14, 8, 14, 8);
        bar.addView(chip("All", filter.isEmpty(), new View.OnClickListener() {
            public void onClick(View v) { filter = ""; a.replaceTop(build()); }
        }));
        for (final Store.Folder f : folders()) {
            View c = chip(f.name, f.id.equals(filter), new View.OnClickListener() {
                public void onClick(View v) { filter = f.id; a.replaceTop(build()); }
            });
            c.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    a.confirm("Delete folder", "The notes inside stay, they just move to All.", "Delete",
                            new Runnable() {
                                public void run() {
                                    a.store.deleteTextFolder(key(), f.id);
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
                folders().add(new Store.Folder(UUID.randomUUID().toString(), n));
                save();
                a.replaceTop(build());
            }
        });
    }

    // ---------- list ----------

    View emptyState() {
        LinearLayout c = UI.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        UI.pad(c, 10, 44, 10, 16);
        FrameLayout badge = new FrameLayout(a);
        badge.setBackground(UI.round(Palette.alpha(tint(), 0.11f), UI.ip(a, 26)));
        badge.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(a, 74), UI.ip(a, 74)));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(UI.ip(a, 34), UI.ip(a, 34));
        ilp.gravity = Gravity.CENTER;
        badge.addView(new Icon(a, icon(), tint(), 34), ilp);
        c.addView(badge);
        c.addView(UI.spacer(a, 16));
        TextView head = UI.text(a, "Nothing here yet", 17, Palette.ink(), UI.MED);
        head.setGravity(Gravity.CENTER);
        c.addView(head);
        c.addView(UI.spacer(a, 6));
        TextView s = UI.text(a, "Tap + and write whatever you want. Nothing is required.", 13, Palette.sub(), UI.REG);
        s.setGravity(Gravity.CENTER);
        c.addView(s);
        c.addView(UI.spacer(a, 18));
        LinearLayout start = UI.buttonRow(a, "New " + noun(), Palette.accent(),
                Palette.dark ? 0xFF1A100F : 0xFFFFFFFF, Icon.PLUS);
        start.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        start.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { editor(null); }
        });
        c.addView(start);
        return c;
    }

    View itemRow(final Store.Item it) {
        LinearLayout card = UI.col(a);
        card.setBackground(UI.ripple(Palette.surf(), UI.ip(a, 18), Palette.alpha(tint(), 0.09f)));
        UI.pad(card, 16, 15, 16, 15);
        card.setElevation(UI.dp(a, 1));
        TextView name = UI.text(a, it.title.isEmpty() ? "Untitled" : it.title, 15.5f, Palette.ink(), UI.MED);
        name.setTextDirection(android.view.View.TEXT_DIRECTION_FIRST_STRONG);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(name);
        if (!it.body.trim().isEmpty()) {
            card.addView(UI.spacer(a, 6));
            TextView pv = UI.text(a, it.body.trim().replace("\n", " "), 12.5f, Palette.sub(), UI.REG);
            pv.setMaxLines(3);
            pv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(pv);
        }
        card.addView(UI.spacer(a, 9));
        LinearLayout meta = UI.row(a);
        String date = it.updated > 0 ? DateFormat.format("d MMM yyyy", it.updated).toString() : "";
        meta.addView(UI.text(a, date, 11, Palette.alpha(Palette.sub(), 0.85f), UI.REG));
        String fn = a.store.folderName(key(), it.folder);
        if (!fn.isEmpty()) {
            TextView tag = UI.text(a, fn, 11, Palette.gold(), UI.MED);
            tag.setBackground(UI.round(Palette.alpha(Palette.gold(), 0.12f), UI.ip(a, 8)));
            tag.setPadding(UI.ip(a, 8), UI.ip(a, 3), UI.ip(a, 8), UI.ip(a, 3));
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
            tlp.leftMargin = UI.ip(a, 8);
            tag.setLayoutParams(tlp);
            meta.addView(tag);
        }
        View grow = new View(a);
        grow.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        meta.addView(grow);
        TextView quick = UI.text(a, "Share", 11.5f, tint(), UI.MED);
        quick.setBackground(UI.round(Palette.alpha(tint(), 0.12f), UI.ip(a, 9)));
        quick.setPadding(UI.ip(a, 10), UI.ip(a, 4), UI.ip(a, 10), UI.ip(a, 4));
        quick.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.shareText(it.body); }
        });
        UI.press(quick);
        meta.addView(quick);
        card.addView(meta);

        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { editor(it); }
        });
        card.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                a.confirmDelete("Delete " + noun(),
                        it.title.isEmpty() ? "This " + noun() : it.title, "",
                        new Runnable() {
                            public void run() {
                                list().remove(it);
                                save();
                                a.replaceTop(build());
                            }
                        });
                return true;
            }
        });
        return card;
    }

    // ---------- editor ----------

    void editor(final Store.Item existing) {
        LinearLayout body = a.panel();
        UI.pad(body, 20, 18, 20, 26);

        LinearLayout top = UI.row(a);
        top.addView(UI.text(a, existing == null ? "New " + noun() : "Edit", 18, Palette.ink(), UI.MED));
        View grow = new View(a);
        grow.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(grow);
        if (existing != null) {
            TextView del = UI.flatButton(a, "Delete", Palette.danger());
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    a.closeOverlayNow();
                    a.confirmDelete("Delete " + noun(),
                            existing.title.isEmpty() ? "This " + noun() : existing.title, "",
                            new Runnable() {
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

        final android.widget.EditText title = UI.input(a, "Title (optional)", false, false);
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

        body.addView(UI.spacer(a, 8));
        body.addView(UI.text(a, "Folder (optional)", 12, Palette.sub(), UI.MED));
        body.addView(UI.spacer(a, 6));
        final String[] chosen = new String[]{ existing == null ? filter : existing.folder };
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        final LinearLayout chips = UI.row(a);
        hs.addView(chips);
        body.addView(hs);
        fillChips(chips, chosen);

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
        btns.setPadding(0, UI.ip(a, 10), 0, 0);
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
                Store.Item it = existing == null ? Store.Item.make() : existing;
                it.title = t.isEmpty() ? firstLine(b) : t;
                it.body = b;
                it.folder = chosen[0];
                it.updated = System.currentTimeMillis();
                if (existing == null) list().add(0, it);
                save();
                a.closeOverlayNow();
                a.replaceTop(build());
            }
        });
        btns.addView(copy);
        btns.addView(share);
        btns.addView(saveBtn);
        body.addView(btns);

        a.showSheet(body);
        if (existing == null) text.requestFocus();
    }

    void fillChips(final LinearLayout chips, final String[] chosen) {
        chips.removeAllViews();
        chips.addView(chip("None", chosen[0].isEmpty(), new View.OnClickListener() {
            public void onClick(View v) { chosen[0] = ""; fillChips(chips, chosen); }
        }));
        for (final Store.Folder f : folders()) {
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
                        folders().add(f);
                        chosen[0] = f.id;
                        save();
                        fillChips(chips, chosen);
                    }
                });
            }
        }));
    }

    static String firstLine(String s) {
        String t = s.trim();
        int nl = t.indexOf('\n');
        if (nl > 0) t = t.substring(0, nl);
        if (t.length() > 48) t = t.substring(0, 48) + "…";
        return t.isEmpty() ? "" : t;
    }
}
