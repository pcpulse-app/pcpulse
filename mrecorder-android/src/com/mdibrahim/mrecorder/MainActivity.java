package com.mdibrahim.mrecorder;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * M Recorder for Android: one screen, black and logo red, everything animated.
 * The recording itself lives in RecorderService; this screen only starts and stops it.
 */
public class MainActivity extends Activity {
    static final String VERSION = "1.0.0";
    static final String TAGS = "https://api.github.com/repos/pcpulse-app/pcpulse/tags?per_page=100";
    static final String TAG_PREFIX = "mrecorder-android-v";
    static final int RED = 0xFF940000, RED_LIGHT = 0xFFB21212, RED_DARK = 0xFF6E0000;
    static final int BG = 0xFF000000, CARD = 0xFF141414, DIM = 0xFF9A9A9A, WHITE = 0xFFFFFFFF;
    static final int REQ_PROJ = 11, REQ_MIC = 12, REQ_NOTIF = 13;

    SharedPreferences prefs;
    final Handler ui = new Handler(Looper.getMainLooper());
    LinearLayout content, recList;
    Toggle micSw, devSw, cdSw;
    Slider micSl, devSl;
    TextView micVolLbl, devVolLbl, statusTxt, btnLabel, timerTxt, updChip;
    FrameLayout recBtn;
    Dot recDot;
    boolean wasRecording = false, starting = false;
    ValueAnimator logoAnim;
    String updateUrl;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("mrec", MODE_PRIVATE);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setContentView(buildUi());
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
        ui.postDelayed(this::loadRecordings, 350);
        ui.postDelayed(() -> new Thread(this::checkUpdate, "mrec-update").start(), 2500);
        ui.postDelayed(poll, 400);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadRecordings();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (logoAnim != null) logoAnim.cancel();
        if (recDot != null) recDot.setRecording(false);
        super.onDestroy();
    }

    // ---------------- ui ----------------

    int dp(float v) { return Math.round(getResources().getDisplayMetrics().density * v); }

    GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    GradientDrawable redButtonBg() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{RED_LIGHT, RED, RED_DARK});
        g.setCornerRadius(dp(38));
        return g;
    }

    View buildUi() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(BG);
        sc.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(26), dp(20), dp(26));
        sc.addView(content, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- header: the logo, and a quiet update chip that only exists when there is an update
        FrameLayout header = new FrameLayout(this);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        logo.setAdjustViewBounds(true);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(176), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        header.addView(logo, lp);
        updChip = new TextView(this);
        updChip.setText(R.string.update_available);
        updChip.setTextColor(WHITE);
        updChip.setTextSize(12);
        updChip.setTypeface(Typeface.DEFAULT_BOLD);
        updChip.setPadding(dp(12), dp(6), dp(12), dp(6));
        updChip.setBackground(round(RED, 20));
        updChip.setVisibility(View.GONE);
        updChip.setOnClickListener(v -> downloadAndInstall());
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.gravity = Gravity.TOP | Gravity.START;
        header.addView(updChip, cl);
        content.addView(header, wrap());

        TextView title = new TextView(this);
        title.setText(R.string.title);
        title.setTextColor(WHITE);
        title.setTextSize(23);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.02f);
        LinearLayout.LayoutParams tl = wrap();
        tl.topMargin = dp(10);
        content.addView(title, tl);

        // ---- the record button
        recBtn = new FrameLayout(this);
        RippleDrawable rip = new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), redButtonBg(), null);
        recBtn.setBackground(rip);
        recBtn.setElevation(dp(6));
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.HORIZONTAL);
        inner.setGravity(Gravity.CENTER);
        recDot = new Dot(this);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(16), dp(16));
        dl.setMarginEnd(dp(12));
        inner.addView(recDot, dl);
        btnLabel = new TextView(this);
        btnLabel.setText(R.string.start);
        btnLabel.setTextColor(WHITE);
        btnLabel.setTextSize(18);
        btnLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        inner.addView(btnLabel);
        recBtn.addView(inner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(74));
        bl.topMargin = dp(22);
        content.addView(recBtn, bl);
        recBtn.setOnClickListener(v -> onRecordClick());
        recBtn.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) v.animate().scaleX(0.965f).scaleY(0.965f).setDuration(90).start();
            else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL)
                v.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
            return false;
        });

        // ---- status line
        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER);
        statusTxt = new TextView(this);
        statusTxt.setText(R.string.ready);
        statusTxt.setTextColor(DIM);
        statusTxt.setTextSize(14);
        statusRow.addView(statusTxt);
        timerTxt = new TextView(this);
        timerTxt.setTextColor(RED_LIGHT);
        timerTxt.setTextSize(14);
        timerTxt.setTypeface(Typeface.MONOSPACE);
        timerTxt.setPadding(dp(8), 0, 0, 0);
        statusRow.addView(timerTxt);
        LinearLayout.LayoutParams sl = wrap();
        sl.topMargin = dp(12);
        content.addView(statusRow, sl);

        // ---- microphone
        micSw = new Toggle(this);
        micSw.setChecked(prefs.getBoolean("mic", false), false);
        micSl = new Slider(this);
        micSl.setValue(prefs.getInt("micVol", 100));
        micVolLbl = new TextView(this);
        micVolLbl.setTextColor(DIM);
        micVolLbl.setTextSize(13);
        micSw.setOnChange(on -> {
            prefs.edit().putBoolean("mic", on).apply();
            micSl.setEnabledState(on);
            micVolLbl.setAlpha(on ? 1f : 0.45f);
        });
        micSl.setOnChange(v -> {
            prefs.edit().putInt("micVol", v).apply();
            micVolLbl.setText(getString(R.string.mic_vol, v));
        });
        micSl.setEnabledState(micSw.isChecked());
        micVolLbl.setText(getString(R.string.mic_vol, micSl.getValue()));
        micVolLbl.setAlpha(micSw.isChecked() ? 1f : 0.45f);
        content.addView(optionCard(R.string.mic_title, micSw, micSl, micVolLbl), cardLp());

        // ---- device audio
        devSw = new Toggle(this);
        boolean devPossible = Build.VERSION.SDK_INT >= 29;
        devSw.setChecked(devPossible && prefs.getBoolean("dev", true), false);
        devSw.setEnabled(devPossible);
        devSl = new Slider(this);
        devSl.setValue(prefs.getInt("devVol", 100));
        devVolLbl = new TextView(this);
        devVolLbl.setTextColor(DIM);
        devVolLbl.setTextSize(13);
        devSw.setOnChange(on -> {
            prefs.edit().putBoolean("dev", on).apply();
            devSl.setEnabledState(on);
            devVolLbl.setAlpha(on ? 1f : 0.45f);
        });
        devSl.setOnChange(v -> {
            prefs.edit().putInt("devVol", v).apply();
            devVolLbl.setText(getString(R.string.dev_vol, v));
        });
        devSl.setEnabledState(devSw.isChecked());
        devVolLbl.setText(devPossible ? getString(R.string.dev_vol, devSl.getValue()) : getString(R.string.dev_old));
        devVolLbl.setAlpha(devSw.isChecked() ? 1f : 0.45f);
        content.addView(optionCard(R.string.dev_title, devSw, devSl, devVolLbl), cardLp());

        // ---- countdown
        cdSw = new Toggle(this);
        cdSw.setChecked(prefs.getBoolean("cd", true), false);
        cdSw.setOnChange(on -> prefs.edit().putBoolean("cd", on).apply());
        content.addView(toggleCard(R.string.countdown_title, cdSw), cardLp());

        // ---- recordings
        LinearLayout recCard = new LinearLayout(this);
        recCard.setOrientation(LinearLayout.VERTICAL);
        recCard.setPadding(dp(18), dp(16), dp(18), dp(14));
        recCard.setBackground(round(CARD, 22));
        TextView recTitle = new TextView(this);
        recTitle.setText(R.string.recordings);
        recTitle.setTextColor(WHITE);
        recTitle.setTextSize(15);
        recTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        recCard.addView(recTitle);
        recList = new LinearLayout(this);
        recList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rl = wrap();
        rl.topMargin = dp(8);
        recCard.addView(recList, rl);
        content.addView(recCard, cardLp());

        // ---- footer
        TextView credit = new TextView(this);
        credit.setText(R.string.credit);
        credit.setTextColor(DIM);
        credit.setTextSize(12);
        credit.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams fl = wrap();
        fl.topMargin = dp(26);
        content.addView(credit, fl);
        TextView year = new TextView(this);
        year.setText(R.string.year);
        year.setTextColor(DIM);
        year.setTextSize(12);
        year.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams yl = wrap();
        yl.topMargin = dp(3);
        content.addView(year, yl);
        TextView ver = new TextView(this);
        ver.setText(getString(R.string.version, VERSION));
        ver.setTextColor(0xFF6A6A6A);
        ver.setTextSize(11);
        ver.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vl = wrap();
        vl.topMargin = dp(3);
        content.addView(ver, vl);

        entrance();
        startLogoPulse(logo);
        return sc;
    }

    LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    LinearLayout.LayoutParams cardLp() {
        LinearLayout.LayoutParams p = wrap();
        p.topMargin = dp(14);
        return p;
    }

    LinearLayout optionCard(int titleRes, Toggle sw, Slider slider, TextView valueLabel) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(14), dp(18), dp(16));
        card.setBackground(round(CARD, 22));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(this);
        t.setText(titleRes);
        t.setTextColor(WHITE);
        t.setTextSize(16);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams swl = new LinearLayout.LayoutParams(dp(52), dp(30));
        row.addView(sw, swl);
        card.addView(row);
        LinearLayout.LayoutParams vll = wrap();
        vll.topMargin = dp(10);
        card.addView(valueLabel, vll);
        LinearLayout.LayoutParams sll = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34));
        sll.topMargin = dp(2);
        card.addView(slider, sll);
        return card;
    }

    LinearLayout toggleCard(int titleRes, Toggle sw) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackground(round(CARD, 22));
        TextView t = new TextView(this);
        t.setText(titleRes);
        t.setTextColor(WHITE);
        t.setTextSize(16);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(sw, new LinearLayout.LayoutParams(dp(52), dp(30)));
        return card;
    }

    /** everything fades and rises into place, one row after another */
    void entrance() {
        for (int i = 0; i < content.getChildCount(); i++) {
            View v = content.getChildAt(i);
            v.setAlpha(0f);
            v.setTranslationY(dp(26));
            v.animate().alpha(1f).translationY(0f).setStartDelay(60L + i * 55L)
                    .setDuration(430).setInterpolator(new DecelerateInterpolator(1.6f)).start();
        }
    }

    void startLogoPulse(View logo) {
        ValueAnimator a = ValueAnimator.ofFloat(1f, 1.035f, 1f);
        logoAnim = a;
        a.setDuration(2600);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        a.addUpdateListener(an -> {
            float s = (float) an.getAnimatedValue();
            logo.setScaleX(s);
            logo.setScaleY(s);
        });
        a.start();
    }

    // ---------------- recording ----------------

    void onRecordClick() {
        if (RecorderService.active) {
            startService(new Intent(this, RecorderService.class).setAction(RecorderService.ACT_STOP));
            statusTxt.setText(R.string.preparing);
            return;
        }
        if (starting) return;
        if (micSw.isChecked() && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_PROJ);
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] p, int[] r) {
        if (req == REQ_MIC) {
            if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) onRecordClick();
            else {
                Toast.makeText(this, R.string.perm_mic, Toast.LENGTH_LONG).show();
                micSw.setChecked(false, true);
            }
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req != REQ_PROJ) return;
        if (res != RESULT_OK || data == null) {
            statusTxt.setText(R.string.ready);
            return;
        }
        final int code = res;
        final Intent d = data;
        if (cdSw.isChecked()) countdown(() -> launch(code, d));
        else launch(code, d);
    }

    void launch(int code, Intent data) {
        starting = true;
        statusTxt.setText(R.string.preparing);
        Intent i = new Intent(this, RecorderService.class)
                .setAction(RecorderService.ACT_START)
                .putExtra(RecorderService.EXTRA_CODE, code)
                .putExtra(RecorderService.EXTRA_DATA, data)
                .putExtra(RecorderService.EXTRA_MIC, micSw.isChecked())
                .putExtra(RecorderService.EXTRA_DEV, devSw.isChecked())
                .putExtra(RecorderService.EXTRA_MIC_VOL, micSl.getValue() / 100f)
                .putExtra(RecorderService.EXTRA_DEV_VOL, devSl.getValue() / 100f);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
        else startService(i);
        ui.postDelayed(() -> starting = false, 2500);
    }

    /** 3, 2, 1 on a dark sheet, each number scaling up and fading out */
    void countdown(Runnable after) {
        final FrameLayout sheet = new FrameLayout(this);
        sheet.setBackgroundColor(0xE6000000);
        final TextView n = new TextView(this);
        n.setTextColor(WHITE);
        n.setTextSize(110);
        n.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        n.setGravity(Gravity.CENTER);
        sheet.addView(n, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ((ViewGroup) getWindow().getDecorView()).addView(sheet,
                new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        sheet.setAlpha(0f);
        sheet.animate().alpha(1f).setDuration(160).start();
        step(sheet, n, 3, after);
    }

    void step(final FrameLayout sheet, final TextView n, final int v, final Runnable after) {
        if (v == 0) {
            sheet.animate().alpha(0f).setDuration(180).withEndAction(() -> {
                ViewGroup p = (ViewGroup) sheet.getParent();
                if (p != null) p.removeView(sheet);
                after.run();
            }).start();
            return;
        }
        n.setText(String.valueOf(v));
        n.setScaleX(0.55f);
        n.setScaleY(0.55f);
        n.setAlpha(0f);
        n.animate().scaleX(1.1f).scaleY(1.1f).alpha(1f).setDuration(260)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
        n.postDelayed(() -> n.animate().alpha(0f).scaleX(1.35f).scaleY(1.35f).setDuration(240).start(), 620);
        ui.postDelayed(() -> step(sheet, n, v - 1, after), 900);
    }

    final Runnable poll = new Runnable() {
        @Override
        public void run() {
            boolean on = RecorderService.active;
            if (on) {
                long el = (System.currentTimeMillis() - RecorderService.startedAt) / 1000L;
                statusTxt.setText(R.string.recording);
                statusTxt.setTextColor(RED_LIGHT);
                timerTxt.setText(String.format(Locale.US, "%02d:%02d", el / 60, el % 60));
                btnLabel.setText(R.string.stop);
                recDot.setRecording(true);
            } else {
                statusTxt.setTextColor(DIM);
                timerTxt.setText("");
                btnLabel.setText(R.string.start);
                recDot.setRecording(false);
                if (wasRecording) {
                    loadRecordings();
                    if (RecorderService.lastError != null) {
                        statusTxt.setText(R.string.err);
                        statusTxt.setTextColor(RED_LIGHT);
                        Toast.makeText(MainActivity.this, RecorderService.lastError, Toast.LENGTH_LONG).show();
                        RecorderService.lastError = null;
                    } else {
                        statusTxt.setText(R.string.ready);
                        if (RecorderService.savedName != null)
                            Toast.makeText(MainActivity.this, getString(R.string.saved_name, RecorderService.savedName), Toast.LENGTH_LONG).show();
                    }
                }
            }
            wasRecording = on;
            ui.postDelayed(this, on ? 500 : 1200);
        }
    };

    // ---------------- recordings ----------------

    static class Rec {
        String name;
        Uri uri;
        File file;
        long size;
    }

    List<Rec> listRecordings() {
        List<Rec> out = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                String[] cols = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
                        MediaStore.Video.Media.SIZE};
                String sel = MediaStore.Video.Media.RELATIVE_PATH + " LIKE ?";
                android.database.Cursor c = getContentResolver().query(
                        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                        cols, sel, new String[]{Environment.DIRECTORY_MOVIES + "/M Recorder%"}, MediaStore.Video.Media.DATE_ADDED + " DESC");
                if (c != null) {
                    int n = 0;
                    while (c.moveToNext() && n < 12) {
                        Rec r = new Rec();
                        long id = c.getLong(0);
                        r.name = c.getString(1);
                        r.size = c.getLong(2);
                        r.uri = android.content.ContentUris.withAppendedId(
                                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), id);
                        out.add(r);
                        n++;
                    }
                    c.close();
                }
            } catch (Throwable ignored) {}
        } else {
            File[] fs = FilesProvider.recordingsDir().listFiles();
            if (fs != null) {
                List<File> l = new ArrayList<>();
                Collections.addAll(l, fs);
                Collections.sort(l, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                for (int i = 0; i < l.size() && i < 12; i++) {
                    Rec r = new Rec();
                    r.file = l.get(i);
                    r.name = l.get(i).getName();
                    r.size = l.get(i).length();
                    r.uri = Uri.parse("content://com.mdibrahim.mrecorder.files/rec/" + Uri.encode(r.name));
                    out.add(r);
                }
            }
        }
        return out;
    }

    void loadRecordings() {
        if (recList == null) return;
        recList.removeAllViews();
        List<Rec> list = listRecordings();
        if (list.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(R.string.no_recordings);
            t.setTextColor(0xFF6A6A6A);
            t.setTextSize(13);
            t.setPadding(0, dp(6), 0, dp(4));
            recList.addView(t);
            return;
        }
        int i = 0;
        for (Rec r : list) {
            recList.addView(recRow(r), i++);
        }
    }

    View recRow(final Rec r) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(9), 0, dp(9));
        TextView name = new TextView(this);
        name.setText(r.name.replace(".mp4", ""));
        name.setTextColor(WHITE);
        name.setTextSize(14);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        row.addView(name);
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView meta = new TextView(this);
        meta.setText(String.format(Locale.US, "%.1f MB", r.size / 1048576f));
        meta.setTextColor(0xFF6A6A6A);
        meta.setTextSize(12);
        actions.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        actions.addView(smallAction(R.string.play, v -> open(r)));
        actions.addView(smallAction(R.string.share, v -> share(r)));
        actions.addView(smallAction(R.string.delete, v -> confirmDelete(r)));
        LinearLayout.LayoutParams al = wrap();
        al.topMargin = dp(4);
        row.addView(actions, al);
        row.setOnClickListener(v -> open(r));
        return row;
    }

    TextView smallAction(int textRes, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(textRes);
        t.setTextColor(WHITE);
        t.setTextSize(12);
        t.setPadding(dp(10), dp(4), dp(10), dp(4));
        t.setBackground(round(0xFF232323, 14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMarginStart(dp(6));
        t.setLayoutParams(p);
        t.setOnClickListener(l);
        return t;
    }

    void open(Rec r) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(r.uri, "video/mp4")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "No video player", Toast.LENGTH_SHORT).show();
        }
    }

    void share(Rec r) {
        try {
            Intent i = new Intent(Intent.ACTION_SEND).setType("video/mp4")
                    .putExtra(Intent.EXTRA_STREAM, r.uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, getString(R.string.share)));
        } catch (Throwable ignored) {}
    }

    void confirmDelete(final Rec r) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.delete_q)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    try {
                        if (r.uri != null && Build.VERSION.SDK_INT >= 29) getContentResolver().delete(r.uri, null, null);
                        else if (r.file != null) r.file.delete();
                    } catch (Throwable ignored) {}
                    loadRecordings();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    // ---------------- update ----------------

    void checkUpdate() {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(TAGS).openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(12000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            InputStream in = c.getInputStream();
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONArray arr = new JSONArray(bo.toString("UTF-8"));
            String best = null;
            for (int i = 0; i < arr.length(); i++) {
                String name = arr.getJSONObject(i).optString("name", "");
                if (!name.startsWith(TAG_PREFIX)) continue;
                String v = name.substring(TAG_PREFIX.length());
                if (best == null || newer(v, best)) best = v;
            }
            if (best != null && newer(best, VERSION)) {
                final String v = best;
                ui.post(() -> {
                    updateUrl = "https://github.com/pcpulse-app/pcpulse/releases/download/" + TAG_PREFIX + v
                            + "/MRecorder-Android-" + v + ".apk";
                    updChip.setVisibility(View.VISIBLE);
                    updChip.setAlpha(0f);
                    updChip.animate().alpha(1f).setDuration(300).start();
                });
            }
        } catch (Throwable ignored) {}
    }

    static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? num(x[i]) : 0;
            int q = i < y.length ? num(y[i]) : 0;
            if (p != q) return p > q;
        }
        return false;
    }

    static int num(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9].*$", ""));
        } catch (Throwable t) {
            return 0;
        }
    }

    void downloadAndInstall() {
        if (updateUrl == null) return;
        final String url = updateUrl;
        updChip.setText(R.string.preparing);
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(15000);
                c.setReadTimeout(60000);
                InputStream in = c.getInputStream();
                File f = new File(getCacheDir(), "update.apk");
                FileOutputStream fo = new FileOutputStream(f);
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) fo.write(buf, 0, n);
                fo.close();
                in.close();
                ui.post(this::installApk);
            } catch (Throwable t) {
                ui.post(() -> {
                    updChip.setText(R.string.update_available);
                    Toast.makeText(this, String.valueOf(t.getMessage()), Toast.LENGTH_LONG).show();
                });
            }
        }, "mrec-dl").start();
    }

    void installApk() {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, "Allow installing this app", Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
            } catch (Throwable ignored) {}
            return;
        }
        Intent i = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(Uri.parse("content://com.mdibrahim.mrecorder.files/update"),
                        "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    // ---------------- small views ----------------

    interface OnBool { void on(boolean on); }
    interface OnInt { void on(int v); }

    /** a two-position switch that slides its knob */
    static class Toggle extends View {
        boolean on;
        float t;
        ValueAnimator anim;
        OnBool listener;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Toggle(android.content.Context c) { super(c); }

        void setOnChange(OnBool l) { listener = l; }

        boolean isChecked() { return on; }

        void setChecked(boolean v, boolean animate) {
            on = v;
            float target = v ? 1f : 0f;
            if (!animate) {
                t = target;
                invalidate();
                return;
            }
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(t, target);
            anim.setDuration(190);
            anim.addUpdateListener(a -> {
                t = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
            if (listener != null) listener.on(v);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!isEnabled()) return false;
            if (e.getAction() == MotionEvent.ACTION_UP) {
                setChecked(!on, true);
                performClick();
            }
            return true;
        }

        @Override public boolean performClick() { super.performClick(); return true; }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float r = h / 2f;
            RectF track = new RectF(0, 0, w, h);
            int offTrack = 0xFF2A2A2A;
            int col = blend(offTrack, RED, t);
            p.setColor(isEnabled() ? col : 0xFF1C1C1C);
            c.drawRoundRect(track, r, r, p);
            float kr = r - dpLocal(3);
            float cx = kr + dpLocal(3) + t * (w - 2 * (kr + dpLocal(3)));
            p.setColor(isEnabled() ? blend(0xFF8A8A8A, WHITE, t) : 0xFF3A3A3A);
            c.drawCircle(cx, r, kr, p);
        }

        float dpLocal(float v) { return getResources().getDisplayMetrics().density * v; }

        static int blend(int a, int b, float t) {
            int ar = (a >> 16) & 0xff, ag = (a >> 8) & 0xff, ab = a & 0xff;
            int br = (b >> 16) & 0xff, bg = (b >> 8) & 0xff, bb = b & 0xff;
            return 0xff000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
        }
    }

    /** a thin slider: red filled part, a knob that grows under the finger */
    static class Slider extends View {
        int value = 100;
        boolean enabledState = true;
        float knobScale = 1f;
        OnInt listener;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Slider(android.content.Context c) { super(c); }

        void setOnChange(OnInt l) { listener = l; }

        int getValue() { return value; }

        void setValue(int v) {
            value = Math.max(0, Math.min(100, v));
            invalidate();
        }

        void setEnabledState(boolean e) {
            enabledState = e;
            setAlpha(e ? 1f : 0.45f);
            invalidate();
        }

        float dpLocal(float v) { return getResources().getDisplayMetrics().density * v; }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!enabledState) return false;
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_MOVE:
                    knobScale = 1.35f;
                    float pad = dpLocal(12);
                    float frac = (e.getX() - pad) / Math.max(1f, getWidth() - 2 * pad);
                    int v = Math.round(Math.max(0f, Math.min(1f, frac)) * 100f);
                    if (v != value) {
                        value = v;
                        if (listener != null) listener.on(v);
                    }
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    knobScale = 1f;
                    invalidate();
                    performClick();
                    return true;
            }
            return false;
        }

        @Override public boolean performClick() { super.performClick(); return true; }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float pad = dpLocal(12);
            float cy = h / 2f;
            float th = dpLocal(3);
            p.setColor(0xFF2A2A2A);
            c.drawRoundRect(new RectF(pad, cy - th / 2, w - pad, cy + th / 2), th, th, p);
            float x = pad + (w - 2 * pad) * (value / 100f);
            p.setColor(RED);
            c.drawRoundRect(new RectF(pad, cy - th / 2, Math.max(pad + th, x), cy + th / 2), th, th, p);
            float kr = dpLocal(9) * knobScale;
            p.setColor(0x33FFFFFF);
            c.drawCircle(x, cy, kr + dpLocal(3), p);
            p.setColor(WHITE);
            c.drawCircle(x, cy, kr, p);
            p.setColor(RED);
            c.drawCircle(x, cy, kr * 0.45f, p);
        }
    }

    /** the little dot in the button and the pulse while recording */
    static class Dot extends View {
        boolean recording;
        float phase;
        ValueAnimator anim;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Dot(android.content.Context c) { super(c); }

        void setRecording(boolean r) {
            if (recording == r) return;
            recording = r;
            if (anim != null) {
                anim.cancel();
                anim = null;
            }
            if (r) {
                anim = ValueAnimator.ofFloat(0f, 1f);
                anim.setDuration(1400);
                anim.setRepeatCount(ValueAnimator.INFINITE);
                anim.addUpdateListener(a -> {
                    phase = (float) a.getAnimatedValue();
                    invalidate();
                });
                anim.start();
            } else {
                phase = 0f;
                invalidate();
            }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float r = Math.min(w, h) / 2f;
            if (recording) {
                p.setColor(0x66FFFFFF);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(getResources().getDisplayMetrics().density * 1.6f);
                c.drawCircle(cx, cy, r * (0.55f + 0.45f * phase), p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(WHITE);
                c.drawCircle(cx, cy, r * 0.42f, p);
            } else {
                p.setColor(0xFFFFFFFF);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(getResources().getDisplayMetrics().density * 1.8f);
                c.drawCircle(cx, cy, r * 0.55f, p);
                p.setStyle(Paint.Style.FILL);
            }
        }
    }
}
