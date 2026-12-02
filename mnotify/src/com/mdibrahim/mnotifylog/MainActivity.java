package com.mdibrahim.mnotifylog;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    static final String VERSION = "1.0.0";
    static final int RED = Color.rgb(230, 57, 70);
    static final int BLACK = Color.rgb(15, 15, 15);
    static final int CARD = Color.rgb(246, 246, 246);
    static final int FIELD = Color.rgb(238, 238, 238);
    static final int DIM = Color.rgb(105, 105, 105);

    final Handler ui = new Handler(Looper.getMainLooper());
    final List<Object> items = new ArrayList<>();
    final Set<Long> expanded = new HashSet<>();
    final Map<String, Drawable> icons = new HashMap<>();
    ListView listView;
    BaseAdapter adapter;
    EditText searchBox;
    LinearLayout setupCard;
    TextView countTv, emptyTv;
    Toggle logSwitch;
    Button appBtn;
    String filterPkg, filterApp;
    String query = "";
    int loadSeq;
    final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.US);
    final SimpleDateFormat dayFmt = new SimpleDateFormat("EEE, d MMM yyyy", Locale.US);

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    static int mix(int a, int b, float t) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t), (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t), (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    class Toggle extends View {
        boolean on;
        float k;
        Runnable change;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Toggle(Context c) { super(c); setOnClickListener(v -> { set(!on, true); if (change != null) change.run(); }); }
        void set(boolean v, boolean animate) {
            on = v;
            ValueAnimator a = ValueAnimator.ofFloat(k, v ? 1f : 0f);
            a.setDuration(animate ? 240 : 0);
            a.setInterpolator(new OvershootInterpolator(1.2f));
            a.addUpdateListener(x -> { k = (float) x.getAnimatedValue(); invalidate(); });
            a.start();
        }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(dp(54), dp(32)); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            p.setColor(mix(Color.rgb(200, 200, 200), RED, Math.max(0, Math.min(1, k))));
            c.drawRoundRect(new RectF(0, 0, w, h), h / 2, h / 2, p);
            p.setColor(Color.WHITE);
            c.drawCircle(h / 2 + (w - h) * k, h / 2, h / 2 - dp(4), p);
        }
    }

    void pressify(final View v) {
        v.setOnTouchListener((x, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start(); break;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    x.animate().scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(new OvershootInterpolator(3f)).start(); break;
            }
            return false;
        });
    }

    Button pill(String label, boolean filled) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13.5f);
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(16), dp(8), dp(16), dp(8));
        b.setStateListAnimator(null);
        b.setTextColor(filled ? Color.WHITE : BLACK);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(26));
        if (filled) g.setColor(RED); else { g.setColor(Color.WHITE); g.setStroke(dp(1), Color.rgb(200, 200, 200)); }
        b.setBackground(g);
        pressify(b);
        return b;
    }

    TextView text(String s, int color, float size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(size);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    GradientDrawable rounded(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    // ---------------- UI ----------------

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.WHITE);
        frame.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));

        // header
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(20), dp(16), dp(20), dp(6));
        LinearLayout ht = new LinearLayout(this);
        ht.setOrientation(LinearLayout.VERTICAL);
        ht.addView(text("M Notify", BLACK, 26, true));
        ht.addView(text("Your notification history", DIM, 12.5f, false));
        head.addView(ht, new LinearLayout.LayoutParams(0, -2, 1));
        TextView lt = text("Logging", BLACK, 13, false);
        lt.setPadding(0, 0, dp(8), 0);
        head.addView(lt);
        logSwitch = new Toggle(this);
        logSwitch.set(Db.logging(this), false);
        logSwitch.change = () -> Db.prefs(this).edit().putBoolean("on", logSwitch.on).apply();
        head.addView(logSwitch);
        root.addView(head);

        // setup card
        setupCard = new LinearLayout(this);
        setupCard.setOrientation(LinearLayout.VERTICAL);
        setupCard.setBackground(rounded(CARD, 20));
        setupCard.setPadding(dp(16), dp(14), dp(16), dp(16));
        setupCard.addView(text("One-time setup", BLACK, 16, true));
        TextView steps = text("1. Tap \"Open notification access\" and switch on M Notify.\n\n"
                + "2. If Android says \"Restricted setting\" or the switch is gray: tap \"Open app info\", press the three dots at the top right, choose \"Allow restricted settings\", then try step 1 again.\n\n"
                + "3. Come back here. The list fills up from now on.", BLACK, 13.5f, false);
        steps.setPadding(0, dp(8), 0, dp(12));
        setupCard.addView(steps);
        LinearLayout sb = new LinearLayout(this);
        Button open = pill("Open notification access", true);
        open.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        });
        Button info = pill("Open app info", false);
        info.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(8), 0);
        sb.addView(open, lp);
        sb.addView(info);
        setupCard.addView(sb);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.setMargins(dp(14), dp(8), dp(14), dp(4));
        root.addView(setupCard, cp);

        // search
        searchBox = new EditText(this);
        searchBox.setHint("Search notifications");
        searchBox.setHintTextColor(Color.rgb(150, 150, 150));
        searchBox.setTextColor(BLACK);
        searchBox.setTextSize(15);
        searchBox.setSingleLine(true);
        searchBox.setInputType(InputType.TYPE_CLASS_TEXT);
        searchBox.setPadding(dp(16), dp(10), dp(16), dp(10));
        searchBox.setBackground(rounded(FIELD, 24));
        searchBox.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) { query = e.toString().trim(); reload(); }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(dp(16), dp(6), dp(16), dp(6));
        root.addView(searchBox, sp);

        // buttons
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(dp(16), dp(2), dp(16), dp(6));
        appBtn = pill("All apps \u25BE", true);
        appBtn.setOnClickListener(v -> chooseApp());
        Button ign = pill("Ignored apps", false);
        ign.setOnClickListener(v -> ignoredDialog());
        Button exp = pill("Export", false);
        exp.setOnClickListener(v -> export());
        Button clr = pill("Clear all", false);
        clr.setOnClickListener(v -> clearAll());
        for (View x : new View[]{appBtn, ign, exp, clr}) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
            l.setMargins(0, 0, dp(8), 0);
            btns.addView(x, l);
        }
        hs.addView(btns);
        root.addView(hs);

        countTv = text("", DIM, 12, false);
        countTv.setPadding(dp(22), dp(2), dp(22), dp(4));
        root.addView(countTv);

        FrameLayout mid = new FrameLayout(this);
        listView = new ListView(this);
        listView.setDivider(null);
        listView.setSelector(android.R.color.transparent);
        listView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        listView.setPadding(dp(14), 0, dp(14), 0);
        listView.setClipToPadding(false);
        TextView credit = text("Designed by Mohamed Ibrahim \u00A9 2027\nVersion " + VERSION + "\nAll data stays on this phone.", DIM, 11, false);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(18), 0, dp(24));
        listView.addFooterView(credit, null, false);
        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public int getViewTypeCount() { return 2; }
            public int getItemViewType(int i) { return items.get(i) instanceof String ? 0 : 1; }
            public View getView(int i, View cv, ViewGroup p) {
                Object o = items.get(i);
                if (o instanceof String) {
                    TextView t = text((String) o, RED, 13, true);
                    t.setPadding(dp(8), dp(14), 0, dp(4));
                    t.setLayoutParams(new AbsListView.LayoutParams(-1, -2));
                    return t;
                }
                return row((Db.Note) o);
            }
        };
        listView.setAdapter(adapter);
        mid.addView(listView, new FrameLayout.LayoutParams(-1, -1));
        emptyTv = text("", DIM, 14, false);
        emptyTv.setGravity(Gravity.CENTER);
        emptyTv.setPadding(dp(30), 0, dp(30), 0);
        mid.addView(emptyTv, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        root.addView(mid, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(frame);
        frame.setOnApplyWindowInsetsListener((v, ins) -> { v.setPadding(0, ins.getSystemWindowInsetTop(), 0, ins.getSystemWindowInsetBottom()); return ins; });
        ui.postDelayed(this::doCheck, 3000);
    }

    @Override protected void onResume() {
        super.onResume();
        Db.listener = this::reload;
        setupCard.setVisibility(listenerEnabled() ? View.GONE : View.VISIBLE);
        reload();
    }

    @Override protected void onPause() { super.onPause(); Db.listener = null; }

    boolean listenerEnabled() {
        String s = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(getPackageName());
    }

    Drawable icon(String pkg) {
        Drawable d = icons.get(pkg);
        if (d == null && !icons.containsKey(pkg)) {
            try { d = getPackageManager().getApplicationIcon(pkg); } catch (Exception e) { d = null; }
            icons.put(pkg, d);
        }
        return d;
    }

    void reload() {
        final int seq = ++loadSeq;
        final String q = query, pkg = filterPkg;
        new Thread(() -> {
            final List<Db.Note> notes = Db.get(this).query(q, pkg, 1500);
            final int total = Db.get(this).count();
            final List<Object> out = new ArrayList<>();
            String lastDay = "";
            Calendar today = Calendar.getInstance();
            String todayS = dayFmt.format(today.getTime());
            today.add(Calendar.DAY_OF_YEAR, -1);
            String yS = dayFmt.format(today.getTime());
            for (Db.Note n : notes) {
                String day = dayFmt.format(new Date(n.ts));
                if (!day.equals(lastDay)) {
                    lastDay = day;
                    out.add(day.equals(todayS) ? "Today" : day.equals(yS) ? "Yesterday" : day);
                }
                out.add(n);
            }
            ui.post(() -> {
                if (seq != loadSeq) return;
                items.clear();
                items.addAll(out);
                adapter.notifyDataSetChanged();
                countTv.setText(total + " saved" + (filterApp != null ? ", showing " + filterApp : "") + (!q.isEmpty() ? ", search: " + q : "") + (notes.size() >= 1500 ? " (newest 1500 shown)" : ""));
                boolean empty = notes.isEmpty();
                emptyTv.setVisibility(empty ? View.VISIBLE : View.GONE);
                if (empty) emptyTv.setText(total == 0 ? (listenerEnabled() ? "Nothing saved yet.\nNew notifications will show up here." : "Turn on notification access above to start saving notifications.") : "Nothing matches.");
            });
        }, "load").start();
    }

    View row(final Db.Note n) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.TOP);
        r.setBackground(rounded(CARD, 18));
        r.setPadding(dp(12), dp(10), dp(12), dp(10));
        ImageView iv = new ImageView(this);
        Drawable d = icon(n.pkg);
        if (d != null) iv.setImageDrawable(d);
        else iv.setBackground(rounded(Color.rgb(220, 220, 220), 10));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(38), dp(38));
        ip.setMargins(0, dp(2), dp(12), 0);
        r.addView(iv, ip);
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = new LinearLayout(this);
        TextView app = text(n.app, RED, 12, true);
        app.setSingleLine(true);
        top.addView(app, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(text(timeFmt.format(new Date(n.ts)), DIM, 11.5f, false));
        t.addView(top);
        boolean ex = expanded.contains(n.id);
        if (!n.title.isEmpty()) {
            TextView ti = text(n.title, BLACK, 14.5f, true);
            if (!ex) { ti.setMaxLines(1); ti.setEllipsize(android.text.TextUtils.TruncateAt.END); }
            t.addView(ti);
        }
        if (!n.text.isEmpty()) {
            TextView tx = text(n.text, BLACK, 13.5f, false);
            if (!ex) { tx.setMaxLines(3); tx.setEllipsize(android.text.TextUtils.TruncateAt.END); }
            t.addView(tx);
        }
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        r.setOnClickListener(v -> { if (!expanded.remove(n.id)) expanded.add(n.id); adapter.notifyDataSetChanged(); });
        r.setOnLongClickListener(v -> { noteMenu(n); return true; });
        FrameLayout w = new FrameLayout(this);
        w.setPadding(0, dp(4), 0, dp(4));
        w.addView(r, new FrameLayout.LayoutParams(-1, -2));
        w.setLayoutParams(new AbsListView.LayoutParams(-1, -2));
        return w;
    }

    void noteMenu(final Db.Note n) {
        new AlertDialog.Builder(this).setTitle(n.app).setItems(new String[]{"Copy text", "Delete this one", "Delete all from " + n.app, "Ignore " + n.app + " from now on"}, (x, i) -> {
            if (i == 0) {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("notification", (n.title.isEmpty() ? "" : n.title + "\n") + n.text));
                Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
            } else if (i == 1) {
                Db.get(this).delete(n.id); reload();
            } else if (i == 2) {
                Db.get(this).deletePkg(n.pkg); reload();
            } else {
                Set<String> s = Db.ignored(this); s.add(n.pkg); Db.setIgnored(this, s);
                Toast.makeText(this, n.app + " will not be saved", Toast.LENGTH_SHORT).show();
            }
        }).show();
    }

    void chooseApp() {
        final List<Db.AppCount> apps = Db.get(this).apps();
        String[] names = new String[apps.size() + 1];
        names[0] = "All apps";
        for (int i = 0; i < apps.size(); i++) names[i + 1] = apps.get(i).app + " (" + apps.get(i).n + ")";
        new AlertDialog.Builder(this).setTitle("Show notifications from").setItems(names, (x, i) -> {
            if (i == 0) { filterPkg = null; filterApp = null; appBtn.setText("All apps \u25BE"); }
            else { filterPkg = apps.get(i - 1).pkg; filterApp = apps.get(i - 1).app; appBtn.setText(filterApp + " \u25BE"); }
            reload();
        }).show();
    }

    void ignoredDialog() {
        final List<String> pk = new ArrayList<>();
        final List<String> nm = new ArrayList<>();
        Set<String> ign = Db.ignored(this);
        for (Db.AppCount a : Db.get(this).apps()) { pk.add(a.pkg); nm.add(a.app); }
        for (String p : ign) if (!pk.contains(p)) { pk.add(p); nm.add(p); }
        if (pk.isEmpty()) { Toast.makeText(this, "No apps yet. Apps appear after their first notification.", Toast.LENGTH_LONG).show(); return; }
        final boolean[] chk = new boolean[pk.size()];
        for (int i = 0; i < chk.length; i++) chk[i] = ign.contains(pk.get(i));
        new AlertDialog.Builder(this).setTitle("Apps that are NOT saved")
                .setMultiChoiceItems(nm.toArray(new String[0]), chk, (x, i, c) -> chk[i] = c)
                .setPositiveButton("Save", (x, y) -> {
                    Set<String> s = new HashSet<>();
                    for (int i = 0; i < chk.length; i++) if (chk[i]) s.add(pk.get(i));
                    Db.setIgnored(this, s);
                }).setNegativeButton("Cancel", null).show();
    }

    void clearAll() {
        new AlertDialog.Builder(this).setTitle("Delete everything?").setMessage("All saved notifications will be deleted from this phone. This cannot be undone.")
                .setPositiveButton("Delete all", (x, y) -> { Db.get(this).clear(); expanded.clear(); reload(); })
                .setNegativeButton("Cancel", null).show();
    }

    void export() {
        new Thread(() -> {
            String msg;
            try {
                List<Db.Note> all = Db.get(this).query("", filterPkg, 100000);
                StringBuilder sb = new StringBuilder();
                SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
                for (Db.Note n : all) {
                    sb.append(f.format(new Date(n.ts))).append("  ").append(n.app).append('\n');
                    if (!n.title.isEmpty()) sb.append(n.title).append('\n');
                    if (!n.text.isEmpty()) sb.append(n.text).append('\n');
                    sb.append('\n');
                }
                byte[] data = sb.toString().getBytes("UTF-8");
                String fname = "MNotify-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt";
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    ContentValues cv = new ContentValues();
                    cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fname);
                    cv.put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain");
                    cv.put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download");
                    Uri u = getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    OutputStream o = getContentResolver().openOutputStream(u);
                    o.write(data); o.close();
                    msg = "Saved " + all.size() + " notifications to Downloads/" + fname;
                } else {
                    java.io.File dir = getExternalFilesDir(null);
                    java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(dir, fname));
                    o.write(data); o.close();
                    msg = "Saved to " + dir + "/" + fname;
                }
            } catch (Exception e) { msg = "Export failed: " + e.getMessage(); }
            final String fm = msg;
            ui.post(() -> Toast.makeText(this, fm, Toast.LENGTH_LONG).show());
        }, "export").start();
    }

    // ---------------- update check ----------------

    static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int p = 0, q = 0;
            try { if (i < x.length) p = Integer.parseInt(x[i].trim()); } catch (Exception ignored) {}
            try { if (i < y.length) q = Integer.parseInt(y[i].trim()); } catch (Exception ignored) {}
            if (p != q) return p > q;
        }
        return false;
    }

    void doCheck() {
        new Thread(() -> {
            String latest = null, apk = null;
            try {
                HttpsURLConnection c = (HttpsURLConnection) new URL("https://api.github.com/repos/pcpulse-app/pcpulse/releases?per_page=50").openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "mnotify");
                if (c.getResponseCode() == 200) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    InputStream in = c.getInputStream();
                    byte[] buf = new byte[8192];
                    int r;
                    while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
                    JSONArray arr = new JSONArray(bos.toString("UTF-8"));
                    latest = "";
                    for (int k = 0; k < arr.length(); k++) {
                        JSONObject j = arr.getJSONObject(k);
                        String tag = j.optString("tag_name");
                        if (!tag.startsWith("mnotify-v") || j.optBoolean("draft")) continue;
                        String ver = tag.substring("mnotify-v".length());
                        if (latest.isEmpty() || newer(ver, latest)) {
                            JSONArray as = j.optJSONArray("assets");
                            String found = null;
                            if (as != null) for (int i = 0; i < as.length(); i++) {
                                JSONObject o = as.getJSONObject(i);
                                if (o.optString("name").toLowerCase(Locale.US).endsWith(".apk")) found = o.optString("browser_download_url");
                            }
                            if (found != null) { latest = ver; apk = found; }
                        }
                    }
                    if (latest.isEmpty()) latest = VERSION;
                }
            } catch (Exception ignored) { latest = null; }
            final String fLatest = latest, fApk = apk;
            ui.post(() -> {
                if (fLatest != null && newer(fLatest, VERSION) && fApk != null) {
                    new AlertDialog.Builder(this)
                            .setTitle("New version v" + fLatest)
                            .setMessage("It will download and open the installer.")
                            .setPositiveButton("Update Now", (x, y) -> downloadAndInstall(fApk))
                            .setNegativeButton("Later", null).show();
                }
            });
        }, "update").start();
    }

    void downloadAndInstall(final String url) {
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Downloading update...").setView(new ProgressBar(this)).setCancelable(false).create();
        d.show();
        new Thread(() -> {
            boolean ok = false;
            try {
                java.io.File f = new java.io.File(getCacheDir(), "update.apk");
                HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(10000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "mnotify");
                if (c.getResponseCode() == 200) {
                    InputStream in = c.getInputStream();
                    java.io.FileOutputStream out = new java.io.FileOutputStream(f);
                    byte[] buf = new byte[16384];
                    int r;
                    long total = 0;
                    while ((r = in.read(buf)) != -1) { out.write(buf, 0, r); total += r; }
                    out.close();
                    ok = total > 10000;
                }
            } catch (Exception ignored) {}
            final boolean fok = ok;
            ui.post(() -> {
                d.dismiss();
                if (!fok) {
                    new AlertDialog.Builder(this).setMessage("Download failed. Try again.").setPositiveButton("OK", null).show();
                    return;
                }
                try {
                    if (!getPackageManager().canRequestPackageInstalls()) {
                        Toast.makeText(this, "Allow \"Install unknown apps\" for this app, then come back", Toast.LENGTH_LONG).show();
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                        return;
                    }
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.mnotifylog.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("Could not open the installer: " + e.getMessage()).setPositiveButton("OK", null).show();
                }
            });
        }, "download").start();
    }
}
