package com.mdibrahim.mblocker;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.VpnService;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

public class MainActivity extends Activity {

    static final String VERSION = "1.0.1";
    static final int REQ_VPN = 1001;
    static final String LIST_URL = "https://raw.githubusercontent.com/pcpulse-app/pcpulse/main/mblocker/blocklist.txt";
    static final String LIST_FILE = "blocklist.txt";
    static final String PREF = "mblocker";
    static final String KEY_LIST_VERSION = "list_version";

    private PulseView pulse;
    private PowerButton power;
    private BackgroundView bg;
    private TextView status, counterBig, counterLabel, listInfo, updateBox, versionText;
    private LinearLayout content;

    private BlockList list;
    private boolean on = false;
    private long shownCount = 0;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        public void run() {
            refreshFromService();
            ui.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        pulse = (PulseView) findViewById(R.id.pulse);
        power = (PowerButton) findViewById(R.id.power);
        bg = (BackgroundView) findViewById(R.id.bg);
        status = (TextView) findViewById(R.id.status);
        counterBig = (TextView) findViewById(R.id.counterBig);
        counterLabel = (TextView) findViewById(R.id.counterLabel);
        listInfo = (TextView) findViewById(R.id.listInfo);
        updateBox = (TextView) findViewById(R.id.updateBox);
        versionText = (TextView) findViewById(R.id.versionText);
        content = (LinearLayout) findViewById(R.id.content);
        versionText.setText("Version " + VERSION);

        list = loadList(this);
        if (!getSharedPreferences(PREF, MODE_PRIVATE).contains(KEY_LIST_VERSION)) {
            String v = bundledVersion(this);
            getSharedPreferences(PREF, MODE_PRIVATE).edit().putString(KEY_LIST_VERSION, v).apply();
        }
        listInfo.setText(listInfoText(list.size()));

        power.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggle(); }
        });
        updateBox.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { checkForUpdate(true); }
        });

        on = BlockerService.running;
        shownCount = BlockerService.blockedCount.get();
        applyState(on, false);
        counterBig.setText(format(shownCount));
        introAnimation();
    }

    @Override
    protected void onResume() {
        super.onResume();
        pulse.resume();
        bg.resume();
        ui.removeCallbacks(ticker);
        ui.post(ticker);
        refreshFromService();
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(ticker);
        pulse.pause();
        bg.pause();
    }

    // ---------------- state ----------------

    void toggle() {
        if (on) {
            turnOff();
        } else {
            turnOn();
        }
    }

    void turnOn() {
        Intent prep = VpnService.prepare(this);
        if (prep != null) {
            try {
                startActivityForResult(prep, REQ_VPN);
            } catch (Exception e) {
                toast("This device did not offer the VPN permission.");
            }
            return;
        }
        startService(new Intent(this, BlockerService.class).setAction(BlockerService.ACTION_START));
        setOn(true);
    }

    void turnOff() {
        startService(new Intent(this, BlockerService.class).setAction(BlockerService.ACTION_STOP));
        setOn(false);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_VPN) {
            if (res == RESULT_OK) {
                startService(new Intent(this, BlockerService.class).setAction(BlockerService.ACTION_START));
                setOn(true);
            } else {
                toast("M Blocker needs the VPN permission to filter DNS.");
            }
        }
    }

    void setOn(boolean v) {
        on = v;
        applyState(v, true);
    }

    boolean isOn() {
        return on;
    }

    void applyState(boolean v, boolean animate) {
        power.setLabel(v ? "TURN OFF" : "TURN ON");
        if (animate) {
            power.animateTo(v);
        } else {
            power.setFill(v ? 1f : 0f);
        }
        status.setText(v ? "On \u00b7 protecting" : "Off");
        pulse.setActive(v);
        bg.setGlow(v ? 1f : 0.35f);
        if (animate) {
            status.setAlpha(0.2f);
            status.animate().alpha(1f).setDuration(260).start();
            counterLabel.setText(v ? "requests blocked" : "requests blocked");
        }
    }

    /** Reads the service state, animates the counter when it grows. */
    void refreshFromService() {
        boolean running = BlockerService.running;
        if (running != on) {
            on = running;
            applyState(running, true);
        }
        long now = BlockerService.blockedCount.get();
        if (now != shownCount) {
            if (now > shownCount) pulse.flash();
            animateCounter(now);
        }
    }

    void animateCounter(final long target) {
        final long from = shownCount;
        shownCount = target;
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(420);
        a.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(android.animation.ValueAnimator an) {
                Object v = an.getAnimatedValue();
                float f = v instanceof Float ? (Float) v : 1f;
                long value = from + (long) ((target - from) * f);
                counterBig.setText(format(value));
            }
        });
        a.start();
        counterBig.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120).withEndAction(new Runnable() {
            public void run() {
                counterBig.animate().scaleX(1f).scaleY(1f).setDuration(180).start();
            }
        }).start();
    }

    void introAnimation() {
        View[] views = new View[]{findViewById(R.id.logo), findViewById(R.id.title), findViewById(R.id.subtitle),
                pulse, status, counterBig, counterLabel, listInfo, power, updateBox};
        for (int i = 0; i < views.length; i++) {
            View v = views[i];
            if (v == null) continue;
            v.setAlpha(0f);
            v.setTranslationY(dp(14));
            v.animate().alpha(1f).translationY(0f).setStartDelay(40L * i).setDuration(320).start();
        }
    }

    // ---------------- list ----------------

    static BlockList loadList(Context c) {
        BlockList l = new BlockList();
        try {
            File f = new File(c.getFilesDir(), LIST_FILE);
            if (f.exists() && f.length() > 0) l.parse(readAll(new FileInputStream(f)));
        } catch (Exception ignored) {
        }
        if (l.size() == 0) {
            try {
                l.parse(readAll(c.getAssets().open(LIST_FILE)));
            } catch (Exception ignored) {
            }
        }
        return l;
    }

    static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int r;
        while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
        in.close();
        return bos.toString("UTF-8");
    }

    String listInfoText(int n) {
        SharedPreferences p = getSharedPreferences(PREF, MODE_PRIVATE);
        String v = p.getString(KEY_LIST_VERSION, "bundled");
        return String.format(Locale.US, "%,d domains in the list \u00b7 %s", n, v);
    }

    // ---------------- update ----------------

    void checkForUpdate(final boolean manual) {
        if (manual) updateBox.setText("Checking...");
        new Thread(new Runnable() {
            public void run() {
                String text = null;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(LIST_URL).openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(10000);
                    c.setRequestProperty("User-Agent", "mblocker");
                    if (c.getResponseCode() == 200) text = readAll(c.getInputStream());
                } catch (Exception e) {
                    text = null;
                }
                final String body = text;
                runOnUiThread(new Runnable() {
                    public void run() {
                        updateBox.setText("Update");
                        if (body == null) {
                            if (manual) toast("Could not reach the list right now. The bundled list still works.");
                            return;
                        }
                        String version = firstVersionLine(body);
                        SharedPreferences p = getSharedPreferences(PREF, MODE_PRIVATE);
                        String have = p.getString(KEY_LIST_VERSION, "bundled");
                        if (version != null && version.equals(have)) {
                            if (manual) toast("You are on the latest list (" + have + ").");
                            return;
                        }
                        askToApply(body, version);
                    }
                });
            }
        }).start();
    }

    static String bundledVersion(Context c) {
        try {
            String v = firstVersionLine(readAll(c.getAssets().open(LIST_FILE)));
            return v == null ? "bundled" : v;
        } catch (Exception e) {
            return "bundled";
        }
    }

    static String firstVersionLine(String text) {
        if (text == null) return null;
        String[] lines = text.split("\n");
        for (int i = 0; i < Math.min(8, lines.length); i++) {
            String l = lines[i].trim();
            if (l.toLowerCase(Locale.US).startsWith("# version")) return l.substring(9).trim();
        }
        return null;
    }

    void askToApply(final String body, final String version) {
        new AlertDialog.Builder(this)
                .setTitle("Update Now")
                .setMessage("A newer domain list is available" + (version == null ? "." : " (" + version + ")."))
                .setPositiveButton("Update Now", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { applyUpdate(body, version); }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    void applyUpdate(String body, String version) {
        try {
            FileOutputStream out = new FileOutputStream(new File(getFilesDir(), LIST_FILE));
            out.write(body.getBytes("UTF-8"));
            out.close();
            BlockList fresh = new BlockList();
            fresh.parse(body);
            if (fresh.size() == 0) {
                toast("That list looked empty, so the old one is still in use.");
                return;
            }
            list = fresh;
            listInfo.setText(listInfoText(list.size()));
            getSharedPreferences(PREF, MODE_PRIVATE).edit()
                    .putString(KEY_LIST_VERSION, version == null ? "updated" : version).apply();
            toast("List updated: " + list.size() + " domains.");
        } catch (Exception e) {
            toast("Could not save the new list.");
        }
    }

    // ---------------- small helpers ----------------

    static String format(long n) {
        return String.format(Locale.US, "%,d", n);
    }

    void toast(String msg) {
        try {
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        } catch (Exception ignored) {
        }
    }

    float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
