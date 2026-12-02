package com.mdibrahim.mwriter;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    static final String VERSION = "1.1.0";
    static final int RED = Color.rgb(230, 57, 70);
    static final int CARD = Color.rgb(20, 20, 20);
    static final int FIELD = Color.rgb(32, 32, 32);
    static final int DIM = Color.rgb(150, 150, 150);
    static final int RC_SONGS = 41, RC_COVER = 42;

    static class Song {
        long id;
        Uri uri;
        String name;
        String title = "", artist = "";
        Bitmap thumb;
        boolean sel;
        String error;
    }

    final Handler ui = new Handler(Looper.getMainLooper());
    final List<Song> songs = new ArrayList<>();
    FrameLayout frame;
    LinearLayout listScreen;
    ScrollView editScreen;
    LinearLayout listBox;
    TextView emptyTv, countTv;
    Button editSelBtn, selAllBtn;
    View bottomBar;
    Bitmap placeholder;
    boolean inEditor;

    // editor state
    List<Song> editing = new ArrayList<>();
    EditText fTitle, fArtist, fLyrics, fName;
    TextView editTitle, nameLabel, coverHint;
    ImageView coverView;
    Toggle renameToggle;
    LinearLayout renameRow;
    int coverMode;
    byte[] newCover;
    boolean loaded;
    Button saveBtn, auto;
    String origBase = "", ext = ".mp3";

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    static int mix(int a, int b, float t) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t), (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t), (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    class Toggle extends View {
        boolean on;
        float k;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Toggle(Context c) { super(c); setOnClickListener(v -> set(!on, true)); }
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
            p.setColor(mix(Color.rgb(70, 70, 70), RED, Math.max(0, Math.min(1, k))));
            c.drawRoundRect(new RectF(0, 0, w, h), h / 2, h / 2, p);
            p.setColor(Color.WHITE);
            c.drawCircle(h / 2 + (w - h) * k, h / 2, h / 2 - dp(4), p);
        }
    }

    class Check extends View {
        boolean on;
        float k;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Check(Context c) { super(c); }
        void set(boolean v, boolean animate) {
            on = v;
            ValueAnimator a = ValueAnimator.ofFloat(k, v ? 1f : 0f);
            a.setDuration(animate ? 200 : 0);
            a.setInterpolator(new OvershootInterpolator(2f));
            a.addUpdateListener(x -> { k = (float) x.getAnimatedValue(); invalidate(); });
            a.start();
        }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(dp(26), dp(26)); }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = dp(11);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setColor(mix(Color.rgb(90, 90, 90), RED, Math.max(0, Math.min(1, k))));
            c.drawCircle(cx, cy, r, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(cx, cy, r * Math.max(0, k) * 0.95f, p);
            if (k > 0.3f) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(dp(2.4f));
                p.setColor(Color.WHITE);
                c.drawLine(cx - dp(5), cy, cx - dp(1.5f), cy + dp(4), p);
                c.drawLine(cx - dp(1.5f), cy + dp(4), cx + dp(5), cy - dp(4), p);
            }
        }
    }

    // ---------------- helpers ----------------

    void pressify(final View v) {
        v.setOnTouchListener((x, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start(); break;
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
        b.setPadding(dp(18), dp(9), dp(18), dp(9));
        b.setStateListAnimator(null);
        b.setTextColor(filled ? Color.WHITE : Color.rgb(215, 215, 215));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(26));
        if (filled) g.setColor(RED); else { g.setColor(Color.TRANSPARENT); g.setStroke(dp(1), Color.rgb(85, 85, 85)); }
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

    LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(20));
        l.setBackground(g);
        l.setPadding(dp(14), dp(12), dp(14), dp(14));
        return l;
    }

    EditText field(String hint, boolean multi) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Color.rgb(100, 100, 100));
        e.setTextColor(Color.WHITE);
        e.setTextSize(15);
        e.setPadding(dp(14), dp(11), dp(14), dp(11));
        GradientDrawable g = new GradientDrawable();
        g.setColor(FIELD);
        g.setCornerRadius(dp(16));
        e.setBackground(g);
        if (multi) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMinLines(6);
            e.setMaxLines(14);
            e.setGravity(Gravity.TOP | Gravity.START);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT);
            e.setSingleLine(true);
        }
        return e;
    }

    void roundClip(View v, final int r) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) { o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(r)); }
        });
        v.setClipToOutline(true);
    }

    Bitmap makePlaceholder() {
        int s = 160;
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.rgb(40, 40, 40));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(RED);
        p.setTextSize(100);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText("\u266A", s / 2f, s / 2f + 34, p);
        return b;
    }

    Bitmap decode(byte[] d, int maxPx) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(d, 0, d.length, o);
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / sample > maxPx * 2) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(d, 0, d.length, o);
        } catch (Throwable t) { return null; }
    }

    String displayName(Uri u) {
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {}
        String p = u.getLastPathSegment();
        return p == null ? "song.mp3" : p.substring(p.lastIndexOf('/') + 1);
    }

    static String baseName(String n) { int i = n.lastIndexOf('.'); return i > 0 ? n.substring(0, i) : n; }
    static String extOf(String n) { int i = n.lastIndexOf('.'); return i > 0 ? n.substring(i) : ".mp3"; }
    static String clean(String s) { return s.replaceAll("[\\\\/:*?\"<>|\\n\\r]", "").trim(); }

    // ---------------- UI ----------------

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        placeholder = makePlaceholder();
        frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);
        frame.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        buildList();
        buildEditor();
        frame.addView(listScreen, new FrameLayout.LayoutParams(-1, -1));
        frame.addView(editScreen, new FrameLayout.LayoutParams(-1, -1));
        editScreen.setVisibility(View.GONE);
        setContentView(frame);
        frame.setOnApplyWindowInsetsListener((v, ins) -> { v.setPadding(0, ins.getSystemWindowInsetTop(), 0, ins.getSystemWindowInsetBottom()); return ins; });
        refreshList();
        if (hasPerm()) loadLibrary(); else askPerm();
        ui.postDelayed(() -> doCheck(), 3000);
    }

    EditText searchBox;
    ListView listView;
    BaseAdapter adapter;
    final List<Song> shown = new ArrayList<>();
    final android.util.LruCache<Long, Bitmap> thumbs = new android.util.LruCache<>(300);
    final java.util.Set<Long> thumbTried = new java.util.HashSet<>();
    final java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
    TextView permBtnInfo;
    Button permBtn;

    void buildList() {
        listScreen = new LinearLayout(this);
        listScreen.setOrientation(LinearLayout.VERTICAL);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(20), dp(18), dp(20), dp(8));
        head.addView(text("M Writer", Color.WHITE, 26, true));
        head.addView(text("Edit song cover, title, artist, lyrics and file name", DIM, 12.5f, false));
        listScreen.addView(head);

        searchBox = field("Search songs", false);
        searchBox.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable e) { refreshList(); }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(dp(16), dp(4), dp(16), dp(6));
        listScreen.addView(searchBox, sp);

        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(dp(16), dp(2), dp(16), dp(6));
        btns.setGravity(Gravity.CENTER_VERTICAL);
        selAllBtn = pill("Select all", false);
        selAllBtn.setOnClickListener(v -> {
            boolean all = !shown.isEmpty();
            for (Song s : shown) if (!s.sel) all = false;
            for (Song s : shown) s.sel = !all;
            refreshList();
        });
        Button reload = pill("Refresh", false);
        reload.setOnClickListener(v -> loadLibrary());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(8), 0);
        btns.addView(selAllBtn, lp);
        btns.addView(reload);
        listScreen.addView(btns);

        countTv = text("", DIM, 12, false);
        countTv.setPadding(dp(22), dp(2), dp(22), dp(4));
        listScreen.addView(countTv);

        FrameLayout mid = new FrameLayout(this);
        listView = new ListView(this);
        listView.setDivider(null);
        listView.setSelector(android.R.color.transparent);
        listView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        listView.setPadding(dp(14), dp(2), dp(14), dp(100));
        listView.setClipToPadding(false);
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return shown.get(i).id; }
            public View getView(int i, View cv, ViewGroup p) { return row(shown.get(i)); }
        };
        listView.setAdapter(adapter);
        mid.addView(listView, new FrameLayout.LayoutParams(-1, -1));
        emptyTv = text("", DIM, 14, false);
        emptyTv.setGravity(Gravity.CENTER);
        emptyTv.setPadding(dp(30), 0, dp(30), 0);
        mid.addView(emptyTv, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        permBtn = pill("Allow access to music", true);
        permBtn.setOnClickListener(v -> askPerm());
        permBtn.setVisibility(View.GONE);
        FrameLayout.LayoutParams pb = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        pb.setMargins(0, dp(90), 0, 0);
        mid.addView(permBtn, pb);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dp(16), dp(10), dp(16), dp(14));
        bar.setBackgroundColor(Color.argb(235, 0, 0, 0));
        editSelBtn = pill("Edit selected", true);
        editSelBtn.setTextSize(15);
        editSelBtn.setPadding(dp(30), dp(12), dp(30), dp(12));
        editSelBtn.setOnClickListener(v -> {
            List<Song> sel = new ArrayList<>();
            for (Song s : songs) if (s.sel) sel.add(s);
            if (!sel.isEmpty()) openEditor(sel);
        });
        bar.addView(editSelBtn);
        bottomBar = bar;
        mid.addView(bar, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        listScreen.addView(mid, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    int selCount() { int n = 0; for (Song x : songs) if (x.sel) n++; return n; }

    void updateBar() {
        int n = selCount();
        countTv.setText(songs.isEmpty() ? "" : songs.size() + " songs, " + n + " selected. Tap a song to select it.");
        bottomBar.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        editSelBtn.setText(n == 1 ? "Edit 1 song" : "Edit " + n + " songs");
    }

    void refreshList() {
        String q = searchBox == null ? "" : searchBox.getText().toString().trim().toLowerCase(Locale.getDefault());
        shown.clear();
        for (Song s : songs) {
            if (q.isEmpty() || s.title.toLowerCase(Locale.getDefault()).contains(q) || s.artist.toLowerCase(Locale.getDefault()).contains(q) || s.name.toLowerCase(Locale.getDefault()).contains(q)) shown.add(s);
        }
        if (!hasPerm()) emptyTv.setText("M Writer needs permission to see the music on your phone.");
        else if (songs.isEmpty()) emptyTv.setText(loading ? "Loading songs..." : "No MP3 songs found on this phone.");
        else if (shown.isEmpty()) emptyTv.setText("No songs match your search.");
        emptyTv.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        permBtn.setVisibility(hasPerm() ? View.GONE : View.VISIBLE);
        updateBar();
        boolean all = !shown.isEmpty();
        for (Song s : shown) if (!s.sel) all = false;
        selAllBtn.setText(all ? "Select none" : "Select all");
        adapter.notifyDataSetChanged();
    }

    boolean loading;

    String readPerm() { return android.os.Build.VERSION.SDK_INT >= 33 ? android.Manifest.permission.READ_MEDIA_AUDIO : android.Manifest.permission.READ_EXTERNAL_STORAGE; }

    boolean hasPerm() { return checkSelfPermission(readPerm()) == android.content.pm.PackageManager.PERMISSION_GRANTED; }

    void askPerm() {
        if (android.os.Build.VERSION.SDK_INT < 29) requestPermissions(new String[]{readPerm(), android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 7);
        else requestPermissions(new String[]{readPerm()}, 7);
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] p, int[] g) {
        super.onRequestPermissionsResult(rc, p, g);
        if (rc == 7) { if (hasPerm()) loadLibrary(); else refreshList(); }
    }

    void loadLibrary() {
        if (!hasPerm()) { refreshList(); return; }
        loading = true;
        refreshList();
        new Thread(() -> {
            final List<Song> out = new ArrayList<>();
            try (Cursor c = getContentResolver().query(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    new String[]{android.provider.MediaStore.Audio.Media._ID, android.provider.MediaStore.Audio.Media.TITLE, android.provider.MediaStore.Audio.Media.ARTIST, android.provider.MediaStore.Audio.Media.DISPLAY_NAME, android.provider.MediaStore.Audio.Media.MIME_TYPE},
                    "(" + android.provider.MediaStore.Audio.Media.MIME_TYPE + "='audio/mpeg' OR " + android.provider.MediaStore.Audio.Media.DISPLAY_NAME + " LIKE '%.mp3') AND " + android.provider.MediaStore.Audio.Media.DURATION + ">1000",
                    null, "title COLLATE NOCASE ASC")) {
                while (c != null && c.moveToNext()) {
                    Song s = new Song();
                    s.id = c.getLong(0);
                    s.uri = android.content.ContentUris.withAppendedId(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, s.id);
                    s.title = c.getString(1) == null ? "" : c.getString(1);
                    String ar = c.getString(2);
                    s.artist = (ar == null || ar.equals("<unknown>")) ? "" : ar;
                    s.name = c.getString(3) == null ? ("song" + s.id + ".mp3") : c.getString(3);
                    out.add(s);
                }
            } catch (Exception ignored) {}
            ui.post(() -> {
                java.util.Set<Long> sel = new java.util.HashSet<>();
                for (Song s : songs) if (s.sel) sel.add(s.id);
                for (Song s : out) if (sel.contains(s.id)) s.sel = true;
                songs.clear();
                songs.addAll(out);
                loading = false;
                refreshList();
            });
        }, "library").start();
    }

    View row(final Song s) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(18));
        r.setBackground(g);
        r.setPadding(dp(10), dp(8), dp(12), dp(8));
        final Check ck = new Check(this);
        ck.set(s.sel, false);
        r.addView(ck);
        final ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        roundClip(iv, 10);
        Bitmap cached = thumbs.get(s.id);
        iv.setImageBitmap(cached != null ? cached : placeholder);
        iv.setTag(s.id);
        if (cached == null && thumbTried.add(s.id)) {
            pool.execute(() -> {
                try {
                    Id3.Info i = Id3.readTag(getContentResolver(), s.uri);
                    if (i.cover != null) {
                        final Bitmap bm = decode(i.cover, 100);
                        if (bm != null) {
                            thumbs.put(s.id, bm);
                            ui.post(() -> { if (iv.getTag() != null && iv.getTag().equals(s.id)) iv.setImageBitmap(bm); });
                        }
                    }
                } catch (Exception ignored) {}
            });
        }
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(52), dp(52));
        ip.setMargins(dp(10), 0, dp(12), 0);
        r.addView(iv, ip);
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        String title = s.title.isEmpty() ? baseName(s.name) : s.title;
        TextView a = text(title, Color.WHITE, 14.5f, true);
        a.setSingleLine(true);
        a.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TextView b = text(s.error != null ? s.error : (s.artist.isEmpty() ? "No artist" : s.artist), s.error != null ? RED : DIM, 12, false);
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TextView c = text(s.name, Color.rgb(100, 100, 100), 11, false);
        c.setSingleLine(true);
        c.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.addView(a); t.addView(b); t.addView(c);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Button ed = pill("Edit", false);
        ed.setPadding(dp(14), dp(6), dp(14), dp(6));
        ed.setTextSize(12.5f);
        ed.setOnClickListener(v -> { List<Song> one = new ArrayList<>(); one.add(s); openEditor(one); });
        r.addView(ed);
        r.setOnClickListener(v -> { s.sel = !s.sel; ck.set(s.sel, true); updateBar(); });
        pressify(r);
        AbsListView.LayoutParams lp = new AbsListView.LayoutParams(-1, -2);
        FrameLayout w = new FrameLayout(this);
        w.setPadding(0, dp(4), 0, dp(4));
        w.addView(r, new FrameLayout.LayoutParams(-1, -2));
        w.setLayoutParams(lp);
        return w;
    }

    void buildEditor() {
        editScreen = new ScrollView(this);
        editScreen.setOverScrollMode(View.OVER_SCROLL_NEVER);
        editScreen.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(16), dp(14), dp(24));
        editScreen.addView(root);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(4), 0, dp(4), dp(12));
        Button back = pill("\u2039 Back", false);
        back.setOnClickListener(v -> closeEditor());
        top.addView(back);
        editTitle = text("Edit song", Color.WHITE, 20, true);
        editTitle.setPadding(dp(14), 0, 0, 0);
        top.addView(editTitle);
        root.addView(top);

        // cover
        LinearLayout cc = card();
        cc.setGravity(Gravity.CENTER_HORIZONTAL);
        coverView = new ImageView(this);
        coverView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        coverView.setImageBitmap(placeholder);
        roundClip(coverView, 18);
        coverView.setOnClickListener(v -> pickCover());
        pressify(coverView);
        cc.addView(coverView, new LinearLayout.LayoutParams(dp(170), dp(170)));
        coverHint = text("", DIM, 12, false);
        coverHint.setGravity(Gravity.CENTER);
        coverHint.setPadding(0, dp(8), 0, dp(8));
        cc.addView(coverHint);
        LinearLayout cb = new LinearLayout(this);
        Button ch = pill("Change cover", true);
        ch.setOnClickListener(v -> pickCover());
        Button rm = pill("Remove cover", false);
        rm.setOnClickListener(v -> {
            coverMode = 2; newCover = null;
            coverView.setImageBitmap(placeholder);
            coverHint.setText("Cover will be removed when you save.");
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(8), 0);
        cb.addView(ch, lp);
        cb.addView(rm);
        cc.addView(cb);
        root.addView(cc, new LinearLayout.LayoutParams(-1, -2));

        // fields
        LinearLayout fc = card();
        fc.addView(label("Title"));
        fTitle = field("Song title", false);
        fc.addView(fTitle);
        fc.addView(label("Artist"));
        fArtist = field("Artist name", false);
        fc.addView(fArtist);
        fc.addView(label("Lyrics"));
        fLyrics = field("Lyrics", true);
        fc.addView(fLyrics);
        nameLabel = label("File name");
        fc.addView(nameLabel);
        fName = field("File name", false);
        fc.addView(fName);
        auto = pill("Name it: Artist - Title", false);
        auto.setTextSize(12);
        auto.setOnClickListener(v -> {
            String a = fArtist.getText().toString().trim(), t = fTitle.getText().toString().trim();
            String n = a.isEmpty() ? t : (t.isEmpty() ? a : a + " - " + t);
            if (!n.isEmpty()) fName.setText(clean(n));
        });
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-2, -2);
        ap.setMargins(0, dp(8), 0, 0);
        fc.addView(auto, ap);
        // multi mode: toggle
        renameRow = new LinearLayout(this);
        renameRow.setGravity(Gravity.CENTER_VERTICAL);
        renameRow.setPadding(0, dp(6), 0, 0);
        TextView rt = text("Rename files to \"Artist - Title\"", Color.WHITE, 14, false);
        renameRow.addView(rt, new LinearLayout.LayoutParams(0, -2, 1));
        renameToggle = new Toggle(this);
        renameRow.addView(renameToggle);
        fc.addView(renameRow);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
        fp.setMargins(0, dp(10), 0, 0);
        root.addView(fc, fp);

        saveBtn = pill("Save", true);
        saveBtn.setTextSize(16);
        saveBtn.setPadding(dp(40), dp(13), dp(40), dp(13));
        saveBtn.setOnClickListener(v -> save());
        LinearLayout sb = new LinearLayout(this);
        sb.setGravity(Gravity.CENTER);
        sb.setPadding(0, dp(16), 0, dp(8));
        sb.addView(saveBtn);
        root.addView(sb);

        TextView credit = text("Designed by Mohamed Ibrahim \u00A9 2027\nVersion " + VERSION, DIM, 11, false);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(6), 0, dp(6));
        root.addView(credit);
    }

    TextView label(String s) {
        TextView t = text(s, DIM, 12, false);
        t.setPadding(dp(6), dp(10), 0, dp(4));
        return t;
    }

    void pickCover() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        startActivityForResult(i, RC_COVER);
    }

    void openEditor(List<Song> ss) {
        editing = new ArrayList<>(ss);
        boolean single = ss.size() == 1;
        coverMode = 0; newCover = null; loaded = !single;
        editTitle.setText(single ? "Edit song" : "Edit " + ss.size() + " songs");
        coverView.setImageBitmap(placeholder);
        fTitle.setText(""); fArtist.setText(""); fLyrics.setText(""); fName.setText("");
        renameToggle.set(false, false);
        nameLabel.setVisibility(single ? View.VISIBLE : View.GONE);
        fName.setVisibility(single ? View.VISIBLE : View.GONE);
        renameRow.setVisibility(single ? View.GONE : View.VISIBLE);
        auto.setVisibility(single ? View.VISIBLE : View.GONE);
        fArtist.setHint("Artist name");
        fLyrics.setHint("Lyrics");
        if (single) {
            Song s = ss.get(0);
            origBase = baseName(s.name);
            ext = extOf(s.name);
            fName.setText(origBase);
            fTitle.setHint("Song title");
            coverHint.setText("Tap the cover to change it.");
            saveBtn.setEnabled(false);
            saveBtn.setAlpha(0.5f);
            final Song fs = s;
            new Thread(() -> {
                Id3.Info info = null;
                try { info = Id3.readTag(getContentResolver(), fs.uri); } catch (Exception ignored) {}
                final Id3.Info fi = info;
                final Bitmap bm = (info != null && info.cover != null) ? decode(info.cover, 400) : null;
                ui.post(() -> {
                    if (fi != null) { fTitle.setText(fi.title); fArtist.setText(fi.artist); fLyrics.setText(fi.lyrics); }
                    if (bm != null) coverView.setImageBitmap(bm);
                    loaded = fi != null;
                    saveBtn.setEnabled(loaded);
                    saveBtn.setAlpha(1f);
                    if (fi == null) Toast.makeText(this, "Could not read this file", Toast.LENGTH_LONG).show();
                });
            }, "readtag").start();
        } else {
            coverHint.setText("Leave a field empty to keep each song's own value. Cover stays the same unless you change or remove it.");
            fTitle.setHint("Keep each song's title");
            fArtist.setHint("Same artist for all");
            fLyrics.setHint("Same lyrics for all (usually leave empty)");
            saveBtn.setEnabled(true);
            saveBtn.setAlpha(1f);
        }
        inEditor = true;
        editScreen.scrollTo(0, 0);
        editScreen.setVisibility(View.VISIBLE);
        editScreen.setAlpha(0f);
        editScreen.setTranslationX(dp(40));
        editScreen.animate().alpha(1f).translationX(0).setDuration(260).setInterpolator(new DecelerateInterpolator()).start();
        listScreen.setVisibility(View.GONE);
    }

    void closeEditor() {
        inEditor = false;
        android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(frame.getWindowToken(), 0);
        editScreen.setVisibility(View.GONE);
        listScreen.setVisibility(View.VISIBLE);
        listScreen.setAlpha(0f);
        listScreen.animate().alpha(1f).setDuration(220).start();
        refreshList();
    }

    @Override public void onBackPressed() { if (inEditor) closeEditor(); else super.onBackPressed(); }

    // ---------------- results ----------------

    static final int RC_WRITE = 43;
    Id3.Edit pBase;
    boolean pPattern;
    String pTyped;
    List<Song> pList;

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == RC_WRITE) {
            if (res == RESULT_OK) doSave();
            else Toast.makeText(this, "Not saved. Android needs your OK to change the songs.", Toast.LENGTH_LONG).show();
            return;
        }
        if (res != RESULT_OK || data == null) return;
        if (req == RC_COVER && data.getData() != null) {
            final Uri u = data.getData();
            new Thread(() -> {
                try {
                    InputStream in = getContentResolver().openInputStream(u);
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int r;
                    while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
                    in.close();
                    byte[] raw = bos.toByteArray();
                    Bitmap full = decode(raw, 800);
                    if (full == null) throw new Exception("bad image");
                    int w = full.getWidth(), h = full.getHeight(), m = Math.max(w, h);
                    if (m > 800) full = Bitmap.createScaledBitmap(full, w * 800 / m, h * 800 / m, true);
                    ByteArrayOutputStream jb = new ByteArrayOutputStream();
                    full.compress(Bitmap.CompressFormat.JPEG, 90, jb);
                    final byte[] jpg = jb.toByteArray();
                    final Bitmap prev = full;
                    ui.post(() -> {
                        newCover = jpg; coverMode = 1;
                        coverView.setImageBitmap(prev);
                        coverView.setScaleX(0.8f); coverView.setScaleY(0.8f);
                        coverView.animate().scaleX(1f).scaleY(1f).setDuration(300).setInterpolator(new OvershootInterpolator(2f)).start();
                        coverHint.setText("New cover will be saved.");
                    });
                } catch (Exception e) {
                    ui.post(() -> Toast.makeText(this, "Could not read that image", Toast.LENGTH_LONG).show());
                }
            }, "cover").start();
        }
    }

    // ---------------- save ----------------

    void save() {
        final boolean single = editing.size() == 1;
        final Id3.Edit base = new Id3.Edit();
        String t = fTitle.getText().toString().trim(), a = fArtist.getText().toString().trim(), l = fLyrics.getText().toString().replace("\r", "");
        if (single) { base.title = t; base.artist = a; base.lyrics = l.trim(); }
        else {
            base.title = t.isEmpty() ? null : t;
            base.artist = a.isEmpty() ? null : a;
            base.lyrics = l.trim().isEmpty() ? null : l.trim();
        }
        base.coverMode = coverMode;
        base.cover = newCover;
        pBase = base;
        pPattern = !single && renameToggle.on;
        pTyped = single ? clean(fName.getText().toString()) : null;
        pList = new ArrayList<>(editing);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            try {
                List<Uri> uris = new ArrayList<>();
                for (Song s : pList) uris.add(s.uri);
                android.app.PendingIntent pi = android.provider.MediaStore.createWriteRequest(getContentResolver(), uris);
                startIntentSenderForResult(pi.getIntentSender(), RC_WRITE, null, 0, 0, 0);
            } catch (Exception e) {
                Toast.makeText(this, "Could not ask for permission: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else doSave();
    }

    void doSave() {
        final boolean single = pList.size() == 1;
        final Id3.Edit base = pBase;
        final boolean pattern = pPattern;
        final String typedName = pTyped;
        final List<Song> list = pList;
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Saving...").setView(new ProgressBar(this)).setCancelable(false).create();
        d.show();
        new Thread(() -> {
            int ok = 0;
            List<String> errs = new ArrayList<>();
            int idx = 0;
            for (Song s : list) {
                idx++;
                final int fi = idx;
                ui.post(() -> d.setTitle("Saving " + fi + " of " + list.size()));
                Id3.Edit e = new Id3.Edit();
                e.title = base.title; e.artist = base.artist; e.lyrics = base.lyrics;
                e.coverMode = base.coverMode; e.cover = base.cover;
                try {
                    Id3.write(getContentResolver(), s.uri, getCacheDir(), e);
                    ok++;
                } catch (Exception ex) {
                    errs.add(s.name + ": " + (ex.getMessage() == null ? "could not write" : ex.getMessage()));
                    s.error = "Save failed";
                    continue;
                }
                s.error = null;
                if (e.title != null) s.title = e.title;
                if (e.artist != null) s.artist = e.artist;
                thumbs.remove(s.id);
                thumbTried.remove(s.id);
                String want = null;
                if (single) { if (typedName != null && !typedName.isEmpty() && !typedName.equals(baseName(s.name))) want = typedName + extOf(s.name); }
                else if (pattern) {
                    String n = s.artist.isEmpty() ? s.title : (s.title.isEmpty() ? s.artist : s.artist + " - " + s.title);
                    n = clean(n);
                    if (!n.isEmpty()) want = n + extOf(s.name);
                }
                android.content.ContentValues cv = new android.content.ContentValues();
                if (!s.title.isEmpty()) cv.put(android.provider.MediaStore.Audio.Media.TITLE, s.title);
                if (!s.artist.isEmpty()) cv.put(android.provider.MediaStore.Audio.Media.ARTIST, s.artist);
                if (want != null && !want.equals(s.name)) cv.put(android.provider.MediaStore.Audio.Media.DISPLAY_NAME, want);
                if (cv.size() > 0) {
                    try {
                        getContentResolver().update(s.uri, cv, null, null);
                        if (cv.containsKey(android.provider.MediaStore.Audio.Media.DISPLAY_NAME)) s.name = want;
                    } catch (Exception ex) {
                        if (cv.containsKey(android.provider.MediaStore.Audio.Media.DISPLAY_NAME))
                            errs.add(s.name + ": tags saved, but could not rename (" + (ex.getMessage() == null ? "not allowed" : ex.getMessage()) + ")");
                    }
                }
            }
            final int fok = ok;
            final List<String> ferrs = errs;
            ui.post(() -> {
                d.dismiss();
                refreshList();
                if (ferrs.isEmpty()) {
                    Toast.makeText(this, fok == 1 ? "Saved" : "Saved " + fok + " songs", Toast.LENGTH_SHORT).show();
                    closeEditor();
                } else {
                    StringBuilder sb = new StringBuilder("Saved " + fok + " of " + list.size() + ".\n");
                    for (String x : ferrs) sb.append("\n").append(x);
                    new AlertDialog.Builder(this).setTitle("Some problems").setMessage(sb.toString()).setPositiveButton("OK", (x, y) -> closeEditor()).show();
                }
            });
        }, "save").start();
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
                HttpsURLConnection c = (HttpsURLConnection) new URL("https://api.github.com/repos/pcpulse-app/pcpulse/releases?per_page=40").openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "mwriter-android");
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
                        if (!tag.startsWith("mwriter-android-v") || j.optBoolean("draft")) continue;
                        String ver = tag.substring("mwriter-android-v".length());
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
                c.setRequestProperty("User-Agent", "mwriter-android");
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
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.mwriter.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("Could not open the installer: " + e.getMessage()).setPositiveButton("OK", null).show();
                }
            });
        }, "download").start();
    }
}
