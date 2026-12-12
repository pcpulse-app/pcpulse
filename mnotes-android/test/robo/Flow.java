package com.mdibrahim.mnotes;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;

import static org.junit.Assert.*;

/** Walks the real flows: password lock, folders, search, share, backup round trip. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Flow {

    static MainActivity start() {
        UI.anim = false;
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        return c.get();
    }

    static void walk(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), out);
        }
    }

    static View findClickable(View root, String contains) {
        ArrayList<View> all = new ArrayList<View>();
        walk(root, all);
        for (View v : all) {
            if (v instanceof android.widget.TextView) {
                CharSequence t = ((android.widget.TextView) v).getText();
                if (t != null && t.toString().contains(contains)) return v;
            }
        }
        return null;
    }

    @Test public void passwordLockProtectsEntries() throws Exception {
        MainActivity m = start();
        assertFalse(m.lock.hasPassword());
        assertTrue(m.lock.create("hunter2", "my hint"));
        assertTrue(m.lock.isUnlocked());

        ArrayList<Store.Item> list = new ArrayList<Store.Item>();
        Store.Item it = Store.Item.make();
        it.title = "Passport";
        it.fields.add(new Store.Field("Number", "A1234567"));
        list.add(it);
        JSONObject o = new JSONObject();
        o.put("items", Store.itemsJson(list));
        m.lock.save(o);

        m.lock.lock();
        assertFalse(m.lock.isUnlocked());
        assertNull(m.lock.plain());

        // the file on disk must not contain the plain text
        String raw = new String(java.nio.file.Files.readAllBytes(
                new File(m.getFilesDir(), "important.json").toPath()), "UTF-8");
        assertFalse("plain text leaked to disk", raw.contains("A1234567"));
        assertFalse("title leaked to disk", raw.contains("Passport"));

        assertFalse(m.lock.unlock("wrong"));
        assertTrue(m.lock.unlock("hunter2"));
        assertTrue(m.lock.plain().toString().contains("A1234567"));

        // change password: old one stops working
        assertTrue(m.lock.changePassword("hunter2", "newpass1"));
        m.lock.lock();
        assertFalse(m.lock.unlock("hunter2"));
        assertTrue(m.lock.unlock("newpass1"));
        assertTrue(m.lock.plain().toString().contains("Passport"));
    }

    @Test public void foldersAndLinks() {
        MainActivity m = start();
        m.store.folders.add(new Store.Folder("fa", "Work"));
        Store.Item l = Store.Item.make();
        l.title = "Dribbble";
        l.url = "https://dribbble.com";
        l.folder = "fa";
        m.store.links.add(l);
        m.store.saveLinks();

        // survives a reload from disk
        Store again = new Store(m);
        assertEquals(1, again.folders.size());
        assertEquals("Work", again.folders.get(0).name);
        assertEquals("https://dribbble.com", again.links.get(0).url);

        again.deleteFolder("fa");
        assertEquals(0, again.folders.size());
        assertEquals("", again.links.get(0).folder);
    }

    @Test public void tappingALinkOpensTheBrowser() {
        MainActivity m = start();
        Store.Item l = Store.Item.make();
        l.title = "Behance";
        l.url = "https://www.behance.net";
        m.store.links.add(l);
        m.store.saveLinks();

        View screen = new LinksScreen(m).build();
        m.show(screen, false);
        View title = findClickable(screen, "Behance");
        assertNotNull(title);
        // walk up to the card that carries the click listener
        View card = title;
        while (card != null && card.getId() == View.NO_ID && !(card instanceof LinearLayout)) card = (View) card.getParent();
        View target = title;
        for (int i = 0; i < 4 && target != null; i++) {
            target.performClick();
            Intent next = Shadows.shadowOf((Activity) m).getNextStartedActivity();
            if (next != null) {
                assertEquals(Intent.ACTION_VIEW, next.getAction());
                assertEquals(Uri.parse("https://www.behance.net"), next.getData());
                return;
            }
            target = (View) target.getParent();
        }
        fail("no browser intent was fired");
    }

    static void collectTexts(View v, java.util.List<String> out) {
        if (v instanceof android.widget.TextView) {
            CharSequence t = ((android.widget.TextView) v).getText();
            if (t != null && t.length() > 0) out.add(t.toString());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTexts(g.getChildAt(i), out);
        }
    }

    static ArrayList<Icon> dotsOf(View root) {
        ArrayList<View> all = new ArrayList<View>();
        walk(root, all);
        ArrayList<Icon> dots = new ArrayList<Icon>();
        for (View v : all) if (v instanceof Icon && ((Icon) v).kind() == Icon.DOTS) dots.add((Icon) v);
        return dots;
    }

    /** Clicks the nearest clickable ancestor of a label, the way a finger on the row would. */
    static void clickText(View root, String label) {
        ArrayList<View> all = new ArrayList<View>();
        walk(root, all);
        for (View v : all) {
            if (v instanceof android.widget.TextView) {
                CharSequence t = ((android.widget.TextView) v).getText();
                if (t != null && t.toString().equals(label)) {
                    View click = v;
                    for (int i = 0; i < 4 && click != null; i++) {
                        if (click.performClick()) return;
                        click = click.getParent() instanceof View ? (View) click.getParent() : null;
                    }
                    fail("nothing clickable around " + label);
                }
            }
        }
        fail("no view with text " + label);
    }

    @Test public void menuAndDeleteTargetTheRowYouTapped() {
        MainActivity m = start();
        Store.Item a = Store.Item.make();
        a.title = "موقعي الخاص بالبورتفوليو";
        a.url = "https://first.example";
        Store.Item b = Store.Item.make();
        b.title = "موقعي : MD Tech";
        b.url = "https://second.example";
        Store.Item c = Store.Item.make();
        c.title = "البورتفوليو في بيهانس";
        c.url = "https://third.example";
        m.store.links.add(a);
        m.store.links.add(b);
        m.store.links.add(c);
        m.store.saveLinks();

        View screen = new LinksScreen(m).build();
        m.show(screen, false);
        screen.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        screen.layout(0, 0, 1080, 2400);

        ArrayList<Icon> dots = dotsOf(screen);
        assertEquals("one menu button per link", 3, dots.size());

        // tap the menu on the second row
        ((View) dots.get(1).getParent()).performClick();
        assertTrue("menu did not open", m.overlayOpen());
        ArrayList<String> menuTexts = new ArrayList<String>();
        collectTexts(m.overlay, menuTexts);
        String menu = menuTexts.toString();
        assertTrue("menu must name the row that opened it: " + menu, menu.contains("MD Tech"));
        assertFalse("menu must not name another row: " + menu, menu.contains("موقعي الخاص بالبورتفوليو"));

        // the panel must be opaque, not see-through
        View panel = m.overlay.getChildAt(m.overlay.getChildCount() - 1);
        android.graphics.drawable.Drawable bg = panel.getBackground();
        assertTrue(bg instanceof android.graphics.drawable.GradientDrawable);
        assertEquals("panel background must be fully opaque", 255,
                ((android.graphics.drawable.GradientDrawable) bg).getColor().getDefaultColor() >>> 24);

        // delete from that menu
        clickText(m.overlay, "Delete");
        ArrayList<String> confirmTexts = new ArrayList<String>();
        collectTexts(m.overlay, confirmTexts);
        String confirm = confirmTexts.toString();
        assertTrue("delete confirmation did not open: " + confirm, confirm.contains("Delete link"));
        assertTrue("confirmation must name the same link: " + confirm, confirm.contains("MD Tech"));
        assertFalse("confirmation must not name another link: " + confirm,
                confirm.contains("موقعي الخاص بالبورتفوليو"));
        assertTrue("confirmation must show the url: " + confirm, confirm.contains("https://second.example"));

        clickText(m.overlay, "Delete");
        assertEquals("only the tapped link is deleted", 2, m.store.links.size());
        for (Store.Item left : m.store.links) assertNotEquals("https://second.example", left.url);
        assertEquals("https://first.example", m.store.links.get(0).url);
        assertEquals("https://third.example", m.store.links.get(1).url);
    }

    @Test public void designMaterialIsItsOwnLinkSection() {
        MainActivity m = start();
        Store.Item general = Store.Item.make();
        general.title = "Behance";
        general.url = "https://www.behance.net";
        m.store.links.add(general);
        m.store.saveLinkSection(false);

        m.store.designFolders.add(new Store.Folder("d1", "Mockups"));
        Store.Item d = Store.Item.make();
        d.title = "Freepik mockups";
        d.url = "https://www.freepik.com";
        d.folder = "d1";
        m.store.designLinks.add(d);
        m.store.saveLinkSection(true);

        Store again = new Store(m);
        assertEquals(1, again.links.size());          // general links untouched
        assertEquals(1, again.designLinks.size());    // design links separate
        assertEquals("Mockups", again.designFolders.get(0).name);
        assertEquals("d1", again.designLinks.get(0).folder);

        // search finds it, backup carries it
        SearchScreen s = new SearchScreen(m);
        assertTrue(s.matches(d, "freepik"));
        String backup = m.store.backup().toString();
        assertTrue(backup.contains("freepik"));
        assertTrue(backup.contains("Mockups"));

        // deleting a design folder keeps the link
        again.deleteLinkFolder(true, "d1");
        assertEquals(1, again.designLinks.size());
        assertEquals("", again.designLinks.get(0).folder);
    }

    @Test public void shareOpensTheShareSheet() {
        MainActivity m = start();
        m.shareText("Hello, this is my cover message.");
        Intent i = Shadows.shadowOf(m).getNextStartedActivity();
        assertNotNull(i);
        assertEquals(Intent.ACTION_CHOOSER, i.getAction());
    }

    @Test public void backupRoundTrip() throws Exception {
        MainActivity m = start();
        m.store.folders.add(new Store.Folder("fz", "Games"));
        Store.Item l = Store.Item.make();
        l.title = "itch.io";
        l.url = "https://itch.io";
        l.folder = "fz";
        m.store.links.add(l);
        m.store.saveLinks();
        Store.Item p = Store.Item.make();
        p.title = "A post";
        p.body = "Long body text";
        m.store.posts.add(p);
        m.store.savePosts();
        m.lock.create("pw1234", "");
        ArrayList<Store.Item> imp = new ArrayList<Store.Item>();
        Store.Item secret = Store.Item.make();
        secret.title = "Secret note";
        secret.notes = "hidden value";
        imp.add(secret);
        JSONObject io = new JSONObject();
        io.put("items", Store.itemsJson(imp));
        m.lock.save(io);

        JSONObject backup = m.store.backup();
        String json = backup.toString();
        assertTrue(json.contains("itch.io"));
        assertFalse("backup must not carry the plain secret", json.contains("hidden value"));

        // wipe and restore
        m.store.links.clear();
        m.store.posts.clear();
        m.store.saveLinks();
        m.store.savePosts();
        m.lock.wipe();
        assertFalse(m.lock.hasPassword());

        JSONObject fromFile = new JSONObject(json);
        assertTrue(m.store.restore(fromFile));
        assertEquals(1, m.store.links.size());
        assertEquals("https://itch.io", m.store.links.get(0).url);
        assertEquals(1, m.store.posts.size());

        m.lock = new Lock(m);
        assertTrue(m.lock.hasPassword());
        assertTrue(m.lock.unlock("pw1234"));
        assertTrue(m.lock.plain().toString().contains("hidden value"));
    }

    @Test public void searchFindsAcrossSections() {
        MainActivity m = start();
        Store.Item p = Store.Item.make();
        p.title = "Ramadan campaign";
        p.body = "Discount for the whole month";
        m.store.posts.add(p);
        Store.Item c = Store.Item.make();
        c.title = "Caption one";
        c.body = "ramadan kareem offer";
        m.store.captions.add(c);

        SearchScreen s = new SearchScreen(m);
        assertTrue(s.matches(p, "discount"));
        assertTrue(s.matches(c, "ramadan"));
        assertFalse(s.matches(p, "nothing-like-this"));

        // locked important data stays out of the search
        assertTrue(s.importantItems().isEmpty());
        m.lock.create("pw", "");
        ArrayList<Store.Item> list = new ArrayList<Store.Item>();
        Store.Item secret = Store.Item.make();
        secret.title = "Bank password";
        list.add(secret);
        JSONObject o = new JSONObject();
        try { o.put("items", Store.itemsJson(list)); } catch (Exception ignored) {}
        m.lock.save(o);
        m.lock.lock();
        assertTrue(s.importantItems().isEmpty());
    }

    @Test public void pcSectionIsPlainWritingAndInBackupAndSearch() {
        MainActivity m = start();
        Store.Item pc = Store.Item.make();
        pc.title = "My laptop";
        pc.body = "Ryzen 5 5600H\nGTX 1650\n16GB RAM\n512GB SSD";
        m.store.pc.add(pc);
        Store.Item game = Store.Item.make();
        game.title = "Elden Ring";
        game.body = "Size 60 GB, needs GTX 1060 minimum";
        m.store.games.add(game);
        m.store.foldersOf("games").add(new Store.Folder("g1", "Finished"));
        game.folder = "g1";
        m.store.savePc();

        Store again = new Store(m);
        assertEquals(1, again.pc.size());
        assertEquals(1, again.games.size());
        assertTrue(again.pc.get(0).body.contains("Ryzen"));
        assertEquals("Finished", again.foldersOf("games").get(0).name);
        assertEquals("g1", again.games.get(0).folder);

        // no pre-made fields: a fresh entry starts empty
        assertTrue(pc.fields.isEmpty());

        // it travels in the backup
        assertTrue(m.store.backup().toString().contains("Elden Ring"));
        // and the one search finds it
        SearchScreen s = new SearchScreen(m);
        assertTrue(s.matches(game, "gtx 1060"));
        assertTrue(s.matches(pc, "ryzen"));

        // delete works and is saved
        again.pc.remove(0);
        again.savePc();
        assertEquals(0, new Store(m).pc.size());
        assertEquals(1, new Store(m).games.size());
    }

    @Test public void medicinesArePlainUntilLockedThenEncrypted() throws Exception {
        MainActivity m = start();
        Store.Item med = Store.Item.make();
        med.title = "Panadol";
        med.body = "500 mg, twice a day after food";
        m.store.medicines.add(med);
        m.store.saveMedicines();
        assertFalse(m.medLocked());
        assertEquals(1, new Store(m).medicines.size());
        assertTrue(m.medItems().get(0).body.contains("500 mg"));

        // turn the lock on the way the settings row does
        assertTrue(m.lock.create("medpass1", ""));
        assertTrue(m.medLock.create("medpass1", ""));
        JSONObject o = new JSONObject();
        o.put("items", Store.itemsJson(new ArrayList<Store.Item>(m.store.medicines)));
        o.put("folders", Store.foldersJson(m.store.foldersOf("medicines")));
        m.medLock.save(o);
        m.store.medicines.clear();
        m.store.saveMedicines();
        m.prefs.edit().putBoolean("medLocked", true).apply();
        m.store.medLocked = true;
        m.medLock.lock();      // as if he left the app
        m.resetMed();

        // nothing readable on disk any more
        String plain = new String(java.nio.file.Files.readAllBytes(
                new File(m.getFilesDir(), "medicines.json").toPath()), "UTF-8");
        assertFalse(plain.contains("Panadol"));
        String locked = new String(java.nio.file.Files.readAllBytes(
                new File(m.getFilesDir(), "medicines-locked.json").toPath()), "UTF-8");
        assertFalse("medicine text leaked to disk", locked.contains("Panadol"));
        assertFalse(locked.contains("500 mg"));

        // the section is gated
        assertTrue(m.medItems().isEmpty());
        SearchScreen s = new SearchScreen(m);
        assertTrue(s.importantItems().isEmpty());
        assertTrue(m.medItems().isEmpty());

        // backup carries the encrypted blob, not the text
        String backup = m.store.backup().toString();
        assertTrue(backup.contains("medLocked"));
        assertFalse("backup must not carry medicine text", backup.contains("Panadol"));

        // unlock brings it back
        assertTrue(m.medLock.unlock("medpass1"));
        m.resetMed();
        assertEquals(1, m.medItems().size());
        assertTrue(m.medItems().get(0).title.equals("Panadol"));
    }

    @Test public void adultSectionIsAlwaysLockedAndEncrypted() throws Exception {
        MainActivity m = start();
        assertFalse("must not exist unlocked", m.adultReady());
        assertTrue(m.adultItems().isEmpty());

        assertTrue(m.lock.create("adultpass", ""));
        assertTrue(m.adultLock.create("adultpass", ""));
        Store.Item link = Store.Item.make();
        link.kind = "link";
        link.title = "Private link";
        link.url = "https://example.invalid/secret";
        Store.Item note = Store.Item.make();
        note.kind = "note";
        note.title = "Private note";
        note.body = "a very private thought";
        ArrayList<Store.Item> list = new ArrayList<Store.Item>();
        list.add(link);
        list.add(note);
        JSONObject o = new JSONObject();
        o.put("items", Store.itemsJson(list));
        o.put("folders", Store.foldersJson(new ArrayList<Store.Folder>()));
        m.adultLock.save(o);
        m.adultLock.lock();     // as if he left the app
        m.resetAdult();

        assertTrue("locked section must show nothing", m.adultItems().isEmpty());

        String raw = new String(java.nio.file.Files.readAllBytes(
                new File(m.getFilesDir(), "adult-locked.json").toPath()), "UTF-8");
        assertFalse("link leaked to disk", raw.contains("example.invalid"));
        assertFalse("note leaked to disk", raw.contains("very private thought"));

        String backup = m.store.backup().toString();
        assertTrue(backup.contains("adult"));
        assertFalse("backup must carry only ciphertext", backup.contains("very private thought"));

        assertTrue(m.adultLock.unlock("adultpass"));
        m.resetAdult();
        assertEquals(2, m.adultItems().size());
        assertEquals("link", m.adultItems().get(0).kind);
        assertEquals("note", m.adultItems().get(1).kind);
        assertEquals("https://example.invalid/secret", m.adultItems().get(0).url);
        assertTrue(m.adultItems().get(1).body.contains("very private"));

        // both kinds render in the section
        View v = new AdultScreen(m).build();
        v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1080, 2400);
        ArrayList<String> texts = new ArrayList<String>();
        collectTexts(v, texts);
        String all = texts.toString();
        assertTrue(all.contains("Private link"));
        assertTrue(all.contains("Private note"));
    }

    @Test public void musicSectionSavesSearchesAndBacksUp() throws Exception {
        MainActivity m = start();
        Store.Item t = Store.Item.make();
        t.title = "Oud mix";
        t.body = "Old Cairo oud, 40 minutes, for editing sessions";
        m.store.music.add(t);
        m.store.foldersOf("music").add(new Store.Folder("m1", "Mixes"));
        t.folder = "m1";
        m.store.saveMusic();

        Store again = new Store(m);
        assertEquals(1, again.music.size());
        assertTrue(again.music.get(0).body.toLowerCase().contains("oud"));
        assertEquals("Mixes", again.foldersOf("music").get(0).name);

        assertTrue(new SearchScreen(m).matches(t, "oud"));
        String backup = m.store.backup().toString();
        assertTrue(backup.contains("Oud mix"));
        assertTrue(backup.contains("Mixes"));

        View v = new TextsScreen(m, TextsScreen.MUSIC).build();
        v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1080, 2400);
        ArrayList<String> texts = new ArrayList<String>();
        collectTexts(v, texts);
        assertTrue(texts.toString().contains("Oud mix"));
    }

    @Test public void adultCardIsHiddenUntilThreeTapsInTheAboutCard() throws Exception {
        MainActivity m = start();
        assertFalse("18+ must start hidden", m.adultVisible());
        View home = new HomeScreen(m).build();
        home.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        home.layout(0, 0, 1080, 2400);
        ArrayList<String> t0 = new ArrayList<String>();
        collectTexts(home, t0);
        assertFalse("home must not show 18+ by default", t0.contains("18+"));

        // the About card carries an invisible tap target with no text and no background
        m.about();
        View overlay = m.overlay;
        assertNotNull(overlay);
        ArrayList<View> all = new ArrayList<View>();
        walk(overlay, all);
        View hotspot = null;
        for (View v : all) {
            if (v.getClass() == View.class && v.isClickable()
                    && (v.getBackground() == null || v.getBackground().getAlpha() == 0)) {
                if (v.getWidth() > 0 || v.getLayoutParams() instanceof LinearLayout.LayoutParams) hotspot = v;
            }
        }
        assertNotNull("no invisible tap target in the About card", hotspot);
        ArrayList<String> at = new ArrayList<String>();
        collectTexts(overlay, at);
        assertTrue(at.toString().contains("Designed by Mohamed Ibrahim"));

        // two taps change nothing
        m.adultTap();
        m.adultTap();
        assertFalse(m.adultVisible());
        // the third reveals it
        m.adultTap();
        assertTrue("three taps reveal 18+", m.adultVisible());
        View home2 = new HomeScreen(m).build();
        home2.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        home2.layout(0, 0, 1080, 2400);
        ArrayList<String> t1 = new ArrayList<String>();
        collectTexts(home2, t1);
        assertTrue("revealed home shows the 18+ card", t1.contains("18+"));

        // three more hide it again
        m.adultTap(); m.adultTap(); m.adultTap();
        assertFalse("three more taps hide it", m.adultVisible());
        View home3 = new HomeScreen(m).build();
        home3.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        home3.layout(0, 0, 1080, 2400);
        ArrayList<String> t2 = new ArrayList<String>();
        collectTexts(home3, t2);
        assertFalse(t2.contains("18+"));

        // and it is still password-locked when it is shown
        m.adultTap(); m.adultTap(); m.adultTap();
        View adult = new AdultScreen(m).build();
        adult.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        adult.layout(0, 0, 1080, 2400);
        ArrayList<String> ta = new ArrayList<String>();
        collectTexts(adult, ta);
        assertTrue(ta.toString().contains("password"));
    }


    static void tapKey(View pad, String label) {
        ArrayList<View> all = new ArrayList<View>();
        walk(pad, all);
        for (View v : all) {
            if (v instanceof android.widget.TextView) {
                CharSequence t = ((android.widget.TextView) v).getText();
                if (t != null && t.toString().equals(label)) { v.performClick(); return; }
            }
        }
        fail("no key " + label);
    }

    static void tapBackspace(View pad) {
        ArrayList<View> all = new ArrayList<View>();
        walk(pad, all);
        for (View v : all) {
            if (v instanceof Pad.FrameHolder) { v.performClick(); return; }
        }
        fail("no backspace key");
    }

    static Pad findPad(View root) {
        ArrayList<View> all = new ArrayList<View>();
        walk(root, all);
        for (View v : all) if (v instanceof Pad) return (Pad) v;
        return null;
    }

    static ArrayList<android.widget.EditText> findFields(View root) {
        ArrayList<View> all = new ArrayList<View>();
        walk(root, all);
        ArrayList<android.widget.EditText> out = new ArrayList<android.widget.EditText>();
        for (View v : all) if (v instanceof android.widget.EditText) out.add((android.widget.EditText) v);
        return out;
    }

    @Test public void theNumberPadReplacesThePhoneKeyboard() throws Exception {
        MainActivity m = start();
        android.widget.EditText f = UI.input(m, "Password", false, true);
        android.widget.EditText g = UI.input(m, "Repeat password", false, true);
        Pad pad = Pad.forPassword(m, f, g);

        // the phone keyboard never comes up on these fields
        assertFalse("the password field must not take the phone keyboard", f.isFocusable());
        assertFalse(f.getShowSoftInputOnFocus());
        assertFalse(g.isFocusable());

        tapKey(pad, "1"); tapKey(pad, "2"); tapKey(pad, "3"); tapKey(pad, "4");
        assertEquals("1234", f.getText().toString());
        assertEquals("", g.getText().toString());

        // tapping the other field sends the next digits there
        g.performClick();
        tapKey(pad, "9"); tapKey(pad, "8");
        assertEquals("98", g.getText().toString());
        assertEquals("1234", f.getText().toString());

        tapBackspace(pad);
        assertEquals("9", g.getText().toString());
        tapBackspace(pad);
        assertEquals("", g.getText().toString());
    }

    @Test public void everyLockScreenAsksWithThePad() throws Exception {
        MainActivity m = start();

        // Important data: set the password from the pad
        View setup = new ImportantScreen(m).build();
        setup.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        setup.layout(0, 0, 1080, 2400);
        Pad setupPad = findPad(setup);
        assertNotNull("the setup screen has no pad", setupPad);
        ArrayList<android.widget.EditText> sf = findFields(setup);
        assertTrue(sf.size() >= 2);
        tapKey(setupPad, "1"); tapKey(setupPad, "2"); tapKey(setupPad, "3"); tapKey(setupPad, "4");
        assertEquals("1234", sf.get(0).getText().toString());
        sf.get(1).performClick();
        tapKey(setupPad, "1"); tapKey(setupPad, "2"); tapKey(setupPad, "3"); tapKey(setupPad, "4");
        assertEquals("1234", sf.get(1).getText().toString());
        clickText(setup, "Save password");
        assertTrue("the pad did not set the password", m.lock.hasPassword());
        assertTrue(m.lock.unlock("1234"));
        m.lock.lock();

        // the Important data lock screen has one too
        View lockView = new ImportantScreen(m).build();
        assertNotNull("the lock screen has no pad", findPad(lockView));

        // the 18+ lock screen
        m.adultLock.create("1234", "");
        m.adultLock.lock();
        View adult = new AdultScreen(m).build();
        assertNotNull("the 18+ lock screen has no pad", findPad(adult));

        // the medicines lock screen
        m.medLock.create("1234", "");
        m.medLock.lock();
        m.prefs.edit().putBoolean("medLocked", true).apply();
        m.resetMed();
        View med = new TextsScreen(m, TextsScreen.MEDICINES).build();
        assertNotNull("the medicines lock screen has no pad", findPad(med));

        // and the two dialogs
        m.unlockMed();
        assertNotNull("the medicines dialog has no pad", findPad(m.overlay));
        m.closeOverlayNow();
        m.unlockAdult(null);
        assertNotNull("the 18+ dialog has no pad", findPad(m.overlay));
        m.closeOverlayNow();
    }


    @Test
    @Config(sdk = 33, qualifiers = "w393dp-h873dp-440dpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void everyPadKeyIsTheSameSizeAndInsideTheScreen() throws Exception {
        MainActivity m = start();
        m.lock.create("1234", "");
        m.lock.lock();
        View lock = new ImportantScreen(m).build();

        int w = m.getResources().getDisplayMetrics().widthPixels;
        int h = m.getResources().getDisplayMetrics().heightPixels;
        lock.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        lock.layout(0, 0, w, h);

        Pad pad = findPad(lock);
        assertNotNull(pad);
        int[] loc = new int[2];
        pad.getLocationInWindow(loc);

        int keyW = -1, keyH = -1;
        int checked = 0;
        int[] colX = new int[3];
        for (int r = 0; r < pad.getChildCount(); r++) {
            View child = pad.getChildAt(r);
            if (!(child instanceof LinearLayout)) continue;
            LinearLayout row = (LinearLayout) child;
            int col = 0;
            for (int i = 0; i < row.getChildCount(); i++) {
                if (i % 2 == 1) continue;             // the gap between keys
                View k = row.getChildAt(i);
                if (keyW < 0) { keyW = k.getWidth(); keyH = k.getHeight(); }
                assertEquals("a key is a different width", keyW, k.getWidth());
                assertEquals("a key is a different height", keyH, k.getHeight());
                int[] kl = new int[2];
                k.getLocationInWindow(kl);
                if (col < 3) colX[col] = kl[0];
                assertTrue("a key runs past the left edge", kl[0] >= 0);
                assertTrue("a key runs past the right edge", kl[0] + k.getWidth() <= w);
                // the press ripple must be bounded to the key, or it paints a big circle over its neighbours
                android.graphics.drawable.Drawable bg = k.getBackground();
                assertTrue("a key has no ripple", bg instanceof android.graphics.drawable.RippleDrawable);
                try {
                    java.lang.reflect.Field mf = android.graphics.drawable.RippleDrawable.class.getDeclaredField("mMask");
                    mf.setAccessible(true);
                    assertNotNull("a key's ripple is unbounded", mf.get(bg));
                } catch (NoSuchFieldException e) {
                    // field renamed in another platform version; the size checks above still hold
                }
                col++;
                checked++;
            }
            // the three keys of a row line up with the rows above
            int c = 0;
            for (int i = 0; i < row.getChildCount(); i++) {
                if (i % 2 == 1) continue;
                View k = row.getChildAt(i);
                int[] kl = new int[2];
                k.getLocationInWindow(kl);
                if (r > 0) assertEquals("column " + c + " is not aligned", colX[c], kl[0]);
                c++;
            }
        }
        assertEquals("the pad must hold twelve keys", 12, checked);
        assertTrue("the pad is wider than the screen", pad.getWidth() <= w);
    }


    /** The card (clickable ancestor) that holds the given text. */
    static View cardWith(View root, String text) {
        ArrayList<View> all = new ArrayList<View>();
        walk(root, all);
        for (View v : all) {
            if (v instanceof android.widget.TextView) {
                CharSequence t = ((android.widget.TextView) v).getText();
                if (t != null && t.toString().contains(text)) {
                    View p = v;
                    while (p != null) {
                        if (p.isClickable()) return p;
                        if (!(p.getParent() instanceof View)) break;
                        p = (View) p.getParent();
                    }
                }
            }
        }
        return null;
    }

    static String overlayText(MainActivity m) {
        if (!m.overlayOpen()) return "";
        ArrayList<String> out = new ArrayList<String>();
        collectTexts(m.overlay, out);
        return out.toString();
    }

    @Test public void aNoteIn18PlusOpensTheNoteEditorAndALinkOpensTheLink() throws Exception {
        MainActivity m = start();
        m.lock.create("1234", "");
        m.adultLock.create("1234", "");

        Store.Item link = Store.Item.make();
        link.kind = "link";
        link.title = "vt.tiktok.com";
        link.url = "https://vt.tiktok.com/ZSSyHoRU3/";
        Store.Item note = Store.Item.make();
        note.kind = "note";
        note.title = "Note for Huda";
        note.body = "A long private note he wrote himself";
        m.adultItems().add(link);
        m.adultItems().add(note);
        m.saveAdult();
        m.resetAdult();

        View screen = new AdultScreen(m).build();
        screen.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
        screen.layout(0, 0, 1080, 2400);

        // the note card opens the note editor, with its text in it and no URL field
        View noteCard = cardWith(screen, "Note for Huda");
        assertNotNull("no card for the note", noteCard);
        noteCard.performClick();
        String t = overlayText(m);
        assertTrue("the note opened the wrong editor: " + t, t.contains("Edit note"));
        assertFalse("the note opened the link sheet: " + t, t.contains("Edit link"));
        ArrayList<android.widget.EditText> fields = findFields(m.overlay);
        boolean carriesBody = false, hasUrlField = false;
        for (android.widget.EditText f : fields) {
            if (f.getText().toString().contains("long private note")) carriesBody = true;
            CharSequence hint = f.getHint();
            if (hint != null && hint.toString().contains("https://")) hasUrlField = true;
        }
        assertTrue("the note editor did not carry the note's text", carriesBody);
        assertFalse("the note opened a sheet with a URL field", hasUrlField);
        m.closeOverlayNow();

        // the link card still opens the browser and no editor
        View linkCard = cardWith(screen, "vt.tiktok.com");
        assertNotNull("no card for the link", linkCard);
        linkCard.performClick();
        android.content.Intent next = org.robolectric.Shadows.shadowOf(m).getNextStartedActivity();
        assertNotNull("the link did not open the browser", next);
        assertTrue(next.getDataString().contains("tiktok"));
        assertFalse("the link opened an editor", m.overlayOpen());

        // editing the note keeps it a note and leaves the link alone
        noteCard.performClick();
        clickText(m.overlay, "Save");
        assertEquals(2, m.adultItems().size());
        for (Store.Item it : m.adultItems()) {
            if (it.title.equals("Note for Huda")) {
                assertEquals("note", it.kind);
                assertTrue(it.body.contains("long private note"));
            }
        }
    }


    @Test public void bulkPasteReadsTheListAndTitlesFromTheDomain() {
        ArrayList<String> got = Bulk.parse("https://a.example.com/x\n"
                + "b.example.com/y\n"
                + "\n"
                + "   https://a.example.com/x   \n"
                + "this is not a link\n"
                + "www.c.example.com\n"
                + "See this https://d.example.com/page, thanks\n");
        assertEquals(4, got.size());
        assertEquals("https://a.example.com/x", got.get(0));
        assertEquals("https://b.example.com/y", got.get(1));
        assertEquals("https://www.c.example.com", got.get(2));
        assertEquals("https://d.example.com/page", got.get(3));
        assertEquals("a.example.com", Bulk.domain("https://a.example.com/x"));
        assertEquals("c.example.com", Bulk.domain("https://www.c.example.com"));
        assertEquals("vt.tiktok.com", Bulk.domain("https://vt.tiktok.com/ZSSyHoRU3/"));
        assertEquals(0, Bulk.parse("").size());
        assertEquals(0, Bulk.parse(null).size());
    }

    @Test public void bulkSavesEachLinkAsItsOwnEntryInTheChosenSection() {
        MainActivity m = start();
        Store.Folder f = new Store.Folder("f1", "Videos");
        m.store.folders.add(f);

        Bulk b = new Bulk(m);
        b.setBatch(Bulk.LINKS, "f1", Bulk.parse("https://a.example.com/1\nhttps://www.b.example.com/2\nhttps://c.example.com/3\n"));
        assertEquals(3, b.saveNow());
        assertEquals(3, m.store.links.size());
        assertEquals("a.example.com", m.store.links.get(0).title);
        assertEquals("b.example.com", m.store.links.get(1).title);
        assertEquals("https://c.example.com/3", m.store.links.get(2).url);
        assertEquals("link", m.store.links.get(0).kind);
        assertEquals("f1", m.store.links.get(0).folder);

        // it is on disk, not only in memory
        Store again = new Store(m);
        assertEquals(3, again.links.size());
        assertEquals("c.example.com", again.links.get(2).title);

        // a writing section keeps the link as a note
        Bulk b2 = new Bulk(m);
        b2.setBatch(Bulk.MUSIC, "", Bulk.parse("https://song.example.com/x"));
        assertEquals(1, b2.saveNow());
        assertEquals(1, m.store.music.size());
        assertEquals("song.example.com", m.store.music.get(0).title);
        assertEquals("https://song.example.com/x", m.store.music.get(0).body);
        assertEquals("note", m.store.music.get(0).kind);
    }

    @Test public void bulkAsksForTheLockBeforeItWritesIntoALockedSection() {
        MainActivity m = start();
        m.lock.create("1234", "");
        m.adultLock.create("1234", "");
        m.adultLock.lock();

        Bulk b = new Bulk(m);
        b.setBatch(Bulk.ADULT, "", Bulk.parse("https://x.example.com/1\nhttps://y.example.com/2"));
        assertEquals("a locked section must not be written to", 0, b.saveNow());
        assertEquals(0, m.adultItems().size());

        assertTrue(m.adultLock.unlock("1234"));
        m.resetAdult();
        assertEquals(2, b.saveNow());
        assertEquals(2, m.adultItems().size());
        assertEquals("link", m.adultItems().get(0).kind);
        assertEquals("x.example.com", m.adultItems().get(0).title);
        assertEquals("y.example.com", m.adultItems().get(1).title);

        // important data takes each link as an entry with a Link field
        assertTrue(m.lock.isUnlocked());
        Bulk b3 = new Bulk(m);
        b3.setBatch(Bulk.IMPORTANT, "", Bulk.parse("https://keep.example.com/z"));
        assertEquals(1, b3.saveNow());
        ArrayList<Store.Item> imp = m.importantItems();
        assertEquals(1, imp.size());
        assertEquals("keep.example.com", imp.get(0).title);
        assertEquals("Link", imp.get(0).fields.get(0).label);
        assertEquals("https://keep.example.com/z", imp.get(0).fields.get(0).value);
    }

    @Test public void bulkFlowPastesPicksASectionAndSaves() throws Exception {
        MainActivity m = start();
        new Bulk(m).start();
        assertTrue(m.overlayOpen());
        ArrayList<android.widget.EditText> fields = findFields(m.overlay);
        assertFalse(fields.isEmpty());
        fields.get(0).setText("https://one.example.com/a\nhttps://two.example.com/b\nhttps://three.example.com/c");
        assertTrue(overlayText(m).contains("3 links ready"));
        clickText(m.overlay, "Next");
        assertTrue("the section list did not open", overlayText(m).contains("Job messages"));
        assertTrue(overlayText(m).contains("Medicines & treatment"));
        View row = cardWith(m.overlay, "Links");
        assertNotNull(row);
        row.performClick();
        assertEquals(3, m.store.links.size());
        assertFalse("the sheet should close after saving", m.overlayOpen());
    }

    @Test public void everySectionRendersWithContent() throws Exception {
        MainActivity m = start();
        m.store.posts.add(Store.Item.make());
        m.store.captions.add(Store.Item.make());
        m.store.covers.add(Store.Item.make());
        m.store.pc.add(Store.Item.make());
        View[] screens = new View[]{
                new HomeScreen(m).build(),
                new LinksScreen(m).build(),
                new ImportantScreen(m).build(),
                new TextsScreen(m, TextsScreen.POSTS).build(),
                new TextsScreen(m, TextsScreen.CAPTIONS).build(),
                new TextsScreen(m, TextsScreen.COVERS).build(),
                new TextsScreen(m, TextsScreen.PC).build(),
                new TextsScreen(m, TextsScreen.GAMES).build(),
                new TextsScreen(m, TextsScreen.MEDICINES).build(),
                new AdultScreen(m).build(),
                new TextsScreen(m, TextsScreen.MUSIC).build(),
                new SearchScreen(m).build()
        };
        for (View v : screens) {
            v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, 1080, 2400);
            assertTrue(v.getWidth() > 0);
        }
    }
}
