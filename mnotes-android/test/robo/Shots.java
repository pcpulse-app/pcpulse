package com.mdibrahim.mnotes;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.FileOutputStream;
import java.util.ArrayList;

/** Renders every screen of M Notes on the real Android graphics stack (Skia) and writes PNGs. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Shots {

    static final int W = 1080, H = 2400;
    static final String OUT = "/tmp/shots/";

    static void shot(Activity a, String name) throws Exception {
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        decor.draw(c);
        new java.io.File(OUT).mkdirs();
        FileOutputStream out = new FileOutputStream(OUT + name + ".png");
        b.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("shot " + name);
    }

    static void collect(View v, ArrayList<View> out) {
        out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    static void scrollHomeToBottom(MainActivity m) {
        View decor = m.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        ArrayList<View> all = new ArrayList<View>();
        collect(decor, all);
        for (View v : all) {
            if (v instanceof android.widget.ScrollView) {
                android.widget.ScrollView sv = (android.widget.ScrollView) v;
                sv.fullScroll(View.FOCUS_DOWN);
                sv.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
                sv.layout(0, 0, W, H);
            }
        }
    }

    static void fill(MainActivity m) throws Exception {
        // folders
        Store.Folder f1 = new Store.Folder("f1", "Design programs");
        Store.Folder f2 = new Store.Folder("f2", "Learning");
        m.store.folders.add(f1);
        m.store.folders.add(f2);
        m.store.links.add(link("موقعي الخاص بالبورتفوليو", "https://m0h2mm2debrahlm-lab.github.io/", f1.id));
        m.store.links.add(link("موقعي : MD Tech", "https://m0h2mm2debrahlm-lab.github.io/mdscripts-lab.github.io/", f1.id));
        m.store.links.add(link("موقع افلام", "https://a.qfilm.tv/category.php?cat=arabic-movies", f2.id));
        m.store.links.add(link("Figma", "https://www.figma.com", f1.id));
        m.store.links.add(link("Adobe Photoshop", "https://www.adobe.com/products/photoshop.html", f1.id));
        m.store.links.add(link("Illustrator tutorials", "https://helpx.adobe.com/illustrator/tutorials.html", f2.id));
        m.store.links.add(link("Coolors palette tool", "https://coolors.co", f2.id));
        m.store.links.add(link("Behance", "https://www.behance.net", ""));
        m.store.designFolders.add(new Store.Folder("d1", "Mockups"));
        m.store.designFolders.add(new Store.Folder("d2", "Fonts"));
        Store.Item d = link("Freepik mockups", "https://www.freepik.com/free-photos-vectors/mockup", "d1");
        m.store.designLinks.add(d);
        m.store.designLinks.add(link("Google Fonts", "https://fonts.google.com", "d2"));
        m.store.designLinks.add(link("Unsplash textures", "https://unsplash.com/s/photos/texture", "d1"));
        m.store.saveLinkSection(true);
        m.store.saveLinks();

        Store.Item p = Store.Item.make();
        p.title = "Why I stopped using filters";
        p.body = "For three years I put a filter on every design I posted. Last month I deleted all of them and "
                + "started posting the raw file. The reach dropped for a week, then it came back stronger, "
                + "because people finally trusted what they were looking at.\n\nIf you are starting out, post the "
                + "real thing. The work is better than the trick.";
        p.updated = System.currentTimeMillis();
        m.store.posts.add(p);
        Store.Item p2 = Store.Item.make();
        p2.title = "A logo is not a brand";
        p2.body = "A logo is one asset. A brand is what people say about you when the logo is not on screen.";
        p2.updated = System.currentTimeMillis() - 86400000L * 3;
        m.store.posts.add(p2);
        m.store.savePosts();

        Store.Item c1 = Store.Item.make();
        c1.title = "Ramadan offer";
        c1.body = "رمضان كريم 🌙\nخصم 30% على كل تصاميم السوشيال ميديا هذا الأسبوع.\nاحجز مكانك قبل نهاية الأسبوع.";
        c1.updated = System.currentTimeMillis();
        m.store.captions.add(c1);
        Store.Item c2 = Store.Item.make();
        c2.title = "New logo launch";
        c2.body = "New look, same hands behind it. Our new identity is live.";
        c2.updated = System.currentTimeMillis() - 86400000L * 2;
        m.store.captions.add(c2);
        m.store.saveCaptions();

        Store.Item v1 = Store.Item.make();
        v1.title = "Graphic designer application";
        v1.body = "Hello,\n\nI am Mohamed Ibrahim, a graphic designer with five years of experience in brand "
                + "identity and social media design. I would like to apply for the designer position at your company.\n\n"
                + "My portfolio: https://www.behance.net\n\nThank you for your time.";
        v1.updated = System.currentTimeMillis();
        m.store.covers.add(v1);
        m.store.saveCovers();

        Store.Item pc1 = Store.Item.make();
        pc1.title = "My laptop";
        pc1.body = "Lenovo IdeaPad Gaming 3\nProcessor: Ryzen 5 5600H\nGraphics: GTX 1650 4GB\nRAM: 16GB DDR4 3200\nStorage: 512GB NVMe SSD + 1TB HDD\nScreen: 15.6 inch 120Hz";
        pc1.updated = System.currentTimeMillis();
        m.store.pc.add(pc1);
        Store.Item pc2 = Store.Item.make();
        pc2.title = "Elden Ring";
        pc2.body = "Size: 60 GB\nMinimum: i5-8400, 12GB RAM, GTX 1060 3GB\nRecommended: i7-8700K, 16GB RAM, GTX 1070 8GB\n\n"
                + "Runs on medium around 50 fps. Cap it at 50 and it stays smooth.";
        pc2.updated = System.currentTimeMillis() - 3600000L;
        m.store.games.add(pc2);
        m.store.savePc();

        Store.Item med1 = Store.Item.make();
        med1.title = "Panadol Extra";
        med1.body = "500 mg + 65 mg caffeine\nTwo tablets every 6 hours, after food. Max 8 a day.";
        med1.updated = System.currentTimeMillis();
        m.store.medicines.add(med1);
        Store.Item med2 = Store.Item.make();
        med2.title = "Augmentin 1g";
        med2.body = "One tablet every 12 hours for 7 days.\nFinish the whole course even if it feels better.";
        med2.updated = System.currentTimeMillis() - 7200000L;
        m.store.medicines.add(med2);
        m.store.saveMedicines();
    }

    static Store.Item link(String t, String u, String folder) {
        Store.Item i = Store.Item.make();
        i.title = t;
        i.url = u;
        i.folder = folder;
        i.updated = System.currentTimeMillis();
        return i;
    }

    static void important(MainActivity m, int count) throws Exception {
        m.lock.create("test1234", "the usual one");
        ArrayList<Store.Item> items = new ArrayList<Store.Item>();
        Store.Item a = Store.Item.make();
        a.title = "National ID";
        a.fields.add(new Store.Field("Number", "29805120101234"));
        a.fields.add(new Store.Field("Expiry", "2030-04-12"));
        a.notes = "Scanned copy in the blue folder at home.";
        items.add(a);
        Store.Item b = Store.Item.make();
        b.title = "Bank account";
        b.fields.add(new Store.Field("Bank", "CIB"));
        b.fields.add(new Store.Field("IBAN", "EG38 0019 0005 0000 0000 6302 143"));
        items.add(b);
        Store.Item c = Store.Item.make();
        c.title = "Wi-Fi at the studio";
        c.fields.add(new Store.Field("Network", "MD-Design-5G"));
        c.fields.add(new Store.Field("Password", "studio-2026-pass"));
        items.add(c);
        JSONObject o = new JSONObject();
        JSONArray arr = new JSONArray();
        for (int i = 0; i < Math.min(count, items.size()); i++) arr.put(Store.itemsJson(items).get(i));
        o.put("items", arr);
        m.lock.save(o);
    }

    static boolean clickLabel(View root, String label) {
        ArrayList<View> all = new ArrayList<View>();
        walk(root, all);
        for (View v : all) {
            if (v instanceof android.widget.TextView) {
                CharSequence t = ((android.widget.TextView) v).getText();
                if (t != null && t.toString().equals(label)) {
                    View click = v;
                    for (int i = 0; i < 4 && click != null; i++) {
                        if (click.performClick()) return true;
                        click = click.getParent() instanceof View ? (View) click.getParent() : null;
                    }
                }
            }
        }
        return false;
    }

    static void type(View root, String text) {
        ArrayList<View> all = new ArrayList<View>();
        walk(root, all);
        for (View v : all) {
            if (v instanceof android.widget.EditText) {
                ((android.widget.EditText) v).setText(text);
                return;
            }
        }
    }

    static void walk(View v, ArrayList<View> out) {
        out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), out);
        }
    }

    @Test public void render() throws Exception {
        UI.anim = false;
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity m = c.get();
        fill(m);
        m.showHome(false);
        shot(m, "01-home-dark");
        m.about();
        shot(m, "01b-about-dark");
        m.closeOverlayNow();
        m.adultTap(); m.adultTap(); m.adultTap();
        m.showHome(false);
        shot(m, "01c-home-adult-revealed");
        scrollHomeToBottom(m);
        shot(m, "01d-home-adult-revealed-bottom");
        m.adultTap(); m.adultTap(); m.adultTap();
        m.showHome(false);
        m.setDark(false);
        shot(m, "02-home-light");
        m.setDark(true);
        m.push(new ImportantScreen(m).build(), null);
        shot(m, "00-important-setup-pad");
        m.showHome(false);

        View linksScreen = new LinksScreen(m).build();
        m.push(linksScreen, null);
        shot(m, "03-links");
        ArrayList<Icon> dots = new ArrayList<Icon>();
        ArrayList<View> all = new ArrayList<View>();
        walk(linksScreen, all);
        for (View v : all) if (v instanceof Icon && ((Icon) v).kind() == Icon.DOTS) dots.add((Icon) v);
        if (dots.size() > 1) {
            ((View) dots.get(1).getParent()).performClick();
            m.ui.postDelayed(new Runnable() { public void run() { } }, 250);
            shot(m, "03a-link-menu");
            clickLabel(m.overlay, "Delete");
            shot(m, "03b-delete-dialog");
            m.closeOverlayNow();
        }
        m.push(new LinksScreen(m, true).build(), null);
        shot(m, "03b-design-material");
        m.push(new TextsScreen(m, TextsScreen.POSTS).build(), null);
        shot(m, "04-posts");
        m.push(new TextsScreen(m, TextsScreen.CAPTIONS).build(), null);
        shot(m, "05-captions");
        m.push(new TextsScreen(m, TextsScreen.COVERS).build(), null);
        shot(m, "06-job-messages");
        m.push(new TextsScreen(m, TextsScreen.PC).build(), null);
        shot(m, "07-pc");
        ArrayList<Store.Item> keep = new ArrayList<Store.Item>(m.store.games);
        m.store.games.clear();
        m.push(new TextsScreen(m, TextsScreen.GAMES).build(), null);
        shot(m, "08-games-empty");
        m.store.games.addAll(keep);
        m.push(new TextsScreen(m, TextsScreen.GAMES).build(), null);
        shot(m, "09-games");
        // 18+ section: setup screen, then locked, then unlocked with a link and a note
        m.push(new AdultScreen(m).build(), null);
        shot(m, "07d-adult-setup");
        m.adultLock.create("lockpass", "");
        m.adultLock.lock();
        m.resetAdult();
        m.push(new AdultScreen(m).build(), null);
        shot(m, "07e-adult-locked");
        m.adultLock.unlock("lockpass");
        m.resetAdult();
        Store.Item al = Store.Item.make();
        al.kind = "link";
        al.title = "Private link";
        al.url = "https://example.invalid/private";
        Store.Item an = Store.Item.make();
        an.kind = "note";
        an.title = "A private note";
        an.body = "Whatever he wants to write here stays on this phone, encrypted.";
        ArrayList<Store.Item> adultList = new ArrayList<Store.Item>();
        adultList.add(al);
        adultList.add(an);
        JSONObject adultPayload = new JSONObject();
        adultPayload.put("items", Store.itemsJson(adultList));
        adultPayload.put("folders", Store.foldersJson(new ArrayList<Store.Folder>()));
        m.adultLock.save(adultPayload);
        m.resetAdult();
        m.push(new AdultScreen(m).build(), null);
        shot(m, "07f-adult-open");

        Store.Item song1 = Store.Item.make();
        song1.title = "Oud for editing";
        song1.body = "Slow oud and ney, 42 minutes.\nNo vocals, good for long design sessions.";
        song1.updated = System.currentTimeMillis();
        m.store.music.add(song1);
        Store.Item song2 = Store.Item.make();
        song2.title = "Elden Ring boss theme";
        song2.body = "For the gaming playlist.";
        song2.updated = System.currentTimeMillis() - 5400000L;
        m.store.music.add(song2);
        m.store.saveMusic();
        m.push(new TextsScreen(m, TextsScreen.MUSIC).build(), null);
        shot(m, "07g-music");

        m.push(new TextsScreen(m, TextsScreen.MEDICINES).build(), null);
        shot(m, "07b-medicines");
        // the same section with the lock turned on
        m.lock.create("lockpass", "");
        m.medLock.create("lockpass", "");
        JSONObject medPayload = new JSONObject();
        medPayload.put("items", Store.itemsJson(new ArrayList<Store.Item>(m.store.medicines)));
        medPayload.put("folders", Store.foldersJson(m.store.foldersOf("medicines")));
        m.medLock.save(medPayload);
        m.prefs.edit().putBoolean("medLocked", true).apply();
        m.store.medLocked = true;
        m.medLock.lock();
        m.resetMed();
        m.push(new TextsScreen(m, TextsScreen.MEDICINES).build(), null);
        shot(m, "07c-medicines-locked");
        m.push(new ImportantScreen(m).build(), null);
        shot(m, "13-important-setup");
        important(m, 3);
        m.lock.lock();
        m.push(new ImportantScreen(m).build(), null);
        shot(m, "08-important-locked");
        m.unlockMed();
        shot(m, "07i-medicines-pad-dialog");
        m.closeOverlayNow();
        m.lock.unlock("test1234");
        m.push(new ImportantScreen(m).build(), null);
        shot(m, "09-important-list");
        View search = new SearchScreen(m).build();
        m.push(search, null);
        type(search, "design");
        shot(m, "10-search");
        new Bulk(m).start();
        shot(m, "18-bulk-paste");
        type(m.overlay, "https://vt.tiktok.com/ZSSyHoRU3/\nhttps://www.behance.net/gallery/1\n"
                + "https://coolors.co/palettes/trending\nhttps://fonts.google.com/specimen/Cairo");
        shot(m, "18b-bulk-ready");
        clickLabel(m.overlay, "Next");
        shot(m, "18c-bulk-sections");
        clickLabel(m.overlay, "Links");
        shot(m, "18d-bulk-folder");
        m.closeOverlayNow();

        m.setDark(false);
        View lightLinks = new LinksScreen(m).build();
        m.push(lightLinks, null);
        shot(m, "16-links-light-dialog");
        ArrayList<View> la = new ArrayList<View>();
        walk(lightLinks, la);
        ArrayList<Icon> ld = new ArrayList<Icon>();
        for (View v : la) if (v instanceof Icon && ((Icon) v).kind() == Icon.DOTS) ld.add((Icon) v);
        if (ld.size() > 1) {
            ((View) ld.get(1).getParent()).performClick();
            clickLabel(m.overlay, "Delete");
            shot(m, "17-delete-light");
            m.closeOverlayNow();
        }
        m.push(new TextsScreen(m, TextsScreen.PC).build(), null);
        shot(m, "11-pc-light");
        m.push(new TextsScreen(m, TextsScreen.MEDICINES).build(), null);
        shot(m, "11b-medicines-light");
        new Bulk(m).start();
        type(m.overlay, "https://vt.tiktok.com/ZSSyHoRU3/\nhttps://www.behance.net/gallery/1\n"
                + "https://coolors.co/palettes/trending");
        shot(m, "18e-bulk-light");
        m.closeOverlayNow();
        m.push(new AdultScreen(m).build(), null);
        shot(m, "11c-adult-light");
        m.push(new TextsScreen(m, TextsScreen.MUSIC).build(), null);
        shot(m, "11d-music-light");
        m.unlockAdult(null);
        shot(m, "11e-adult-pad-dialog-light");
        m.closeOverlayNow();
        m.push(new LinksScreen(m, true).build(), null);
        shot(m, "14-design-light");
        m.push(new LinksScreen(m).build(), null);
        shot(m, "15-links-light");
        m.push(new ImportantScreen(m).build(), null);
        shot(m, "12-important-light");
        m.lock.lock();
        m.push(new ImportantScreen(m).build(), null);
        shot(m, "12b-important-lock-light");
        m.lock.unlock("test1234");
    }
}
