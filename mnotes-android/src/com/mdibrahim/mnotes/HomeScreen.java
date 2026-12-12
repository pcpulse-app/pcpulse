package com.mdibrahim.mnotes;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The five sections, a search box, and his credit line. */
public class HomeScreen {
    private final MainActivity a;

    public HomeScreen(MainActivity a) { this.a = a; }

    public View build() {
        LinearLayout root = UI.col(a);
        root.setBackgroundColor(Palette.bg());

        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = UI.col(a);
        UI.pad(body, 18, 22, 18, 26);
        scroll.addView(body, new FrameLayout.LayoutParams(-1, -2));

        // title row
        LinearLayout top = UI.row(a);
        LinearLayout titles = UI.col(a);
        titles.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        TextView name = UI.text(a, "M Notes", 28, Palette.ink(), UI.MED);
        titles.addView(name);
        titles.addView(UI.spacer(a, 4));
        TextView sub = UI.text(a, "Private notes, kept on this phone", 13, Palette.sub(), UI.REG);
        titles.addView(sub);
        top.addView(titles);

        LinearLayout gear = UI.row(a);
        gear.setGravity(Gravity.CENTER);
        gear.setBackground(UI.ripple(Palette.surf(), UI.ip(a, 18), Palette.alpha(Palette.accent(), 0.12f)));
        gear.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(a, 46), UI.ip(a, 46)));
        gear.addView(new Icon(a, Icon.GEAR, Palette.ink(), 21));
        gear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.openSettings(); }
        });
        UI.press(gear);
        top.addView(gear);
        body.addView(top);
        UI.fadeUp(top, 0, 10);

        body.addView(UI.spacer(a, 20));

        // search
        LinearLayout search = UI.row(a);
        search.setBackground(UI.ripple(Palette.surf(), UI.ip(a, 18), Palette.alpha(Palette.accent(), 0.10f)));
        UI.pad(search, 14, 14, 14, 14);
        search.addView(new Icon(a, Icon.SEARCH, Palette.sub(), 19));
        TextView sh = UI.text(a, "Search everything", 15, Palette.sub(), UI.REG);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, -2, 1f);
        slp.leftMargin = UI.ip(a, 10);
        sh.setLayoutParams(slp);
        search.addView(sh);
        search.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.push(new SearchScreen(a).build(), null); }
        });
        UI.press(search);
        body.addView(search);
        UI.fadeUp(search, 60, 12);

        body.addView(UI.spacer(a, 20));

        int folders = a.store.folders.size();
        int links = a.store.links.size();
        body.addView(card(Icon.LINK, "Links", links + (links == 1 ? " link" : " links") + " · "
                + folders + (folders == 1 ? " folder" : " folders"), Palette.accent(), 120,
                new Runnable() { public void run() { a.push(new LinksScreen(a).build(), null); } }));
        body.addView(UI.spacer(a, 12));
        int dLinks = a.store.designLinks.size(), dFolders = a.store.designFolders.size();
        body.addView(card(Icon.BRUSH, "Design material", dLinks + (dLinks == 1 ? " link" : " links") + " · "
                + dFolders + (dFolders == 1 ? " folder" : " folders"), Palette.gold(), 150,
                new Runnable() { public void run() { a.push(new LinksScreen(a, true).build(), null); } }));
        body.addView(UI.spacer(a, 12));
        String imp = a.lock.hasPassword()
                ? (a.lock.isUnlocked() ? "Unlocked" : "Locked with your password") : "Not set up yet";
        body.addView(card(Icon.LOCK, "Important data", imp, Palette.gold(), 180,
                new Runnable() { public void run() { a.push(new ImportantScreen(a).build(), null); } }));
        body.addView(UI.spacer(a, 12));
        int posts = a.store.posts.size();
        body.addView(card(Icon.NOTE, "Posts", posts + (posts == 1 ? " post" : " posts"), Palette.accent(), 240,
                new Runnable() { public void run() { a.push(new TextsScreen(a, TextsScreen.POSTS).build(), null); } }));
        body.addView(UI.spacer(a, 12));
        int caps = a.store.captions.size();
        body.addView(card(Icon.TAG, "Captions", caps + (caps == 1 ? " caption" : " captions"), Palette.gold(), 300,
                new Runnable() { public void run() { a.push(new TextsScreen(a, TextsScreen.CAPTIONS).build(), null); } }));
        body.addView(UI.spacer(a, 12));
        int cov = a.store.covers.size();
        body.addView(card(Icon.BRIEF, "Job messages", cov + (cov == 1 ? " message" : " messages"), Palette.accent(), 360,
                new Runnable() { public void run() { a.push(new TextsScreen(a, TextsScreen.COVERS).build(), null); } }));

        body.addView(UI.spacer(a, 12));
        int pcNotes = a.store.pc.size();
        body.addView(card(Icon.MONITOR, "PC", pcNotes + (pcNotes == 1 ? " note" : " notes"),
                Palette.gold(), 420,
                new Runnable() { public void run() { a.push(new TextsScreen(a, TextsScreen.PC).build(), null); } }));
        body.addView(UI.spacer(a, 12));
        int gameNotes = a.store.games.size();
        body.addView(card(Icon.GAMEPAD, "Games", gameNotes + (gameNotes == 1 ? " note" : " notes"),
                Palette.accent(), 480,
                new Runnable() { public void run() { a.push(new TextsScreen(a, TextsScreen.GAMES).build(), null); } }));

        body.addView(UI.spacer(a, 12));
        int meds = a.medLocked() ? -1 : a.store.medicines.size();
        body.addView(card(Icon.CROSS, "Medicines & treatment",
                a.medLocked() ? (a.medLock.isUnlocked() ? "Unlocked" : "Locked with your password")
                        : meds + (meds == 1 ? " note" : " notes"),
                Palette.gold(), 540,
                new Runnable() { public void run() {
                    a.push(new TextsScreen(a, TextsScreen.MEDICINES).build(), null);
                } }));

        if (a.adultVisible()) {
            body.addView(UI.spacer(a, 12));
            body.addView(card(Icon.LOCK, "18+", "Locked · private to you", Palette.danger(), 600,
                    new Runnable() { public void run() {
                        a.push(new AdultScreen(a).build(), null);
                    } }));
        }

        body.addView(UI.spacer(a, 12));
        int tracks = a.store.music.size();
        body.addView(card(Icon.MUSIC, "Music", tracks + (tracks == 1 ? " note" : " notes"),
                Palette.gold(), 630,
                new Runnable() { public void run() {
                    a.push(new TextsScreen(a, TextsScreen.MUSIC).build(), null);
                } }));

        body.addView(UI.spacer(a, 26));
        LinearLayout credit = a.creditBlock();
        body.addView(credit);
        UI.fadeUp(credit, 690, 8);

        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        return root;
    }

    View card(int icon, String title, String sub, int tint, int delay, final Runnable action) {
        LinearLayout row = UI.row(a);
        row.setBackground(UI.ripple(Palette.surf(), UI.ip(a, 20), Palette.alpha(tint, 0.10f)));
        UI.pad(row, 14, 16, 14, 16);
        row.setElevation(UI.dp(a, 1.5f));

        FrameLayout badge = new FrameLayout(a);
        badge.setBackground(UI.round(Palette.alpha(tint, Palette.dark ? 0.16f : 0.12f), UI.ip(a, 15)));
        badge.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(a, 46), UI.ip(a, 46)));
        Icon ic = new Icon(a, icon, tint, 23);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(UI.ip(a, 23), UI.ip(a, 23));
        ilp.gravity = Gravity.CENTER;
        badge.addView(ic, ilp);
        row.addView(badge);

        LinearLayout col = UI.col(a);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1f);
        clp.leftMargin = UI.ip(a, 14);
        col.setLayoutParams(clp);
        col.addView(UI.text(a, title, 16, Palette.ink(), UI.MED));
        col.addView(UI.spacer(a, 4));
        col.addView(UI.text(a, sub, 12.5f, Palette.sub(), UI.REG));
        row.addView(col);
        row.addView(new Icon(a, Icon.CHEV, Palette.alpha(Palette.sub(), 0.7f), 18));

        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { action.run(); }
        });
        UI.press(row);
        UI.fadeUp(row, delay, 16);
        return row;
    }
}
