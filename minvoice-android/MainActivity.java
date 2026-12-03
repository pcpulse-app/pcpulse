package com.mdibrahim.minvoice;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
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
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    static final String VERSION = "1.0.0";
    static final String PREFIX = "minvoice-android-v";

    final Handler ui = new Handler(Looper.getMainLooper());
    Ui app;
    ReaderView view;
    Vibrator vib;
    Typeface faceBody, faceBold;
    android.graphics.Bitmap logoBmp;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(0);
        w.setNavigationBarColor(0);
        if (Build.VERSION.SDK_INT >= 29) { w.setNavigationBarContrastEnforced(false); w.setStatusBarContrastEnforced(false); }
        if (Build.VERSION.SDK_INT >= 28) w.getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        if (Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false);
        int fl = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= 26) fl |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(fl);

        try { faceBody = Typeface.createFromAsset(getAssets(), "amiri.ttf"); } catch (Exception e) { faceBody = Typeface.DEFAULT; }
        try { faceBold = Typeface.createFromAsset(getAssets(), "amiri_bold.ttf"); } catch (Exception e) { faceBold = Typeface.DEFAULT_BOLD; }
        try { logoBmp = android.graphics.BitmapFactory.decodeStream(getAssets().open("logo.png")); } catch (Exception e) { logoBmp = null; }

        app = new Ui(new Ui.Host() {
            public void vibrate(int ms) {
                try { if (vib != null) vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)); } catch (Exception ignored) {}
            }
            public void text(String title, String value, boolean multiline, Ui.TextCb cb) { askText(title, value, multiline, cb); }
            public void item(String desc, String qty, String unit, Ui.ItemCb cb) { askItem(desc, qty, unit, cb); }
            public void date(long ms, Ui.DateCb cb) { askDate(ms, cb); }
            public void sharePdf(Doc d, Biz biz) { sharePdfFile(d, biz); }
            public void savePdf(Doc d, Biz biz) { savePdfFile(d, biz); }
            public void persist(String text) { writeData(text); }
            public void toast(String s) { Toast.makeText(MainActivity.this, s, Toast.LENGTH_SHORT).show(); }
        });
        app.setFonts(faceBody, faceBold);
        app.logo = logoBmp;
        app.load(readData());

        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        view = new ReaderView(this, app);
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            int t = ins.getSystemWindowInsetTop(), bt = ins.getSystemWindowInsetBottom();
            if (Build.VERSION.SDK_INT >= 28 && ins.getDisplayCutout() != null) t = Math.max(t, ins.getDisplayCutout().getSafeInsetTop());
            final int ft = t, fb = bt;
            synchronized (app) { app.setInsets(ft, fb); }
            return ins;
        });
        setContentView(root);
        root.requestApplyInsets();
        ui.postDelayed(this::doCheck, 5000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        synchronized (app) { app.save(); }
    }

    @Override
    public void onBackPressed() {
        boolean used;
        synchronized (app) { used = app.onBack(); }
        if (!used) super.onBackPressed();
    }

    // ------------------------------------------------------------ storage
    File dataFile() { return new File(getFilesDir(), "docs.txt"); }

    String readData() {
        try {
            InputStream in = new java.io.FileInputStream(dataFile());
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
            in.close();
            return bos.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    void writeData(String text) {
        try {
            File f = dataFile();
            File tmp = new File(getFilesDir(), "docs.tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            out.write(text.getBytes("UTF-8"));
            out.close();
            if (f.exists()) f.delete();
            tmp.renameTo(f);
        } catch (Exception e) {
            Toast.makeText(this, "Could not save: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------ dialogs
    EditText box(String hint, String value, boolean multiline) {
        EditText e = new EditText(this);
        e.setText(value == null ? "" : value);
        e.setHint(hint);
        e.setTextSize(16);
        e.setSingleLine(!multiline);
        if (multiline) {
            e.setMinLines(2);
            e.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        }
        e.setInputType(multiline ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE)
                : InputType.TYPE_CLASS_TEXT);
        e.setSelection(e.getText().length());
        return e;
    }

    void askText(String title, String value, boolean multiline, Ui.TextCb cb) {
        final EditText e = box("", value, multiline);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(18), dp(6), dp(18), 0);
        wrap.addView(e, new LinearLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(wrap)
                .setPositiveButton("OK", (d, x) -> cb.on(e.getText().toString()))
                .setNegativeButton("Cancel", (d, x) -> cb.on(null))
                .show();
        e.requestFocus();
    }

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    void askItem(String desc, String qty, String unit, Ui.ItemCb cb) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(18), dp(6), dp(18), 0);
        final EditText d = box("What is it? (design, logo, banner…)", desc, true);
        final EditText q = box("Quantity", qty, false);
        final EditText u = box("Price per unit", unit, false);
        col.addView(d);
        col.addView(q);
        col.addView(u);
        new AlertDialog.Builder(this)
                .setTitle("Item")
                .setView(col)
                .setPositiveButton("OK", (x, y) -> cb.on(d.getText().toString(), q.getText().toString(), u.getText().toString()))
                .setNegativeButton("Cancel", (x, y) -> cb.on(null, null, null))
                .show();
        d.requestFocus();
    }

    void askDate(long ms, Ui.DateCb cb) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(ms > 0 ? ms : System.currentTimeMillis());
        new DatePickerDialog(this, (v, y, m, d) -> {
            java.util.Calendar n = java.util.Calendar.getInstance();
            n.set(y, m, d, 12, 0, 0);
            cb.on(n.getTimeInMillis());
        }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    // ------------------------------------------------------------ pdf
    byte[] buildPdf(Doc d, Biz biz) throws Exception {
        PdfDocument doc = new PdfDocument();
        Pg p = new Pg();
        p.reg = faceBody;
        p.bold = faceBold;
        p.logo = logoBmp;
        ArrayList<Pdf.Page> pages = Pdf.plan(d, biz, p);
        for (int i = 0; i < pages.size(); i++) {
            PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(595, 842, i + 1).create();
            PdfDocument.Page pg = doc.startPage(info);
            p.begin(pg.getCanvas(), 1f);
            Pdf.draw(p, d, biz, pages, i);
            p.end();
            doc.finishPage(pg);
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        doc.writeTo(bos);
        doc.close();
        return bos.toByteArray();
    }

    String fileName(Doc d) {
        String base = (d.number == null || d.number.trim().isEmpty()) ? "document" : d.number.trim();
        String who = d.clientName == null ? "" : d.clientName.trim();
        StringBuilder b = new StringBuilder();
        for (char c : (base + (who.isEmpty() ? "" : " " + who)).toCharArray()) {
            if (Character.isLetterOrDigit(c) || c == '-' || c == ' ') b.append(c);
            else if (c == '.' || c == '/') b.append('-');
        }
        String s = b.toString().trim().replaceAll("\\s+", " ");
        return (s.isEmpty() ? "document" : s) + ".pdf";
    }

    void sharePdfFile(Doc d, Biz biz) {
        try {
            byte[] bytes = buildPdf(d, biz);
            File dir = new File(getCacheDir(), "share");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, fileName(d));
            FileOutputStream out = new FileOutputStream(f);
            out.write(bytes);
            out.close();
            Uri uri = Uri.parse("content://com.mdibrahim.minvoice.pdf/" + Uri.encode(f.getName()));
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/pdf");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_SUBJECT, d.number + " - " + biz.name);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Share " + fileName(d)));
        } catch (Exception e) {
            Toast.makeText(this, "Could not make the PDF: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    void savePdfFile(Doc d, Biz biz) {
        String name = fileName(d);
        try {
            byte[] bytes = buildPdf(d, biz);
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/M invoice");
                Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (u == null) throw new Exception("Downloads not available");
                OutputStream os = getContentResolver().openOutputStream(u);
                os.write(bytes);
                os.close();
                Toast.makeText(this, "Saved to Downloads/M invoice/" + name, Toast.LENGTH_LONG).show();
            } else {
                File dir = new File(getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "M invoice");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, name);
                FileOutputStream out = new FileOutputStream(f);
                out.write(bytes);
                out.close();
                Toast.makeText(this, "Saved to " + f.getPath(), Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Could not save the PDF: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------ update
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
                c.setRequestProperty("User-Agent", "minvoice");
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
                        if (!tag.startsWith(PREFIX) || j.optBoolean("draft")) continue;
                        String ver = tag.substring(PREFIX.length());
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
                            .setTitle("Update available: " + fLatest)
                            .setMessage("The new version will download, then the installer opens.")
                            .setPositiveButton("Update now", (x, y) -> downloadAndInstall(fApk))
                            .setNegativeButton("Later", null).show();
                }
            });
        }, "update").start();
    }

    void downloadAndInstall(final String url) {
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Downloading…").setView(new ProgressBar(this)).setCancelable(false).create();
        d.show();
        new Thread(() -> {
            boolean ok = false;
            try {
                File f = new File(getCacheDir(), "update.apk");
                HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(10000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "minvoice");
                if (c.getResponseCode() == 200) {
                    InputStream in = c.getInputStream();
                    FileOutputStream out = new FileOutputStream(f);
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
                        Toast.makeText(this, "Allow installing apps from M invoice, then try again", Toast.LENGTH_LONG).show();
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                        return;
                    }
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(Uri.parse("content://com.mdibrahim.minvoice.apk/update.apk"), "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("Could not open the installer: " + e.getMessage()).setPositiveButton("OK", null).show();
                }
            });
        }, "download").start();
    }
}
