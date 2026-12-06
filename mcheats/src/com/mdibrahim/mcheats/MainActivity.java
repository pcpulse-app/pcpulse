package com.mdibrahim.mcheats;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {

    static final String VERSION = "1.0.0";
    static final String TAG_PREFIX = "mcheats-android-v";
    static final String REPO = "pcpulse-app/pcpulse";

    static final int RED = Color.rgb(148, 0, 0);
    static final int WHITE = Color.WHITE;
    static final int MUTED = Color.rgb(154, 154, 154);
    static final int ROW_BG = Color.rgb(20, 0, 0);
    static final int ROW_LINE = Color.rgb(74, 0, 0);

    static class Game {
        String id, name, console;
        List<String[]> codes = new ArrayList<String[]>();
    }

    private final List<Game> games = new ArrayList<Game>();
    private LinearLayout headerBig, headerSmall, contentBox;
    private View selectBox;
    private TextView gameTitle, updateBtn, versionText;
    private ScrollView contentScroll;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Game current;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        headerBig = (LinearLayout) findViewById(R.id.headerBig);
        headerSmall = (LinearLayout) findViewById(R.id.headerSmall);
        contentBox = (LinearLayout) findViewById(R.id.contentBox);
        contentScroll = (ScrollView) findViewById(R.id.contentScroll);
        selectBox = findViewById(R.id.selectBox);
        gameTitle = (TextView) findViewById(R.id.gameTitle);
        updateBtn = (TextView) findViewById(R.id.updateBtn);
        versionText = (TextView) findViewById(R.id.versionText);
        versionText.setText("Version " + VERSION);

        loadData();

        selectBox.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showGamePicker(); }
        });
        findViewById(R.id.backBtn).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showHome(); }
        });
        updateBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doCheck(true); }
        });

        showHome();
    }

    // ---------------- data ----------------

    private void loadData() {
        try {
            InputStream in = getAssets().open("cheats.json");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
            in.close();
            JSONObject root = new JSONObject(bos.toString("UTF-8"));
            JSONArray arr = root.getJSONArray("games");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Game g = new Game();
                g.id = o.getString("id");
                g.name = o.getString("name");
                g.console = o.optString("console", "");
                JSONArray cs = o.getJSONArray("codes");
                for (int k = 0; k < cs.length(); k++) {
                    JSONArray pair = cs.getJSONArray(k);
                    g.codes.add(new String[]{pair.getString(0), pair.getString(1)});
                }
                if (!g.codes.isEmpty()) games.add(g);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Could not load the cheat sheets.", Toast.LENGTH_LONG).show();
        }
    }

    // ---------------- screens ----------------

    private void showHome() {
        current = null;
        headerBig.setVisibility(View.VISIBLE);
        headerSmall.setVisibility(View.GONE);
        selectBox.setVisibility(View.VISIBLE);
        contentBox.removeAllViews();

        int total = 0;
        for (Game g : games) total += g.codes.size();

        TextView count = new TextView(this);
        count.setText(games.size() + " games  ·  " + total + " cheat codes");
        count.setTextColor(WHITE);
        count.setTextSize(14f);
        count.setTypeface(Typeface.DEFAULT_BOLD);
        count.setGravity(Gravity.CENTER);
        count.setPadding(0, dp(6), 0, 0);
        contentBox.addView(count);

        TextView hint = new TextView(this);
        hint.setText("Tap Select Game to open a game's cheat sheet. Everything works offline.");
        hint.setTextColor(MUTED);
        hint.setTextSize(13f);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(10), dp(10), dp(10), 0);
        contentBox.addView(hint);

        contentScroll.scrollTo(0, 0);
    }

    private void showGamePicker() {
        final String[] names = new String[games.size()];
        for (int i = 0; i < games.size(); i++) {
            Game g = games.get(i);
            names[i] = g.name + "   (" + g.codes.size() + ")";
        }
        new AlertDialog.Builder(this)
                .setTitle("Select Game")
                .setItems(names, (d, which) -> openGame(games.get(which)))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openGame(Game g) {
        current = g;
        headerBig.setVisibility(View.GONE);
        headerSmall.setVisibility(View.VISIBLE);
        selectBox.setVisibility(View.GONE);
        gameTitle.setText(g.name);
        contentBox.removeAllViews();

        if (g.console != null && !g.console.isEmpty()) {
            LinearLayout note = new LinearLayout(this);
            note.setOrientation(LinearLayout.VERTICAL);
            note.setBackgroundResource(R.drawable.bg_note);
            note.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.bottomMargin = dp(10);
            note.setLayoutParams(nlp);
            note.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

            TextView label = new TextView(this);
            label.setText("طريقة الكتابة");
            label.setTextColor(RED);
            label.setTextSize(11f);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setGravity(Gravity.RIGHT);
            note.addView(label);

            TextView body = new TextView(this);
            body.setText(g.console);
            body.setTextColor(WHITE);
            body.setTextSize(13.5f);
            body.setGravity(Gravity.RIGHT);
            body.setTextDirection(View.TEXT_DIRECTION_RTL);
            body.setLineSpacing(0f, 1.25f);
            body.setPadding(0, dp(4), 0, 0);
            note.addView(body);

            contentBox.addView(note);
        }

        contentBox.addView(makeHeaderRow());
        for (int i = 0; i < g.codes.size(); i++) {
            contentBox.addView(makeCodeRow(g.codes.get(i), i));
        }
        contentScroll.scrollTo(0, 0);
    }

    private View makeHeaderRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundResource(R.drawable.bg_head);
        row.setPadding(dp(10), dp(9), dp(10), dp(9));

        TextView code = new TextView(this);
        code.setText("CODE");
        code.setTextColor(WHITE);
        code.setTextSize(11.5f);
        code.setTypeface(Typeface.DEFAULT_BOLD);
        code.setLetterSpacing(0.08f);
        code.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.44f));

        TextView fn = new TextView(this);
        fn.setText("FUNCTION");
        fn.setTextColor(WHITE);
        fn.setTextSize(11.5f);
        fn.setTypeface(Typeface.DEFAULT_BOLD);
        fn.setLetterSpacing(0.08f);
        fn.setGravity(Gravity.RIGHT);
        fn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.56f));

        row.addView(code);
        row.addView(fn);
        return row;
    }

    private View makeCodeRow(String[] pair, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundColor(index % 2 == 0 ? ROW_BG : Color.BLACK);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.addView(row);

        TextView code = new TextView(this);
        code.setText(pair[0]);
        code.setTextColor(WHITE);
        code.setTextSize(12.5f);
        code.setTypeface(Typeface.MONOSPACE);
        code.setTextIsSelectable(true);
        code.setLineSpacing(0f, 1.15f);
        code.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.44f));

        TextView fn = new TextView(this);
        fn.setText(pair[1]);
        fn.setTextColor(WHITE);
        fn.setTextSize(13f);
        fn.setGravity(Gravity.RIGHT);
        fn.setTextDirection(View.TEXT_DIRECTION_RTL);
        fn.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        fn.setLineSpacing(0f, 1.2f);
        fn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.56f));

        row.addView(code);
        row.addView(fn);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(row);

        View line = new View(this);
        line.setBackgroundColor(ROW_LINE);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        line.setLayoutParams(llp);
        box.addView(line);
        return box;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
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

    private static String fetch(String url) throws Exception {
        HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "mcheats");
        c.setRequestProperty("Accept", "application/vnd.github+json");
        int code = c.getResponseCode();
        if (code != 200) return null;
        InputStream in = c.getInputStream();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
        in.close();
        return bos.toString("UTF-8");
    }

    void doCheck(final boolean manual) {
        if (manual) updateBtn.setText("Checking...");
        new Thread(() -> {
            String latest = null, apk = null;
            String err = null;
            try {
                String refs = fetch("https://api.github.com/repos/" + REPO + "/git/matching-refs/tags/" + TAG_PREFIX);
                if (refs != null) {
                    JSONArray arr = new JSONArray(refs);
                    for (int i = 0; i < arr.length(); i++) {
                        String ref = arr.getJSONObject(i).optString("ref", "");
                        int p = ref.indexOf(TAG_PREFIX);
                        if (p < 0) continue;
                        String ver = ref.substring(p + TAG_PREFIX.length());
                        if (ver.isEmpty()) continue;
                        if (latest == null || newer(ver, latest)) latest = ver;
                    }
                }
                if (latest != null) {
                    String rel = fetch("https://api.github.com/repos/" + REPO + "/releases/tags/" + TAG_PREFIX + latest);
                    if (rel != null) {
                        JSONObject j = new JSONObject(rel);
                        JSONArray as = j.optJSONArray("assets");
                        if (as != null) for (int i = 0; i < as.length(); i++) {
                            JSONObject o = as.getJSONObject(i);
                            if (o.optString("name").toLowerCase(Locale.US).endsWith(".apk"))
                                apk = o.optString("browser_download_url");
                        }
                    }
                    if (apk == null) latest = null;
                }
            } catch (Exception e) {
                err = e.getClass().getSimpleName();
            }
            final String fLatest = latest, fApk = apk, fErr = err;
            ui.post(() -> {
                updateBtn.setText("Update");
                if (fLatest != null && newer(fLatest, VERSION) && fApk != null) {
                    new AlertDialog.Builder(this)
                            .setTitle("New version v" + fLatest)
                            .setMessage("New games and cheat codes are available.\nIt will download and open the installer.")
                            .setPositiveButton("Update Now", (x, y) -> downloadAndInstall(fApk))
                            .setNegativeButton("Later", null)
                            .show();
                } else if (manual) {
                    String msg = (fLatest == null)
                            ? "Could not check for updates. Check your internet connection and try again."
                            : "You are on the latest version (v" + VERSION + ").";
                    new AlertDialog.Builder(this)
                            .setTitle("Update")
                            .setMessage(msg)
                            .setPositiveButton("OK", null)
                            .show();
                }
            });
        }, "update").start();
    }

    void downloadAndInstall(final String url) {
        final AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("Downloading update...")
                .setView(new ProgressBar(this))
                .setCancelable(false)
                .create();
        d.show();
        new Thread(() -> {
            boolean ok = false;
            try {
                java.io.File f = new java.io.File(getCacheDir(), "update.apk");
                HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(10000);
                c.setReadTimeout(60000);
                c.setRequestProperty("User-Agent", "mcheats");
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
                if (fok) {
                    try {
                        Intent i = new Intent(Intent.ACTION_VIEW);
                        i.setDataAndType(Uri.parse("content://com.mdibrahim.mcheats.apk/update.apk"),
                                "application/vnd.android.package-archive");
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                    } catch (Exception e) {
                        new AlertDialog.Builder(this).setMessage("Could not open the installer: " + e.getMessage())
                                .setPositiveButton("OK", null).show();
                    }
                } else {
                    new AlertDialog.Builder(this).setMessage("The update could not be downloaded. Try again later.")
                            .setPositiveButton("OK", null).show();
                }
            });
        }, "download").start();
    }
}
