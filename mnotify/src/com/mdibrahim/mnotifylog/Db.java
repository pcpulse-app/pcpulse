package com.mdibrahim.mnotifylog;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Db extends SQLiteOpenHelper {
    static class Note { long id; String pkg, app, title, text; long ts; }
    static class AppCount { String pkg, app; int n; }

    static volatile Runnable listener;
    static Db inst;

    static synchronized Db get(Context c) {
        if (inst == null) inst = new Db(c.getApplicationContext());
        return inst;
    }

    Db(Context c) { super(c, "notes.db", null, 1); }

    @Override public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE n(_id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT, app TEXT, title TEXT, text TEXT, ts INTEGER)");
        d.execSQL("CREATE INDEX n_ts ON n(ts)");
    }
    @Override public void onUpgrade(SQLiteDatabase d, int a, int b) {}

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("mnl", Context.MODE_PRIVATE); }
    static boolean logging(Context c) { return prefs(c).getBoolean("on", true); }
    static Set<String> ignored(Context c) { return new HashSet<>(prefs(c).getStringSet("ignored", new HashSet<String>())); }
    static void setIgnored(Context c, Set<String> s) { prefs(c).edit().putStringSet("ignored", s).apply(); }

    void insert(String pkg, String app, String title, String text, long ts) {
        ContentValues v = new ContentValues();
        v.put("pkg", pkg); v.put("app", app); v.put("title", title); v.put("text", text); v.put("ts", ts);
        getWritableDatabase().insert("n", null, v);
    }

    List<Note> query(String search, String pkg, int limit) {
        StringBuilder w = new StringBuilder("1=1");
        List<String> a = new ArrayList<>();
        if (pkg != null) { w.append(" AND pkg=?"); a.add(pkg); }
        if (search != null && !search.isEmpty()) {
            w.append(" AND (title LIKE ? OR text LIKE ? OR app LIKE ?)");
            String l = "%" + search + "%";
            a.add(l); a.add(l); a.add(l);
        }
        List<Note> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("n", new String[]{"_id", "pkg", "app", "title", "text", "ts"}, w.toString(), a.toArray(new String[0]), null, null, "ts DESC, _id DESC", String.valueOf(limit))) {
            while (c.moveToNext()) {
                Note n = new Note();
                n.id = c.getLong(0); n.pkg = c.getString(1); n.app = c.getString(2); n.title = c.getString(3); n.text = c.getString(4); n.ts = c.getLong(5);
                out.add(n);
            }
        }
        return out;
    }

    List<AppCount> apps() {
        List<AppCount> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT pkg, app, COUNT(*) FROM n GROUP BY pkg ORDER BY app COLLATE NOCASE", null)) {
            while (c.moveToNext()) { AppCount x = new AppCount(); x.pkg = c.getString(0); x.app = c.getString(1); x.n = c.getInt(2); out.add(x); }
        }
        return out;
    }

    int count() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM n", null)) { return c.moveToFirst() ? c.getInt(0) : 0; }
    }

    void delete(long id) { getWritableDatabase().delete("n", "_id=?", new String[]{String.valueOf(id)}); }
    void deletePkg(String pkg) { getWritableDatabase().delete("n", "pkg=?", new String[]{pkg}); }
    void clear() { getWritableDatabase().delete("n", null, null); }
}
