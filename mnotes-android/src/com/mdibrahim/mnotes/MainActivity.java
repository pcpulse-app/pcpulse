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
import android.widget.ScrollView;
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

    public static final String VERSION = "1.0.11";
    static final String PREFIX = "mnotes-android-v";
    static final int EXPORT = 4101, IMPORT = 4102;

    public Store store;
    public Lock lock;
    public Lock medLock;
    public Lock adultLock;
    private int adultTaps = 0;
    private long adultTapAt = 0;
    private ArrayList<Store.Item> adultWorking;
    private ArrayList<Store.Folder> adultFolderWorking;
    private ArrayList<Store.Item> medWorking;
    private ArrayList<Store.Folder> medFolderWorking;
    public SharedPreferences prefs;
    public Vibrator vib;
    public final Handler ui = new Handler(Looper.getMainLooper());
    FrameLayout stack;
    FrameLayout overlay;
    ArrayList<View> screens = new ArrayList<View>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("mnotes", MODE_PRIVATE);
        Palette.dark = prefs.getBoolean("dark", true);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        store = new Store(this);
        lock = new Lock(this);
        medLock = new Lock(this, "medicines-locked.json");
        adultLock = new Lock(this, "adult-locked.json");
        store.medLocked = prefs.getBoolean("medLocked", false);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Palette.bg());
        stack = new FrameLayout(this);
        root.addView(stack, new FrameLayout.LayoutParams(-1, -1));
        overlay = new FrameLayout(this);
        overlay.setVisibility(View.GONE);
        overlay.setClickable(true);
        root.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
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
        if (overlayOpen()) { closeOverlay(); return; }
        if (!pop()) super.onBackPressed();
    }

    @Override protected void onStop() {
        super.onStop();
        lock.lock();      // leaving the app locks the protected sections again
        medLock.lock();
        adultLock.lock();
        resetMed();
        resetAdult();
        Fp.cancel();
    }

    @Override protected void onPause() {
        super.onPause();
        if (lock.isUnlocked() && lock.plain() != null) lock.save(lock.plain());
        if (medLock.isUnlocked() && medLock.plain() != null) saveMed();
    }

    // ---------------- the 18+ section: always locked ----------------

    public void resetAdult() {
        adultWorking = null;
        adultFolderWorking = null;
    }

    public boolean adultReady() { return adultLock.hasPassword(); }

    public ArrayList<Store.Item> adultItems() {
        if (adultWorking == null) {
            adultWorking = (adultLock.isUnlocked() && adultLock.plain() != null)
                    ? Store.itemsFrom(adultLock.plain().optJSONArray("items")) : new ArrayList<Store.Item>();
        }
        return adultWorking;
    }

    public ArrayList<Store.Folder> adultFolders() {
        if (adultFolderWorking == null) {
            adultFolderWorking = (adultLock.isUnlocked() && adultLock.plain() != null)
                    ? Store.foldersFrom(adultLock.plain().optJSONArray("folders")) : new ArrayList<Store.Folder>();
        }
        return adultFolderWorking;
    }

    public void saveAdult() {
        if (!adultLock.isUnlocked()) return;
        JSONObject o = new JSONObject();
        try {
            o.put("items", Store.itemsJson(adultItems()));
            o.put("folders", Store.foldersJson(adultFolders()));
        } catch (Exception ignored) {}
        adultLock.save(o);
    }

    /** First use: the section cannot exist unlocked, so it starts by setting the password. */
    public void setupAdultLock() {
        final boolean has = lock.hasPassword();
        final LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, "Set up the 18+ section"));
        body.addView(UI.spacer(this, 10));
        body.addView(UI.dialogText(this, has
                ? "Enter the password you use for Important data. This section is locked from the start and opens only with it."
                : "Choose a password. This section is locked from the start, and it will also protect Important data."));
        body.addView(UI.spacer(this, 14));
        final EditText pw = UI.input(this, "Password", false, true);
        body.addView(pw);
        final EditText pw2 = UI.input(this, "Repeat password", false, true);
        if (!has) {
            body.addView(UI.spacer(this, 10));
            body.addView(pw2);
            body.addView(Pad.forPassword(this, pw, pw2));
        } else {
            body.addView(Pad.forPassword(this, pw));
        }
        LinearLayout btns = UI.dialogButtons(this);
        TextView cancel = UI.flatButton(this, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { closeOverlay(); } });
        TextView ok = UI.flatButton(this, "Turn on", Palette.accent());
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String p = pw.getText().toString();
                if (p.length() < 4) { UI.shake(pw); UI.toast(MainActivity.this, "Use at least 4 characters"); return; }
                if (!has) {
                    if (!p.equals(pw2.getText().toString())) {
                        UI.shake(pw2); UI.toast(MainActivity.this, "The two passwords do not match"); return;
                    }
                    if (!lock.create(p, "")) { UI.toast(MainActivity.this, "Could not set the password"); return; }
                } else if (!lock.unlock(p)) {
                    UI.shake(pw); UI.toast(MainActivity.this, "Wrong password"); return;
                }
                if (!adultLock.create(p, "")) { UI.toast(MainActivity.this, "Could not set it up"); return; }
                resetAdult();
                closeOverlayNow();
                UI.toast(MainActivity.this, "The 18+ section is ready and locked");
                buzz(20);
                push(new AdultScreen(MainActivity.this).build(), null);
            }
        });
        btns.addView(cancel);
        btns.addView(ok);
        body.addView(btns);
        showCenter(body);
    }

    public void unlockAdult(final Runnable then) {
        final LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, "18+ section"));
        body.addView(UI.spacer(this, 10));
        body.addView(UI.dialogText(this, "Private to you. Enter your password to open it."));
        body.addView(UI.spacer(this, 14));
        final EditText pw = UI.input(this, "Password", false, true);
        body.addView(pw);
        body.addView(Pad.forPassword(this, pw));
        LinearLayout btns = UI.dialogButtons(this);
        TextView cancel = UI.flatButton(this, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { closeOverlay(); } });
        TextView ok = UI.flatButton(this, "Unlock", Palette.accent());
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (adultLock.unlock(pw.getText().toString())) {
                    resetAdult();
                    closeOverlayNow();
                    buzz(16);
                    if (then != null) then.run();
                } else {
                    UI.shake(pw);
                    buzz(40);
                    UI.toast(MainActivity.this, "Wrong password");
                }
            }
        });
        btns.addView(cancel);
        btns.addView(ok);
        body.addView(btns);
        showCenter(body);
    }

    // ---------------- medicines and treatment ----------------

    public boolean medLocked() { return prefs.getBoolean("medLocked", false); }

    public void resetMed() {
        medWorking = null;
        medFolderWorking = null;
    }

    /** Medicines are plain notes until he turns the lock on; then they only exist encrypted. */
    public ArrayList<Store.Item> medItems() {
        if (!medLocked()) return store.medicines;
        if (medWorking == null) {
            medWorking = (medLock.isUnlocked() && medLock.plain() != null)
                    ? Store.itemsFrom(medLock.plain().optJSONArray("items")) : new ArrayList<Store.Item>();
        }
        return medWorking;
    }

    public ArrayList<Store.Folder> medFolders() {
        if (!medLocked()) return store.foldersOf("medicines");
        if (medFolderWorking == null) {
            medFolderWorking = (medLock.isUnlocked() && medLock.plain() != null)
                    ? Store.foldersFrom(medLock.plain().optJSONArray("folders")) : new ArrayList<Store.Folder>();
        }
        return medFolderWorking;
    }

    public void saveMed() {
        if (!medLocked()) { store.saveMedicines(); return; }
        JSONObject o = new JSONObject();
        try {
            o.put("items", Store.itemsJson(medItems()));
            o.put("folders", Store.foldersJson(medFolders()));
        } catch (Exception ignored) {}
        medLock.save(o);
    }

    public void setupMedLock() {
        final boolean has = lock.hasPassword();
        final LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, "Lock medicines and treatment"));
        body.addView(UI.spacer(this, 10));
        body.addView(UI.dialogText(this, has
                ? "Enter the password you use for Important data. The medicines section will only open with it."
                : "Choose a password. It will protect this section, and Important data too."));
        body.addView(UI.spacer(this, 14));
        final EditText pw = UI.input(this, "Password", false, true);
        body.addView(pw);
        final EditText pw2 = UI.input(this, "Repeat password", false, true);
        if (!has) {
            body.addView(UI.spacer(this, 10));
            body.addView(pw2);
            body.addView(Pad.forPassword(this, pw, pw2));
        } else {
            body.addView(Pad.forPassword(this, pw));
        }
        LinearLayout btns = UI.dialogButtons(this);
        TextView cancel = UI.flatButton(this, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { closeOverlay(); } });
        TextView ok = UI.flatButton(this, "Lock it", Palette.accent());
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String p = pw.getText().toString();
                if (p.length() < 4) { UI.shake(pw); UI.toast(MainActivity.this, "Use at least 4 characters"); return; }
                if (!has) {
                    if (!p.equals(pw2.getText().toString())) {
                        UI.shake(pw2); UI.toast(MainActivity.this, "The two passwords do not match"); return;
                    }
                    if (!lock.create(p, "")) { UI.toast(MainActivity.this, "Could not set the password"); return; }
                } else if (!lock.unlock(p)) {
                    UI.shake(pw); UI.toast(MainActivity.this, "Wrong password"); return;
                }
                if (!medLock.create(p, "")) { UI.toast(MainActivity.this, "Could not lock the section"); return; }
                ArrayList<Store.Item> keep = new ArrayList<Store.Item>(store.medicines);
                ArrayList<Store.Folder> keepF = new ArrayList<Store.Folder>(store.foldersOf("medicines"));
                JSONObject o = new JSONObject();
                try {
                    o.put("items", Store.itemsJson(keep));
                    o.put("folders", Store.foldersJson(keepF));
                } catch (Exception ignored) {}
                medLock.save(o);
                store.medicines.clear();
                store.foldersOf("medicines").clear();
                store.saveMedicines();
                prefs.edit().putBoolean("medLocked", true).apply();
                store.medLocked = true;
                resetMed();
                closeOverlayNow();
                UI.toast(MainActivity.this, "Medicines are locked now");
                buzz(20);
                showHome(true);
            }
        });
        btns.addView(cancel);
        btns.addView(ok);
        body.addView(btns);
        showCenter(body);
    }

    public void unlockMed() {
        final LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, "Medicines and treatment"));
        body.addView(UI.spacer(this, 10));
        body.addView(UI.dialogText(this, "This section is locked. Enter your password to open it."));
        body.addView(UI.spacer(this, 14));
        final EditText pw = UI.input(this, "Password", false, true);
        body.addView(pw);
        body.addView(Pad.forPassword(this, pw));
        LinearLayout btns = UI.dialogButtons(this);
        TextView cancel = UI.flatButton(this, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { closeOverlay(); } });
        TextView ok = UI.flatButton(this, "Unlock", Palette.accent());
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (medLock.unlock(pw.getText().toString())) {
                    resetMed();
                    closeOverlayNow();
                    buzz(16);
                    showHome(true);
                } else {
                    UI.shake(pw);
                    buzz(40);
                    UI.toast(MainActivity.this, "Wrong password");
                }
            }
        });
        btns.addView(cancel);
        btns.addView(ok);
        body.addView(btns);
        showCenter(body);
    }

    public void turnOffMedLock() {
        if (!medLock.isUnlocked()) { unlockMed(); return; }
        confirm("Remove the lock", "The medicines section goes back to normal notes on this phone, unlocked.",
                "Remove lock", new Runnable() {
                    public void run() {
                        ArrayList<Store.Item> items = medItems();
                        ArrayList<Store.Folder> fs = medFolders();
                        store.medicines.clear();
                        store.medicines.addAll(items);
                        store.foldersOf("medicines").clear();
                        store.foldersOf("medicines").addAll(fs);
                        store.saveMedicines();
                        medLock.wipe();
                        prefs.edit().putBoolean("medLocked", false).apply();
                        store.medLocked = false;
                        resetMed();
                        UI.toast(MainActivity.this, "The lock is off");
                        showHome(true);
                    }
                });
    }

    // ---------------- shared ui ----------------

    public LinearLayout header(String title, int actionIcon, View.OnClickListener action) {
        return header(title, actionIcon, action, -1, null);
    }

    public LinearLayout header(String title, int actionIcon, View.OnClickListener action,
                               int action2Icon, View.OnClickListener action2) {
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
        if (action2Icon >= 0 && action2 != null) {
            LinearLayout act2 = UI.row(this);
            act2.setGravity(Gravity.CENTER);
            act2.setBackground(UI.ripple(Color.TRANSPARENT, UI.ip(this, 20), Palette.alpha(0xFFFFFFFF, 0.16f)));
            act2.setLayoutParams(new LinearLayout.LayoutParams(UI.ip(this, 44), UI.ip(this, 44)));
            act2.addView(new Icon(this, action2Icon, Palette.onBar(), 21));
            act2.setOnClickListener(action2);
            UI.press(act2);
            bar.addView(act2);
        }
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

    // ---------------- overlays: opaque panels, solid scrim, smooth motion ----------------

    public static final int CENTER = 0, SHEET = 1, MENU = 2;

    public boolean overlayOpen() { return overlay.getChildCount() > 0; }

    /** Puts a panel on an opaque scrim: centred, sliding up from the bottom, or pinned to the row
     *  that opened it. The panel is fully opaque and the list behind it only dims. */
    public void showOverlay(final View panel, int mode, View anchor) {
        closeOverlayNow();
        final int scrimColor = 0xC0000000;
        View scrim = new View(this);
        scrim.setBackgroundColor(scrimColor);
        scrim.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { closeOverlay(); }
        });
        overlay.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        overlay.setVisibility(View.VISIBLE);
        overlay.setAlpha(1f);

        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        FrameLayout.LayoutParams lp;
        if (mode == MENU) {
            int pw = Math.min(UI.ip(this, 250), w - UI.ip(this, 32));
            panel.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int ph = panel.getMeasuredHeight();
            int[] loc = new int[2];
            anchor.getLocationInWindow(loc);
            int margin = UI.ip(this, 10);
            int top = loc[1] + anchor.getHeight() + margin;
            if (top + ph > h - UI.ip(this, 24)) top = Math.max(UI.ip(this, 24), loc[1] - ph - margin);
            int right = loc[0] + anchor.getWidth();
            int left = Math.max(UI.ip(this, 12), Math.min(right - pw, w - pw - UI.ip(this, 12)));
            lp = new FrameLayout.LayoutParams(pw, -2);
            lp.leftMargin = left;
            lp.topMargin = top;
            panel.setPivotX(pw);
            panel.setPivotY(0f);
            panel.setScaleX(0.90f);
            panel.setScaleY(0.90f);
            panel.setAlpha(0f);
            panel.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(190)
                    .setInterpolator(new DecelerateInterpolator(1.8f)).start();
        } else if (mode == SHEET) {
            lp = new FrameLayout.LayoutParams(-1, -2);
            lp.gravity = Gravity.BOTTOM;
            panel.setTranslationY(UI.dp(this, 60));
            panel.setAlpha(0.4f);
            panel.animate().translationY(0f).alpha(1f).setDuration(220)
                    .setInterpolator(new DecelerateInterpolator(1.5f)).start();
        } else {
            // a panel taller than the screen (the password pad makes that possible) scrolls instead of clipping
            int avail = h - UI.ip(this, 72);
            panel.measure(View.MeasureSpec.makeMeasureSpec(w - UI.ip(this, 44), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            if (panel.getMeasuredHeight() > avail) {
                ScrollView sc = new ScrollView(this);
                sc.setVerticalScrollBarEnabled(false);
                sc.addView(panel, new FrameLayout.LayoutParams(-1, -2));
                lp = new FrameLayout.LayoutParams(-1, avail);
                lp.gravity = Gravity.CENTER;
                lp.leftMargin = UI.ip(this, 22);
                lp.rightMargin = UI.ip(this, 22);
                panel.setScaleX(0.94f);
                panel.setScaleY(0.94f);
                panel.setAlpha(0f);
                panel.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(200)
                        .setInterpolator(new DecelerateInterpolator(1.7f)).start();
                overlay.addView(sc, lp);
                if (UI.anim) {
                    scrim.setAlpha(0f);
                    scrim.animate().alpha(1f).setDuration(180).start();
                } else {
                    scrim.setAlpha(1f);
                    panel.setAlpha(1f);
                    panel.setScaleX(1f);
                    panel.setScaleY(1f);
                }
                panel.setElevation(UI.dp(this, 12));
                return;
            }
            lp = new FrameLayout.LayoutParams(-1, -2);
            lp.gravity = Gravity.CENTER;
            lp.leftMargin = UI.ip(this, 22);
            lp.rightMargin = UI.ip(this, 22);
            panel.setScaleX(0.94f);
            panel.setScaleY(0.94f);
            panel.setAlpha(0f);
            panel.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(200)
                    .setInterpolator(new DecelerateInterpolator(1.7f)).start();
        }
        overlay.addView(panel, lp);
        if (UI.anim) {
            scrim.setAlpha(0f);
            scrim.animate().alpha(1f).setDuration(180).start();
        } else {
            scrim.setAlpha(1f);
            panel.setAlpha(1f);
            panel.setScaleX(1f);
            panel.setScaleY(1f);
            panel.setTranslationY(0f);
        }
        panel.setElevation(UI.dp(this, 12));
    }

    public void showSheet(View panel) { showOverlay(panel, SHEET, null); }

    public void showCenter(View panel) { showOverlay(panel, CENTER, null); }

    public void showMenu(View panel, View anchor) { showOverlay(panel, MENU, anchor); }

    public void closeOverlay() {
        if (!overlayOpen()) return;
        final View panel = overlay.getChildAt(overlay.getChildCount() - 1);
        View scrim = overlay.getChildAt(0);
        scrim.animate().alpha(0f).setDuration(160).start();
        panel.animate().alpha(0f).scaleX(0.97f).scaleY(0.97f).setDuration(140)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .withEndAction(new Runnable() {
                    public void run() { closeOverlayNow(); }
                }).start();
    }

    void closeOverlayNow() {
        overlay.animate().cancel();
        overlay.removeAllViews();
        overlay.setVisibility(View.GONE);
    }

    /** An opaque panel with the rounded shape every overlay uses. */
    /** The important data entries as they stand, a copy he can add to before saving. */
    public ArrayList<Store.Item> importantItems() {
        ArrayList<Store.Item> out = new ArrayList<Store.Item>();
        try {
            JSONObject p = lock.plain();
            if (p != null) out.addAll(Store.itemsFrom(p.optJSONArray("items")));
        } catch (Exception ignored) {}
        return out;
    }

    public void saveImportant(ArrayList<Store.Item> list) {
        JSONObject o = new JSONObject();
        try {
            o.put("items", Store.itemsJson(list));
        } catch (Exception ignored) {}
        lock.save(o);
    }

    public LinearLayout panel() {
        LinearLayout p = UI.col(this);
        p.setBackground(UI.round(Palette.surf(), UI.ip(this, 24)));
        p.setElevation(UI.dp(this, 12));
        return p;
    }

    public void confirm(String title, String message, String okLabel, final Runnable onOk) {
        LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, title));
        if (message != null && !message.trim().isEmpty()) {
            body.addView(UI.spacer(this, 10));
            body.addView(UI.dialogText(this, message));
        }
        LinearLayout btns = UI.dialogButtons(this);
        TextView cancel = UI.flatButton(this, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { closeOverlay(); } });
        TextView ok = UI.flatButton(this, okLabel, Palette.accent());
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { closeOverlayNow(); if (onOk != null) onOk.run(); }
        });
        btns.addView(cancel);
        btns.addView(ok);
        body.addView(btns);
        showCenter(body);
    }

    /** Delete confirmation: names the exact item on its own line, in its own direction, with no
     *  quote marks in a mixed sentence, so nothing can read as a different item. */
    public void confirmDelete(String action, String title, String detail, final Runnable onOk) {
        LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, action));
        body.addView(UI.spacer(this, 12));
        if (title != null && !title.trim().isEmpty()) body.addView(UI.titleLine(this, title.trim()));
        if (detail != null && !detail.trim().isEmpty()) {
            body.addView(UI.spacer(this, 6));
            body.addView(UI.ltrLine(this, detail.trim(), 12, Palette.accent()));
        }
        body.addView(UI.spacer(this, 10));
        body.addView(UI.dialogText(this, "This cannot be undone."));
        LinearLayout btns = UI.dialogButtons(this);
        TextView cancel = UI.flatButton(this, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { closeOverlay(); } });
        TextView ok = UI.flatButton(this, "Delete", Palette.danger());
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { closeOverlayNow(); if (onOk != null) onOk.run(); }
        });
        btns.addView(cancel);
        btns.addView(ok);
        body.addView(btns);
        showCenter(body);
    }

    public interface TextCallback { void onText(String text); }

    public void prompt(String title, String hint, String initial, boolean multi, final TextCallback cb) {
        LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, title));
        body.addView(UI.spacer(this, 12));
        final EditText e = UI.input(this, hint, multi, false);
        e.setText(initial == null ? "" : initial);
        if (initial != null) e.setSelection(e.getText().length());
        body.addView(e);
        LinearLayout btns = UI.dialogButtons(this);
        TextView cancel = UI.flatButton(this, "Cancel", Palette.sub());
        cancel.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { closeOverlay(); } });
        TextView ok = UI.flatButton(this, "Save", Palette.accent());
        ok.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String s = e.getText().toString();
                closeOverlayNow();
                cb.onText(s);
            }
        });
        btns.addView(cancel);
        btns.addView(ok);
        body.addView(btns);
        showCenter(body);
        e.requestFocus();
    }

    // ---------------- settings ----------------

    public void openSettings() {
        LinearLayout body = panel();
        UI.pad(body, 20, 18, 20, 26);

        View grab = new View(this);
        grab.setBackground(UI.round(Palette.line(), UI.dp(this, 3)));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(UI.ip(this, 38), UI.ip(this, 4));
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        grab.setLayoutParams(glp);
        body.addView(grab);
        body.addView(UI.spacer(this, 16));

        body.addView(UI.text(this, "Settings", 20, Palette.ink(), UI.MED));
        body.addView(UI.spacer(this, 14));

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
            public void onClick(View v) { closeOverlayNow(); setDark(!Palette.dark); }
        });
        body.addView(row);
        body.addView(UI.spacer(this, 8));

        body.addView(settingsRow(Icon.LINK, "Add many links at once",
                "Paste a list of links, save them into any section",
                new Runnable() { public void run() { new Bulk(MainActivity.this).start(); } }));
        body.addView(UI.spacer(this, 8));
        body.addView(settingsRow(Icon.DOWNLOAD, "Export backup", "One file with everything, to keep or move to a new phone",
                new Runnable() { public void run() { exportBackup(); } }));
        body.addView(UI.spacer(this, 8));
        body.addView(settingsRow(Icon.UPLOAD, "Import backup", "Restore from a backup file",
                new Runnable() { public void run() { importBackup(); } }));
        body.addView(UI.spacer(this, 8));
        body.addView(settingsRow(Icon.REFRESH, "Check for updates", "Version " + VERSION,
                new Runnable() { public void run() { checkUpdate(true); } }));
        body.addView(UI.spacer(this, 8));
        final boolean ml = medLocked();
        body.addView(settingsRow(ml ? Icon.LOCK : Icon.SHIELD, "Medicines and treatment",
                ml ? "Locked with your password" : "Not locked",
                new Runnable() {
                    public void run() {
                        if (!ml) setupMedLock();
                        else turnOffMedLock();
                    }
                }));
        body.addView(UI.spacer(this, 8));
        body.addView(settingsRow(Icon.INFO, "About M Notes", "Offline. No account, no tracking.",
                new Runnable() { public void run() { about(); } }));

        body.addView(UI.spacer(this, 18));
        body.addView(creditBlock());
        showSheet(body);
    }

    LinearLayout settingsRow(int icon, String title, String sub, final Runnable action) {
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
            public void onClick(View v) { closeOverlayNow(); action.run(); }
        });
        UI.press(row);
        return row;
    }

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
        LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, "M Notes"));
        body.addView(UI.spacer(this, 8));
        body.addView(UI.dialogText(this, "Everything you write stays on this phone. No account, no ads, no tracking. "
                + "The network is used only when you tap Check for updates."));
        body.addView(UI.spacer(this, 16));
        body.addView(creditBlock());
        body.addView(UI.spacer(this, 10));
        LinearLayout btns = UI.dialogButtons(this);
        // no visible control here: three taps on the empty space left of Close reveal or hide the 18+ card
        View hotspot = new View(this);
        hotspot.setLayoutParams(new LinearLayout.LayoutParams(0, UI.ip(this, 44), 1f));
        hotspot.setBackgroundColor(0x00000000);
        hotspot.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { adultTap(); }
        });
        btns.addView(hotspot);
        TextView ok = UI.flatButton(this, "Close", Palette.accent());
        ok.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { closeOverlay(); } });
        btns.addView(ok);
        body.addView(btns);
        showCenter(body);
    }

    /** Scroll the home list to its end, where the 18+ card sits. */
    void scrollHomeToBottom() {
        ArrayList<View> all = new ArrayList<View>();
        collectViews(stack, all);
        for (View v : all) {
            if (v instanceof android.widget.ScrollView) {
                android.widget.ScrollView sv = (android.widget.ScrollView) v;
                sv.smoothScrollTo(0, Math.max(0, sv.getChildCount() > 0
                        ? sv.getChildAt(0).getHeight() - sv.getHeight() : 0));
            }
        }
    }

    static void collectViews(View v, ArrayList<View> out) {
        out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectViews(g.getChildAt(i), out);
        }
    }

    public boolean adultVisible() { return prefs.getBoolean("adultVisible", false); }

    /** Three quick taps toggle the 18+ card on the home screen. Nothing marks the spot. */
    void adultTap() {
        long now = System.currentTimeMillis();
        if (now - adultTapAt > 2000) adultTaps = 0;
        adultTaps++;
        adultTapAt = now;
        if (adultTaps >= 3) {
            adultTaps = 0;
            boolean show = !adultVisible();
            prefs.edit().putBoolean("adultVisible", show).apply();
            closeOverlayNow();
            showHome(true);
            // bring the bottom of the list into view so the change is visible straight away
            stack.postDelayed(new Runnable() { public void run() { scrollHomeToBottom(); } }, 320);
        }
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
        final LinearLayout wait = UI.dialogBody(this);
        wait.addView(UI.dialogTitle(this, "Checking for updates"));
        wait.addView(UI.spacer(this, 14));
        wait.addView(new ProgressBar(this));
        if (tellIfLatest) showCenter(wait);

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
                        if (overlayOpen()) closeOverlayNow();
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
        LinearLayout body = UI.dialogBody(this);
        body.addView(UI.dialogTitle(this, "Downloading update"));
        body.addView(UI.spacer(this, 14));
        body.addView(new ProgressBar(this));
        showCenter(body);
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
                        if (overlayOpen()) closeOverlayNow();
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
