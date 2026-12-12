package com.mdibrahim.mnotes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {

    public static final String VERSION = "1.0.2";
    static final String PREFIX = "mnotes-android-v";
    static final int EXPORT = 4101, IMPORT = 4102;

    public Store store;
    public Lock lock;
    public SharedPreferences prefs;
    public Vibrator vib;
    public final Handler ui = new Handler(Looper.getMainLooper());
    FrameLayout stack;
    ArrayList<View> screens = new ArrayList<View>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("mnotes", MODE_PRIVATE);
        Palette.dark = prefs.getBoolean("dark", true);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        store = new Store(this);
        lock = new Lock(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Palette.bg());
        stack = new FrameLayout(this);
        root.addView(stack, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        applySystemBars();
        showHome(false);
    }

    // ---------------- system bars / theme ----------------

    public void applySystemBars() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Palette.bar());
        w.setNavigationBarColor(Palette.bg());
        int flags = 0;
        if (!Palette.dark) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        w.getDecorView().setSystemUiVisibility(flags);
    }

    public void setDark(boolean dark) {
        Palette.dark = dark;
        prefs.edit().putBoolean("dark", dark).apply();
        applySystemBars();
        getWindow().getDecorView().setBackgroundColor(Palette.bg());
        showHome(true);
    }

    // ---------------- navigation ----------------

    public void showHome(boolean animate) {
        HomeScreen h = new HomeScreen(this);
        show(h.build(), animate);
    }

    /** Replace the whole stack with one screen. */
    public void show(View v, boolean animate) {
        stack.removeAllViews();
        screens.clear();
        screens.add(v);
        stack.addView(v, new FrameLayout.LayoutParams(-1, -1));
        if (animate && UI.anim) {
            v.setAlpha(0f);
            v.setTranslationY(UI.dp(this, 14));
            v.animate().alpha(1f).translationY(0f).setDuration(280)
                    .setInterpolator(new DecelerateInterpolator(1.4f)).start();
        }
    }

    /** Push a screen on top, sliding in from the right. */
    public void push(final View v, Runnable rebuild) {
        if (rebuild != null) v.setTag(rebuild);
        screens.add(v);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
        stack.addView(v, lp);
        if (!UI.anim) return;
        v.setTranslationX(getResources().getDisplayMetrics().widthPixels * 0.22f);
        v.setAlpha(0f);
        v.animate().translationX(0f).alpha(1f).setDuration(260)
                .setInterpolator(new DecelerateInterpolator(1.5f)).start();
    }

    /** Swap the current screen for a freshly built one, with no animation. */
    public void replaceTop(View v) {
        if (screens.isEmpty()) { show(v, false); return; }
        View top = screens.remove(screens.size() - 1);
        stack.removeView(top);
        screens.add(v);
        stack.addView(v, new FrameLayout.LayoutParams(-1, -1));
    }

    public boolean pop() {
        if (screens.size() <= 1) return false;
        final View top = screens.remove(screens.size() - 1);
        top.animate().translationX(getResources().getDisplayMetrics().widthPixels * 0.18f)
                .alpha(0f).setDuration(200).setInterpolator(new DecelerateInterpolator(1.6f))
                .withEndAction(new Runnable() {
                    public void run() { stack.removeView(top); }
                }).start();
        return true;
    }

    @Override public void onBackPressed() {
        if (!pop()) super.onBackPressed();
    }

    @Override protected void onStop() {
        super.onStop();
        lock.lock();   // leaving the app locks the important data again
        Fp.cancel();
    }

    @Override protected void onPause() {
        super.onPause();
        if (lock.isUnlocked() && lock.plain() != null) lock.save(lock.plain());
    }

    // ---------------- shared ui ----------------

    public LinearLayout header(String title, int actionIcon, View.OnClickListener action) {
        LinearLayout bar = UI.row(this);
        bar.setBackgroundColor(Palette.bar());
        UI.pad(bar, 6, 8, 6, 8);
        LinearLayout back = UI.row(this);
        back.setGravity(Gravity.CENTER);
        back.setBackground(UI.ripple(Color.TRANSPARENT, UI.ip(this, 20), Palette.alpha(0xFFFFFFFF, 0.14f)));
        back.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(this, 44), UI.ip(this, 44)));
        back.addView(new Icon(this, Icon.BACK, Palette.onBar(), 21));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (!pop()) showHome(true); }
        });
        UI.press(back);
        bar.addView(back);
        TextView t = UI.text(this, title, 18, Palette.onBar(), UI.MED);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = UI.ip(this, 6);
        t.setLayoutParams(lp);
        t.setMaxLines(1);
        bar.addView(t);
        if (actionIcon >= 0 && action != null) {
            LinearLayout act = UI.row(this);
            act.setGravity(Gravity.CENTER);
            act.setBackground(UI.ripple(Color.TRANSPARENT, UI.ip(this, 20), Palette.alpha(0xFFFFFFFF, 0.16f)));
            act.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(this, 44), UI.ip(this, 44)));
            act.addView(new Icon(this, actionIcon, Palette.onBar(), 21));
            act.setOnClickListener(action);
            UI.press(act);
            bar.addView(act);
        } else {
            View sp = new View(this);
            sp.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(this, 10), 1));
            bar.addView(sp);
        }
        return bar;
    }

    public void openUrl(String url) {
        try {
            String u = url.trim();
            if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
        } catch (Exception e) {
            UI.toast(this, "No browser found for this link.");
        }
    }

    public void shareText(String text) {
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(i, "Share with"));
        } catch (Exception e) {
            UI.toast(this, "Could not open the share menu.");
        }
    }

    public void copyText(String label, String text) {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text));
            UI.toast(this, "Copied");
            buzz(12);
        } catch (Exception e) {
            UI.toast(this, "Could not copy");
        }
    }

    public void buzz(int ms) {
        try {
            if (vib != null && vib.hasVibrator())
                vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Throwable ignored) {}
    }

    public void confirm(String title, String message, String okLabel, final Runnable onOk) {
        final android.app.Dialog d = UI.center(this, new FrameLayout(this));
        LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, title));
        body.addView(UI.spacer(this, 8));
        body.addView(UI.dialogText(this, message));
        LinearLayout btns = UI.dialogButtons(this);
        TextView cancel = UI.flatButton(this, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { d.dismiss(); } });
        TextView ok = UI.flatButton(this, okLabel, Palette.accent());
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); if (onOk != null) onOk.run(); }
        });
        btns.addView(cancel);
        btns.addView(ok);
        body.addView(btns);
        ((FrameLayout) d.findViewById(android.R.id.content)).removeAllViews();
        ((FrameLayout) d.findViewById(android.R.id.content)).addView(body);
        d.show();
    }

    public interface TextCallback { void onText(String text); }

    public void prompt(String title, String hint, String initial, boolean multi, final TextCallback cb) {
        final android.app.Dialog d = UI.center(this, new FrameLayout(this));
        LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, title));
        body.addView(UI.spacer(this, 12));
        final EditText e = UI.input(this, hint, multi, false);
        e.setText(initial == null ? "" : initial);
        if (initial != null) e.setSelection(e.getText().length());
        body.addView(e);
        LinearLayout btns = UI.dialogButtons(this);
        TextView cancel = UI.flatButton(this, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { d.dismiss(); } });
        TextView ok = UI.flatButton(this, "Save", Palette.accent());
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String s = e.getText().toString();
                d.dismiss();
                cb.onText(s);
            }
        });
        btns.addView(cancel);
        btns.addView(ok);
        body.addView(btns);
        FrameLayout content = (FrameLayout) d.findViewById(android.R.id.content);
        content.removeAllViews();
        content.addView(body);
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        e.requestFocus();
    }

    // ---------------- settings ----------------

    public void openSettings() {
        final android.app.Dialog d = UI.sheet(this, new FrameLayout(this));
        LinearLayout body = UI.col(this);
        UI.pad(body, 20, 18, 20, 26);

        View grab = new View(this);
        grab.setBackground(UI.round(Palette.line(), UI.dp(this, 3)));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(UI.ip(this, 38), UI.ip(this, 4));
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        grab.setLayoutParams(glp);
        body.addView(grab);
        body.addView(UI.spacer(this, 16));

        TextView t = UI.text(this, "Settings", 20, Palette.ink(), UI.MED);
        body.addView(t);
        body.addView(UI.spacer(this, 14));

        // dark mode row
        LinearLayout row = UI.row(this);
        row.setBackground(UI.ripple(Palette.surf2(), UI.ip(this, 16), Palette.alpha(Palette.accent(), 0.10f)));
        UI.pad(row, 14, 12, 14, 12);
        row.addView(new Icon(this, Palette.dark ? Icon.MOON : Icon.SUN, Palette.accent(), 20));
        TextView lbl = UI.text(this, Palette.dark ? "Dark mode" : "Normal mode", 15, Palette.ink(), UI.MED);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, -2, 1f);
        llp.leftMargin = UI.ip(this, 12);
        lbl.setLayoutParams(llp);
        row.addView(lbl);
        final android.widget.Switch sw = new android.widget.Switch(this);
        sw.setChecked(Palette.dark);
        sw.setClickable(false);
        row.addView(sw);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); setDark(!Palette.dark); }
        });
        body.addView(row);
        body.addView(UI.spacer(this, 8));

        body.addView(settingsRow(d, Icon.DOWNLOAD, "Export backup", "One file with everything, to keep or move to a new phone",
                new Runnable() { public void run() { exportBackup(); } }));
        body.addView(UI.spacer(this, 8));
        body.addView(settingsRow(d, Icon.UPLOAD, "Import backup", "Restore from a backup file",
                new Runnable() { public void run() { importBackup(); } }));
        body.addView(UI.spacer(this, 8));
        body.addView(settingsRow(d, Icon.REFRESH, "Check for updates", "Version " + VERSION,
                new Runnable() { public void run() { checkUpdate(true); } }));
        body.addView(UI.spacer(this, 8));
        body.addView(settingsRow(d, Icon.INFO, "About M Notes", "Offline. No account, no tracking.",
                new Runnable() { public void run() { about(); } }));

        body.addView(UI.spacer(this, 18));
        LinearLayout credit = creditBlock();
        credit.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        body.addView(credit);

        FrameLayout content = (FrameLayout) d.findViewById(android.R.id.content);
        content.removeAllViews();
        content.addView(body);
        d.show();
    }

    LinearLayout settingsRow(final android.app.Dialog d, int icon, String title, String sub, final Runnable action) {
        LinearLayout row = UI.row(this);
        row.setBackground(UI.ripple(Palette.surf2(), UI.ip(this, 16), Palette.alpha(Palette.accent(), 0.10f)));
        UI.pad(row, 14, 13, 14, 13);
        row.addView(new Icon(this, icon, Palette.gold(), 20));
        LinearLayout col = UI.col(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1f);
        clp.leftMargin = UI.ip(this, 12);
        col.setLayoutParams(clp);
        col.addView(UI.text(this, title, 15, Palette.ink(), UI.MED));
        col.addView(UI.spacer(this, 3));
        col.addView(UI.text(this, sub, 12, Palette.sub(), UI.REG));
        row.addView(col);
        row.addView(new Icon(this, Icon.CHEV, Palette.sub(), 16));
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); action.run(); }
        });
        UI.press(row);
        return row;
    }

    /** His credit line. Text only: the M Recorder lockup is not this app's mark. */
    public LinearLayout creditBlock() {
        LinearLayout c = UI.col(this);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView a = UI.text(this, "Designed by Mohamed Ibrahim", 12, Palette.sub(), UI.MED);
        c.addView(a);
        c.addView(UI.spacer(this, 3));
        TextView b = UI.text(this, "© 2027 All rights reserved", 11, Palette.alpha(Palette.sub(), 0.85f), UI.REG);
        c.addView(b);
        c.addView(UI.spacer(this, 3));
        c.addView(UI.text(this, "v" + VERSION, 11, Palette.alpha(Palette.sub(), 0.7f), UI.REG));
        return c;
    }

    void about() {
        android.app.Dialog d = UI.center(this, new FrameLayout(this));
        LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, "M Notes"));
        body.addView(UI.spacer(this, 8));
        body.addView(UI.dialogText(this, "Everything you write stays on this phone. No account, no ads, no tracking. "
                + "The network is used only when you tap Check for updates."));
        body.addView(UI.spacer(this, 16));
        LinearLayout credit = creditBlock();
        body.addView(credit);
        body.addView(UI.spacer(this, 10));
        LinearLayout btns = UI.dialogButtons(this);
        TextView ok = UI.flatButton(this, "Close", Palette.accent());
        ok.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { } });
        final android.app.Dialog dd = d;
        ok.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { dd.dismiss(); } });
        btns.addView(ok);
        body.addView(btns);
        FrameLayout content = (FrameLayout) d.findViewById(android.R.id.content);
        content.removeAllViews();
        content.addView(body);
        d.show();
    }

    // ---------------- backup ----------------

    public void exportBackup() {
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, "m-notes-backup-" + android.text.format.DateFormat.format("yyyy-MM-dd", System.currentTimeMillis()) + ".json");
            startActivityForResult(i, EXPORT);
        } catch (Exception e) {
            UI.toast(this, "No file picker on this phone.");
        }
    }

    public void importBackup() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, IMPORT);
        } catch (Exception e) {
            UI.toast(this, "No file picker on this phone.");
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == EXPORT) {
            try {
                OutputStream out = getContentResolver().openOutputStream(uri);
                out.write(store.backup().toString(2).getBytes("UTF-8"));
                out.close();
                UI.toast(this, "Backup saved");
                buzz(20);
            } catch (Exception e) {
                UI.toast(this, "Could not save the backup");
            }
        } else if (req == IMPORT) {
            try {
                InputStream in = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int r;
                while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
                in.close();
                final JSONObject o = new JSONObject(bos.toString("UTF-8"));
                if (!"M Notes".equals(o.optString("app"))) {
                    UI.toast(this, "That file is not an M Notes backup");
                    return;
                }
                confirm("Import backup", "This replaces everything in the app with the backup. Continue?",
                        "Import", new Runnable() {
                            public void run() {
                                if (store.restore(o)) {
                                    lock = new Lock(MainActivity.this);
                                    UI.toast(MainActivity.this, "Backup restored");
                                    showHome(true);
                                } else {
                                    UI.toast(MainActivity.this, "Could not read that backup");
                                }
                            }
                        });
            } catch (Exception e) {
                UI.toast(this, "Could not read that file");
            }
        }
    }

    // ---------------- updates ----------------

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

    public void checkUpdate(final boolean tellIfLatest) {
        final android.app.Dialog wait = UI.center(this, new FrameLayout(this));
        LinearLayout wb = UI.dialogBody(this);
        wb.addView(UI.dialogTitle(this, "Checking for updates"));
        wb.addView(UI.spacer(this, 14));
        ProgressBar pb = new ProgressBar(this);
        wb.addView(pb);
        FrameLayout wc = (FrameLayout) wait.findViewById(android.R.id.content);
        wc.removeAllViews();
        wc.addView(wb);
        if (tellIfLatest) wait.show();

        new Thread(new Runnable() {
            public void run() {
                String latest = null, apk = null;
                try {
                    HttpsURLConnection c = (HttpsURLConnection) new URL(
                            "https://api.github.com/repos/pcpulse-app/pcpulse/releases?per_page=60").openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(8000);
                    c.setRequestProperty("User-Agent", "mnotes");
                    if (c.getResponseCode() == 200) {
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        InputStream in = c.getInputStream();
                        byte[] buf = new byte[8192];
                        int r;
                        while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
                        JSONArray arr = new JSONArray(bos.toString("UTF-8"));
                        for (int k = 0; k < arr.length(); k++) {
                            JSONObject j = arr.getJSONObject(k);
                            String tag = j.optString("tag_name");
                            if (!tag.startsWith(PREFIX) || j.optBoolean("draft")) continue;
                            String ver = tag.substring(PREFIX.length());
                            JSONArray as = j.optJSONArray("assets");
                            String found = null;
                            if (as != null) for (int i = 0; i < as.length(); i++) {
                                JSONObject o = as.getJSONObject(i);
                                if (o.optString("name").toLowerCase(Locale.US).endsWith(".apk"))
                                    found = o.optString("browser_download_url");
                            }
                            if (found != null && (latest == null || newer(ver, latest))) {
                                latest = ver;
                                apk = found;
                            }
                        }
                    }
                } catch (Exception ignored) {
                    latest = null;
                }
                final String fLatest = latest, fApk = apk;
                ui.post(new Runnable() {
                    public void run() {
                        wait.dismiss();
                        if (fLatest == null) {
                            if (tellIfLatest) UI.toast(MainActivity.this, "Could not check. Are you online?");
                            return;
                        }
                        if (newer(fLatest, VERSION) && fApk != null) {
                            confirm("Update " + fLatest, "Download the new version and install it over this one?",
                                    "Update now", new Runnable() {
                                        public void run() { downloadAndInstall(fApk); }
                                    });
                        } else if (tellIfLatest) {
                            UI.toast(MainActivity.this, "You are on the latest version");
                        }
                    }
                });
            }
        }, "update").start();
    }

    void downloadAndInstall(final String url) {
        final android.app.Dialog d = UI.center(this, new FrameLayout(this));
        LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, "Downloading update"));
        body.addView(UI.spacer(this, 14));
        body.addView(new ProgressBar(this));
        FrameLayout c = (FrameLayout) d.findViewById(android.R.id.content);
        c.removeAllViews();
        c.addView(body);
        d.show();
        new Thread(new Runnable() {
            public void run() {
                boolean ok = false;
                try {
                    File f = new File(getCacheDir(), "update.apk");
                    HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
                    c.setInstanceFollowRedirects(true);
                    c.setConnectTimeout(10000);
                    c.setReadTimeout(30000);
                    c.setRequestProperty("User-Agent", "mnotes");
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
                ui.post(new Runnable() {
                    public void run() {
                        d.dismiss();
                        if (!fok) { UI.toast(MainActivity.this, "Download failed. Try again."); return; }
                        try {
                            if (!getPackageManager().canRequestPackageInstalls()) {
                                UI.toast(MainActivity.this, "Allow installs from M Notes, then try again");
                                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + getPackageName())));
                                return;
                            }
                            Intent i = new Intent(Intent.ACTION_VIEW);
                            i.setDataAndType(Uri.parse("content://com.mdibrahim.mnotes.apk/update.apk"),
                                    "application/vnd.android.package-archive");
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } catch (Exception e) {
                            UI.toast(MainActivity.this, "Could not open the installer");
                        }
                    }
                });
            }
        }, "download").start();
    }
}
