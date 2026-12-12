package com.mdibrahim.mnotes;

import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.UUID;

/** Paste a list of links and save the whole batch into one section in one go.
 *  One link per line, each saved as its own entry, titled with its domain. */
public class Bulk {

    static final int LINKS = 0, DESIGN = 1, IMPORTANT = 2, POSTS = 3, CAPTIONS = 4, JOB = 5,
            PC = 6, GAMES = 7, MEDS = 8, MUSIC = 9, ADULT = 10;

    static final String[] LABELS = {"Links", "Design material", "Important data", "Posts", "Captions",
            "Job messages", "PC", "Games", "Medicines & treatment", "Music", "18+"};

    static final int[] ICONS = {Icon.LINK, Icon.BRUSH, Icon.SHIELD, Icon.NOTE, Icon.TAG, Icon.BRIEF,
            Icon.MONITOR, Icon.GAMEPAD, Icon.SHIELD, Icon.MUSIC, Icon.LOCK};

    private final MainActivity a;
    private ArrayList<String> urls = new ArrayList<String>();
    private int section = LINKS;
    private String folder = "";

    public Bulk(MainActivity a) { this.a = a; }

    public void start() { pasteSheet(); }

    // ---------------- parsing ----------------

    /** One link per line. A line without a scheme gets https://, blank lines and repeats are dropped,
     *  and anything that does not look like a link is skipped. */
    public static ArrayList<String> parse(String text) {
        ArrayList<String> out = new ArrayList<String>();
        HashSet<String> seen = new HashSet<String>();
        if (text == null) return out;
        for (String raw : text.split("\n")) {
            String s = raw.trim();
            if (s.isEmpty()) continue;
            int h = s.indexOf("http://");
            int hs = s.indexOf("https://");
            if (h < 0 || (hs >= 0 && hs < h)) h = hs;
            if (h > 0) s = s.substring(h);
            s = s.trim();
            int sp = s.indexOf(' ');
            if (sp > 0) s = s.substring(0, sp).trim();
            while (s.endsWith(",") || s.endsWith(".") || s.endsWith(";") || s.endsWith(")")) {
                s = s.substring(0, s.length() - 1).trim();
            }
            if (!s.startsWith("http://") && !s.startsWith("https://")) {
                if (s.contains(" ") || !s.contains(".")) continue;
                s = "https://" + s;
            }
            String host = host(s);
            if (host == null || !host.contains(".")) continue;
            if (!seen.add(s)) continue;
            out.add(s);
        }
        return out;
    }

    static String host(String url) {
        try {
            java.net.URI u = new java.net.URI(url);
            String h = u.getHost();
            if (h == null || h.isEmpty()) return null;
            if (h.startsWith("www.")) h = h.substring(4);
            return h;
        } catch (Exception e) {
            return null;
        }
    }

    /** The entry's title: the link's domain, without www. */
    public static String domain(String url) {
        String h = host(url);
        return h == null ? url : h;
    }

    // ---------------- step 1: paste ----------------

    void pasteSheet() {
        final LinearLayout body = a.panel();
        UI.pad(body, 20, 18, 20, 22);
        body.addView(UI.text(a, "Add many links", 18, Palette.ink(), UI.MED));
        body.addView(UI.spacer(a, 8));
        body.addView(UI.text(a, "Paste your links, one per line. Twenty, fifty, a hundred, as many as you like. "
                + "Each one is saved as its own entry, titled with its domain.", 13.5f, Palette.sub(), UI.REG));
        body.addView(UI.spacer(a, 14));

        final EditText box = UI.input(a, "https://…\nhttps://…", true, false);
        box.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_VARIATION_URI);
        box.setMinLines(7);
        box.setGravity(Gravity.TOP | Gravity.START);
        body.addView(box, new LinearLayout.LayoutParams(-1, UI.ip(a, 180)));

        final TextView count = UI.text(a, "No links yet", 12, Palette.gold(), UI.MED);
        body.addView(UI.spacer(a, 8));
        body.addView(count);

        box.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {}
            public void afterTextChanged(Editable e) {
                urls = parse(e.toString());
                count.setText(urls.isEmpty() ? "No links yet"
                        : urls.size() == 1 ? "1 link ready" : urls.size() + " links ready");
            }
        });

        LinearLayout btns = UI.dialogButtons(a);
        TextView cancel = UI.flatButton(a, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { a.closeOverlay(); } });
        TextView next = UI.flatButton(a, "Next", Palette.accent());
        next.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                urls = parse(box.getText().toString());
                if (urls.isEmpty()) { UI.shake(box); UI.toast(a, "Paste at least one link"); return; }
                a.closeOverlayNow();
                sectionSheet();
            }
        });
        btns.addView(cancel);
        btns.addView(next);
        body.addView(btns);
        a.showSheet(body);
        box.requestFocus();
    }

    // ---------------- step 2: which section ----------------

    void sectionSheet() {
        LinearLayout body = a.panel();
        UI.pad(body, 20, 18, 20, 14);
        body.addView(UI.text(a, "Save " + urls.size() + (urls.size() == 1 ? " link" : " links") + " to",
                18, Palette.ink(), UI.MED));
        body.addView(UI.spacer(a, 12));

        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = UI.col(a);
        scroll.addView(list);
        body.addView(scroll, new LinearLayout.LayoutParams(-1, UI.ip(a, 360)));

        for (int i = 0; i < LABELS.length; i++) {
            final int which = i;
            LinearLayout row = UI.row(a);
            row.setBackground(UI.ripple(Palette.surf2(), UI.ip(a, 14), Palette.alpha(Palette.accent(), 0.10f)));
            UI.pad(row, 14, 12, 14, 12);
            row.addView(new Icon(a, ICONS[i], Palette.gold(), 19));
            LinearLayout col = UI.col(a);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1f);
            clp.leftMargin = UI.ip(a, 12);
            col.setLayoutParams(clp);
            col.addView(UI.text(a, LABELS[i], 15, Palette.ink(), UI.MED));
            String sub = subtitle(i);
            if (!sub.isEmpty()) {
                col.addView(UI.spacer(a, 2));
                col.addView(UI.text(a, sub, 11.5f, Palette.sub(), UI.REG));
            }
            row.addView(col);
            row.addView(new Icon(a, Icon.CHEV, Palette.sub(), 16));
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    section = which;
                    folder = "";
                    a.closeOverlayNow();
                    if (foldersFor(which).isEmpty()) commit();
                    else folderSheet();
                }
            });
            UI.press(row);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.bottomMargin = UI.ip(a, 8);
            list.addView(row, rlp);
        }

        LinearLayout btns = UI.dialogButtons(a);
        TextView back = UI.flatButton(a, "Back", Palette.sub());
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.closeOverlayNow(); pasteSheet(); }
        });
        btns.addView(back);
        body.addView(btns);
        a.showSheet(body);
    }

    String subtitle(int which) {
        if (which == IMPORTANT) return a.lock.hasPassword() ? "Locked with your password" : "Not set up yet";
        if (which == ADULT) return a.adultReady() ? "Locked with your password" : "Not set up yet";
        if (which == MEDS) return a.medLocked() ? "Locked with your password" : "Plain notes";
        int n = foldersFor(which).size();
        if (n == 0) return which == LINKS || which == DESIGN ? "Links" : "Notes";
        return n == 1 ? "1 folder" : n + " folders";
    }

    ArrayList<Store.Folder> foldersFor(int which) {
        switch (which) {
            case LINKS: return a.store.folders;
            case DESIGN: return a.store.designFolders;
            case IMPORTANT: return new ArrayList<Store.Folder>();
            case POSTS: return a.store.foldersOf("posts");
            case CAPTIONS: return a.store.foldersOf("captions");
            case JOB: return a.store.foldersOf("covers");
            case PC: return a.store.foldersOf("pc");
            case GAMES: return a.store.foldersOf("games");
            case MEDS: return a.medFolders();
            case MUSIC: return a.store.foldersOf("music");
            case ADULT: return a.adultFolders();
            default: return new ArrayList<Store.Folder>();
        }
    }

    // ---------------- step 3: which folder ----------------

    void folderSheet() {
        LinearLayout body = a.panel();
        UI.pad(body, 20, 18, 20, 20);
        body.addView(UI.text(a, "Folder in " + LABELS[section], 18, Palette.ink(), UI.MED));
        body.addView(UI.spacer(a, 6));
        body.addView(UI.text(a, "Optional. Tap one, or make a new one.", 12.5f, Palette.sub(), UI.REG));
        body.addView(UI.spacer(a, 12));

        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        final LinearLayout chips = UI.row(a);
        hs.addView(chips);
        body.addView(hs);
        fillChips(chips);

        body.addView(UI.spacer(a, 18));
        LinearLayout btns = UI.dialogButtons(a);
        TextView back = UI.flatButton(a, "Back", Palette.sub());
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.closeOverlayNow(); sectionSheet(); }
        });
        TextView save = UI.flatButton(a, "Save " + urls.size() + (urls.size() == 1 ? " link" : " links"),
                Palette.accent());
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { commit(); }
        });
        btns.addView(back);
        btns.addView(save);
        body.addView(btns);
        a.showSheet(body);
    }

    void fillChips(final LinearLayout chips) {
        chips.removeAllViews();
        chips.addView(chip("None", folder.isEmpty(), new View.OnClickListener() {
            public void onClick(View v) { folder = ""; fillChips(chips); }
        }));
        for (final Store.Folder f : foldersFor(section)) {
            chips.addView(chip(f.name, f.id.equals(folder), new View.OnClickListener() {
                public void onClick(View v) { folder = f.id; fillChips(chips); }
            }));
        }
        chips.addView(chip("+ New", false, new View.OnClickListener() {
            public void onClick(View v) {
                a.prompt("New folder", "Folder name", "", false, new MainActivity.TextCallback() {
                    public void onText(String txt) {
                        String n = txt.trim();
                        if (n.isEmpty()) return;
                        Store.Folder f = new Store.Folder(UUID.randomUUID().toString(), n);
                        foldersFor(section).add(f);
                        folder = f.id;
                        a.closeOverlayNow();
                        folderSheet();
                    }
                });
            }
        }));
    }

    TextView chip(String label, boolean on, View.OnClickListener click) {
        TextView t = UI.text(a, label, 13, on ? (Palette.dark ? 0xFF1A100F : 0xFFFFFFFF) : Palette.ink(), UI.MED);
        t.setBackground(UI.ripple(on ? Palette.accent() : Palette.surf2(), UI.ip(a, 20),
                Palette.alpha(Palette.accent(), 0.12f)));
        t.setPadding(UI.ip(a, 14), UI.ip(a, 8), UI.ip(a, 14), UI.ip(a, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = UI.ip(a, 8);
        t.setLayoutParams(lp);
        t.setOnClickListener(click);
        UI.press(t);
        return t;
    }

    // ---------------- the lock, then the save ----------------

    void commit() {
        int need = lockedNeeds();
        if (need >= 0) { passwordSheet(need); return; }
        int n = saveNow();
        if (n > 0) {
            a.closeOverlayNow();
            UI.toast(a, "Added " + n + (n == 1 ? " link" : " links") + " to " + LABELS[section]);
            a.buzz(18);
            a.showHome(true);
        }
    }

    /** -1 when the section is open, otherwise the lock that has to be opened first. */
    int lockedNeeds() {
        if (section == ADULT) {
            if (!a.adultReady()) return ADULT;
            return a.adultLock.isUnlocked() ? -1 : ADULT;
        }
        if (section == IMPORTANT) {
            if (!a.lock.hasPassword()) return IMPORTANT;
            return a.lock.isUnlocked() ? -1 : IMPORTANT;
        }
        if (section == MEDS) {
            if (!a.medLocked()) return -1;
            return a.medLock.isUnlocked() ? -1 : MEDS;
        }
        return -1;
    }

    void passwordSheet(final int which) {
        boolean setup = (which == ADULT && !a.adultReady()) || (which == IMPORTANT && !a.lock.hasPassword());
        LinearLayout body = a.panel();
        UI.pad(body, 20, 18, 20, 20);
        body.addView(UI.text(a, LABELS[which], 18, Palette.ink(), UI.MED));
        body.addView(UI.spacer(a, 8));
        body.addView(UI.text(a, setup
                        ? "This section has no lock yet. Set one up from its own screen first, then come back here."
                        : "Enter your password to save these " + urls.size() + " links into it.",
                13.5f, Palette.sub(), UI.REG));
        if (setup) {
            LinearLayout btns0 = UI.dialogButtons(a);
            TextView ok0 = UI.flatButton(a, "Close", Palette.accent());
            ok0.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { a.closeOverlay(); } });
            btns0.addView(ok0);
            body.addView(btns0);
            a.showSheet(body);
            return;
        }
        body.addView(UI.spacer(a, 14));
        final EditText pw = UI.input(a, "Password", false, true);
        body.addView(pw);
        body.addView(Pad.forPassword(a, pw));
        body.addView(UI.spacer(a, 14));

        LinearLayout btns = UI.dialogButtons(a);
        TextView cancel = UI.flatButton(a, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { a.closeOverlay(); } });
        TextView save = UI.flatButton(a, "Save", Palette.accent());
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String p = pw.getText().toString();
                boolean ok = which == ADULT ? a.adultLock.unlock(p)
                        : which == IMPORTANT ? a.lock.unlock(p) : a.medLock.unlock(p);
                if (!ok) { UI.shake(pw); a.buzz(40); UI.toast(a, "Wrong password"); return; }
                if (which == ADULT) a.resetAdult();
                if (which == MEDS) a.resetMed();
                int n = saveNow();
                if (n > 0) {
                    a.closeOverlayNow();
                    UI.toast(a, "Added " + n + (n == 1 ? " link" : " links") + " to " + LABELS[which]);
                    a.buzz(18);
                    a.showHome(true);
                }
            }
        });
        btns.addView(cancel);
        btns.addView(save);
        body.addView(btns);
        a.showSheet(body);
    }

    /** Saves the batch into the chosen section. Returns how many entries went in. */
    public int saveNow() {
        if (urls.isEmpty()) return 0;
        if (lockedNeeds() >= 0) return 0;
        int n = 0;
        ArrayList<Store.Item> impList = section == IMPORTANT ? a.importantItems() : null;
        for (String u : urls) {
            Store.Item it = Store.Item.make();
            it.folder = folder;
            it.url = u;
            it.title = domain(u);
            if (section == LINKS) {
                it.kind = "link";
                a.store.links.add(it);
            } else if (section == DESIGN) {
                it.kind = "link";
                a.store.designLinks.add(it);
            } else if (section == ADULT) {
                it.kind = "link";
                a.adultItems().add(it);
            } else if (section == IMPORTANT) {
                it.fields.add(new Store.Field("Link", u));
                impList.add(it);
            } else {
                // a writing section keeps the link as a note: its domain as the title, the link as the text
                it.kind = "note";
                it.body = u;
                itemsFor(section).add(it);
            }
            n++;
        }
        if (section == IMPORTANT) a.saveImportant(impList);
        else persist();
        return n;
    }

    ArrayList<Store.Item> itemsFor(int which) {
        switch (which) {
            case POSTS: return a.store.posts;
            case CAPTIONS: return a.store.captions;
            case JOB: return a.store.covers;
            case PC: return a.store.pc;
            case GAMES: return a.store.games;
            case MEDS: return a.medItems();
            case MUSIC: return a.store.music;
            default: return a.store.posts;
        }
    }

    void persist() {
        switch (section) {
            case LINKS: a.store.saveLinks(); break;
            case DESIGN: a.store.saveLinkSection(true); break;
            case POSTS: a.store.saveText("posts", a.store.posts); break;
            case CAPTIONS: a.store.saveText("captions", a.store.captions); break;
            case JOB: a.store.saveText("covers", a.store.covers); break;
            case PC: a.store.savePc(); break;
            case GAMES: a.store.savePc(); break;
            case MEDS: a.saveMed(); break;
            case MUSIC: a.store.saveMusic(); break;
            case ADULT: a.saveAdult(); break;

        }
    }

    // ---------------- test hooks ----------------

    void setBatch(int section, String folder, ArrayList<String> urls) {
        this.section = section;
        this.folder = folder == null ? "" : folder;
        this.urls = urls;
    }

    public int section() { return section; }
}
