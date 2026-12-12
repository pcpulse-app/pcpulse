package com.mdibrahim.mnotes;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.UUID;

/** All the data, in plain JSON files inside the app's private storage. Nothing leaves the phone. */
public class Store {

    public static class Field {
        public String label = "", value = "";
        public Field() {}
        public Field(String l, String v) { label = l; value = v; }
    }

    public static class Item {
        public String id = "";
        public String title = "";
        public String url = "";
        public String folder = "";
        public String kind = "";   // "link", "note", or "" for the plain writing sections
        public String body = "";
        public String notes = "";
        public long updated = 0;
        public ArrayList<Field> fields = new ArrayList<Field>();

        public static Item make() {
            Item i = new Item();
            i.id = UUID.randomUUID().toString();
            i.updated = System.currentTimeMillis();
            return i;
        }
    }

    public static class Folder {
        public String id = "";
        public String name = "";
        public Folder() {}
        public Folder(String i, String n) { id = i; name = n; }
    }

    public final ArrayList<Folder> folders = new ArrayList<Folder>();
    public final ArrayList<Item> links = new ArrayList<Item>();
    public final ArrayList<Folder> designFolders = new ArrayList<Folder>();
    public final ArrayList<Item> designLinks = new ArrayList<Item>();
    public final ArrayList<Item> posts = new ArrayList<Item>();
    public final ArrayList<Item> captions = new ArrayList<Item>();
    public final ArrayList<Item> covers = new ArrayList<Item>();
    public final ArrayList<Item> pc = new ArrayList<Item>();
    public final ArrayList<Item> games = new ArrayList<Item>();
    public final ArrayList<Item> medicines = new ArrayList<Item>();
    public final ArrayList<Item> music = new ArrayList<Item>();
    public final java.util.HashMap<String, ArrayList<Folder>> textFolders = new java.util.HashMap<String, ArrayList<Folder>>();

    public boolean medLocked = false;   // set by MainActivity: medicines only exist encrypted

    private final Context ctx;

    public Store(Context c) {
        ctx = c.getApplicationContext();
        load();
    }

    public File file(String name) { return new File(ctx.getFilesDir(), name); }

    // ---------- io ----------
    public static JSONObject readJson(File f) {
        if (!f.exists()) return null;
        try {
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int r;
            while ((r = in.read(b)) != -1) bos.write(b, 0, r);
            in.close();
            return new JSONObject(bos.toString("UTF-8"));
        } catch (Exception e) {
            return null;
        }
    }

    public static void writeJson(File f, JSONObject o) {
        try {
            FileOutputStream out = new FileOutputStream(f);
            out.write(o.toString().getBytes("UTF-8"));
            out.close();
        } catch (Exception ignored) {}
    }

    // ---------- model <-> json ----------
    public static JSONObject itemJson(Item it) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", it.id);
            o.put("title", it.title);
            o.put("url", it.url);
            o.put("folder", it.folder);
            o.put("kind", it.kind);
            o.put("body", it.body);
            o.put("notes", it.notes);
            o.put("updated", it.updated);
            JSONArray fs = new JSONArray();
            for (Field f : it.fields) {
                JSONObject fo = new JSONObject();
                fo.put("label", f.label);
                fo.put("value", f.value);
                fs.put(fo);
            }
            o.put("fields", fs);
        } catch (Exception ignored) {}
        return o;
    }

    public static Item itemFrom(JSONObject o) {
        Item it = new Item();
        it.id = o.optString("id", UUID.randomUUID().toString());
        it.title = o.optString("title", "");
        it.url = o.optString("url", "");
        it.folder = o.optString("folder", "");
        it.kind = o.optString("kind", "");
        it.body = o.optString("body", "");
        it.notes = o.optString("notes", "");
        it.updated = o.optLong("updated", 0);
        JSONArray fs = o.optJSONArray("fields");
        if (fs != null) for (int i = 0; i < fs.length(); i++) {
            JSONObject fo = fs.optJSONObject(i);
            if (fo == null) continue;
            it.fields.add(new Field(fo.optString("label", ""), fo.optString("value", "")));
        }
        return it;
    }

    public static JSONArray itemsJson(ArrayList<Item> list) {
        JSONArray a = new JSONArray();
        for (Item i : list) a.put(itemJson(i));
        return a;
    }

    public static ArrayList<Item> itemsFrom(JSONArray a) {
        ArrayList<Item> out = new ArrayList<Item>();
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(itemFrom(o));
        }
        return out;
    }

    // ---------- load / save ----------
    public void load() {
        folders.clear();
        links.clear();
        designFolders.clear();
        designLinks.clear();
        posts.clear();
        captions.clear();
        covers.clear();
        pc.clear();
        games.clear();
        medicines.clear();
        music.clear();
        textFolders.clear();
        JSONObject l = readJson(file("links.json"));
        if (l != null) {
            JSONArray fa = l.optJSONArray("folders");
            if (fa != null) for (int i = 0; i < fa.length(); i++) {
                JSONObject o = fa.optJSONObject(i);
                if (o != null) folders.add(new Folder(o.optString("id"), o.optString("name")));
            }
            links.addAll(itemsFrom(l.optJSONArray("items")));
        }
        JSONObject dl = readJson(file("design.json"));
        if (dl != null) {
            designFolders.addAll(foldersFrom(dl.optJSONArray("folders")));
            designLinks.addAll(itemsFrom(dl.optJSONArray("items")));
        }
        JSONObject p = readJson(file("posts.json"));
        if (p != null) posts.addAll(itemsFrom(p.optJSONArray("items")));
        JSONObject c = readJson(file("captions.json"));
        if (c != null) captions.addAll(itemsFrom(c.optJSONArray("items")));
        JSONObject v = readJson(file("covers.json"));
        if (v != null) covers.addAll(itemsFrom(v.optJSONArray("items")));
        JSONObject pcj = readJson(file("pc.json"));
        if (pcj != null) {
            pc.addAll(itemsFrom(pcj.optJSONArray("items")));
            games.addAll(itemsFrom(pcj.optJSONArray("games")));
            textFolders.put("pc", foldersFrom(pcj.optJSONArray("folders")));
            textFolders.put("games", foldersFrom(pcj.optJSONArray("gameFolders")));
        }
        JSONObject med = readJson(file("medicines.json"));
        if (med != null) {
            medicines.addAll(itemsFrom(med.optJSONArray("items")));
            textFolders.put("medicines", foldersFrom(med.optJSONArray("folders")));
        }
        JSONObject mus = readJson(file("music.json"));
        if (mus != null) {
            music.addAll(itemsFrom(mus.optJSONArray("items")));
            textFolders.put("music", foldersFrom(mus.optJSONArray("folders")));
        }
        for (String k : new String[]{"posts", "captions", "covers"}) {
            JSONObject o = readJson(file(k + ".json"));
            textFolders.put(k, foldersFrom(o == null ? null : o.optJSONArray("folders")));
        }
    }

    public ArrayList<Folder> linkFolders(boolean design) { return design ? designFolders : folders; }

    public ArrayList<Item> linkItems(boolean design) { return design ? designLinks : links; }

    public void saveLinkSection(boolean design) {
        if (!design) { saveLinks(); return; }
        JSONObject o = new JSONObject();
        try {
            o.put("folders", foldersJson(designFolders));
            o.put("items", itemsJson(designLinks));
        } catch (Exception ignored) {}
        writeJson(file("design.json"), o);
    }

    public String linkFolderName(boolean design, String id) {
        for (Folder f : linkFolders(design)) if (f.id.equals(id)) return f.name;
        return "";
    }

    public void deleteLinkFolder(boolean design, String id) {
        ArrayList<Folder> fs = linkFolders(design);
        for (int i = fs.size() - 1; i >= 0; i--) if (fs.get(i).id.equals(id)) fs.remove(i);
        for (Item it : linkItems(design)) if (it.folder.equals(id)) it.folder = "";
        saveLinkSection(design);
    }

    public void saveLinks() {
        JSONObject o = new JSONObject();
        try {
            JSONArray fa = new JSONArray();
            for (Folder f : folders) {
                JSONObject fo = new JSONObject();
                fo.put("id", f.id);
                fo.put("name", f.name);
                fa.put(fo);
            }
            o.put("folders", fa);
            o.put("items", itemsJson(links));
        } catch (Exception ignored) {}
        writeJson(file("links.json"), o);
    }

    public static ArrayList<Folder> foldersFrom(JSONArray fa) {
        ArrayList<Folder> out = new ArrayList<Folder>();
        if (fa == null) return out;
        for (int i = 0; i < fa.length(); i++) {
            JSONObject o = fa.optJSONObject(i);
            if (o != null) out.add(new Folder(o.optString("id"), o.optString("name")));
        }
        return out;
    }

    public static JSONArray foldersJson(ArrayList<Folder> list) {
        JSONArray fa = new JSONArray();
        for (Folder f : list) {
            JSONObject fo = new JSONObject();
            try {
                fo.put("id", f.id);
                fo.put("name", f.name);
            } catch (Exception ignored) {}
            fa.put(fo);
        }
        return fa;
    }

    public ArrayList<Folder> foldersOf(String key) {
        ArrayList<Folder> f = textFolders.get(key);
        if (f == null) {
            f = new ArrayList<Folder>();
            textFolders.put(key, f);
        }
        return f;
    }

    public void saveText(String key, ArrayList<Item> list) {
        JSONObject o = new JSONObject();
        try {
            o.put("items", itemsJson(list));
            o.put("folders", foldersJson(foldersOf(key)));
        } catch (Exception ignored) {}
        writeJson(file(key + ".json"), o);
    }

    public String folderName(String key, String id) {
        for (Folder f : foldersOf(key)) if (f.id.equals(id)) return f.name;
        return "";
    }

    public void deleteTextFolder(String key, String id) {
        ArrayList<Folder> fs = foldersOf(key);
        for (int i = fs.size() - 1; i >= 0; i--) if (fs.get(i).id.equals(id)) fs.remove(i);
        ArrayList<Item> items = key.equals("pc") ? pc : key.equals("games") ? games
                : key.equals("posts") ? posts : key.equals("captions") ? captions : covers;
        for (Item it : items) if (it.folder.equals(id)) it.folder = "";
        saveText(key, items);
    }

    public void savePosts() { saveText("posts", posts); }
    public void saveCaptions() { saveText("captions", captions); }
    public void saveCovers() { saveText("covers", covers); }

    public void saveMedicines() { saveText("medicines", medicines); }

    public void saveMusic() { saveText("music", music); }

    public void savePc() {
        JSONObject o = new JSONObject();
        try {
            o.put("items", itemsJson(pc));
            o.put("games", itemsJson(games));
            o.put("folders", foldersJson(foldersOf("pc")));
            o.put("gameFolders", foldersJson(foldersOf("games")));
        } catch (Exception ignored) {}
        writeJson(file("pc.json"), o);
    }

    public Folder folderById(String id) {
        for (Folder f : folders) if (f.id.equals(id)) return f;
        return null;
    }

    public String folderName(String id) {
        Folder f = folderById(id);
        return f == null ? "" : f.name;
    }

    public void deleteFolder(String id) {
        for (int i = folders.size() - 1; i >= 0; i--) if (folders.get(i).id.equals(id)) folders.remove(i);
        for (Item it : links) if (it.folder.equals(id)) it.folder = "";
        saveLinks();
    }

    // ---------- backup ----------
    public JSONObject backup() {
        JSONObject o = new JSONObject();
        try {
            o.put("app", "M Notes");
            o.put("format", 1);
            o.put("exported", System.currentTimeMillis());
            JSONObject l = new JSONObject();
            JSONArray fa = new JSONArray();
            for (Folder f : folders) {
                JSONObject fo = new JSONObject();
                fo.put("id", f.id);
                fo.put("name", f.name);
                fa.put(fo);
            }
            l.put("folders", fa);
            l.put("items", itemsJson(links));
            o.put("links", l);
            JSONObject d = new JSONObject();
            d.put("folders", foldersJson(designFolders));
            d.put("items", itemsJson(designLinks));
            o.put("design", d);
            JSONObject p = new JSONObject(); p.put("items", itemsJson(posts)); p.put("folders", foldersJson(foldersOf("posts"))); o.put("posts", p);
            JSONObject mu = new JSONObject(); mu.put("items", itemsJson(music)); mu.put("folders", foldersJson(foldersOf("music"))); o.put("music", mu);
            JSONObject c = new JSONObject(); c.put("items", itemsJson(captions)); c.put("folders", foldersJson(foldersOf("captions"))); o.put("captions", c);
            JSONObject v = new JSONObject(); v.put("items", itemsJson(covers)); v.put("folders", foldersJson(foldersOf("covers"))); o.put("covers", v);
            JSONObject pcj = new JSONObject();
            pcj.put("items", itemsJson(pc));
            pcj.put("games", itemsJson(games));
            pcj.put("folders", foldersJson(foldersOf("pc")));
            pcj.put("gameFolders", foldersJson(foldersOf("games")));
            o.put("pc", pcj);
            if (medLocked) {
                o.put("medLocked", true);
                JSONObject ml = readJson(file("medicines-locked.json"));
                if (ml != null) o.put("medicinesLocked", ml);
            } else {
                JSONObject m = new JSONObject();
                m.put("items", itemsJson(medicines));
                m.put("folders", foldersJson(foldersOf("medicines")));
                o.put("medicines", m);
            }
            JSONObject adult = readJson(file("adult-locked.json"));
            if (adult != null) o.put("adult", adult);
            JSONObject imp = readJson(file("important.json"));
            if (imp != null) o.put("important", imp);
            JSONObject fp = readJson(file("fp.json"));
            if (fp != null) o.put("fingerprint", fp);
        } catch (Exception ignored) {}
        return o;
    }

    public boolean restore(JSONObject o) {
        try {
            if (!"M Notes".equals(o.optString("app"))) return false;
            writeJson(file("links.json"), o.optJSONObject("links") != null ? o.optJSONObject("links") : new JSONObject());
            JSONObject d = o.optJSONObject("design");
            writeJson(file("design.json"), d != null ? d : new JSONObject());
            JSONObject p = o.optJSONObject("posts");
            writeJson(file("posts.json"), p != null ? p : new JSONObject());
            JSONObject mu = o.optJSONObject("music");
            writeJson(file("music.json"), mu != null ? mu : new JSONObject());
            JSONObject c = o.optJSONObject("captions");
            writeJson(file("captions.json"), c != null ? c : new JSONObject());
            JSONObject v = o.optJSONObject("covers");
            writeJson(file("covers.json"), v != null ? v : new JSONObject());
            JSONObject pcj = o.optJSONObject("pc");
            if (pcj != null) writeJson(file("pc.json"), pcj);
            JSONObject m = o.optJSONObject("medicines");
            writeJson(file("medicines.json"), m != null ? m : new JSONObject());
            JSONObject ml = o.optJSONObject("medicinesLocked");
            if (ml != null) writeJson(file("medicines-locked.json"), ml);
            JSONObject adult = o.optJSONObject("adult");
            if (adult != null) writeJson(file("adult-locked.json"), adult);
            medLocked = o.optBoolean("medLocked", false);
            JSONObject imp = o.optJSONObject("important");
            if (imp != null) writeJson(file("important.json"), imp);
            JSONObject fp = o.optJSONObject("fingerprint");
            if (fp != null) writeJson(file("fp.json"), fp);
            load();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
