package com.mdibrahim.mdesign;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_OPEN = 11;
    private static final int REQ_SAVE = 12;
    private static final long MAX_BYTES = 96L * 1024 * 1024;
    private static final long MAX_PIXELS = 24_000_000L;

    private Button pickBtn, saveBtn, openBtn;
    private ImageView preview;
    private TextView emptyHint, infoText, kindText, recentEmpty;
    private LinearLayout recentRow;

    private Bitmap current;
    private String currentName = "";
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        pickBtn = (Button) findViewById(R.id.pickBtn);
        saveBtn = (Button) findViewById(R.id.saveBtn);
        openBtn = (Button) findViewById(R.id.openBtn);
        preview = (ImageView) findViewById(R.id.preview);
        emptyHint = (TextView) findViewById(R.id.emptyHint);
        infoText = (TextView) findViewById(R.id.infoText);
        kindText = (TextView) findViewById(R.id.kindText);
        recentEmpty = (TextView) findViewById(R.id.recentEmpty);
        recentRow = (LinearLayout) findViewById(R.id.recentRow);

        pickBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pick(); }
        });
        saveBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { savePreview(); }
        });
        openBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { clearPreview(); }
        });

        refreshRecent();

        Intent in = getIntent();
        if (in != null && Intent.ACTION_VIEW.equals(in.getAction()) && in.getData() != null) {
            open(in.getData());
        }
    }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_OPEN);
        } catch (Exception e) {
            infoText.setText("No file picker on this phone.");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_OPEN && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) { }
            open(uri);
        } else if (req == REQ_SAVE && res == RESULT_OK && data != null && data.getData() != null) {
            writePreviewTo(data.getData());
        }
    }

    private void open(final Uri uri) {
        final String name = displayName(uri);
        infoText.setText("Opening " + name + " ...");
        pickBtn.setEnabled(false);
        new Thread(new Runnable() {
            public void run() {
                Bitmap bmp = null;
                String info = null;
                String kind = "?";
                try {
                    byte[] head = readHead(uri, 32);
                    boolean psd = DesignCore.isPsd(head);
                    boolean pdf = DesignCore.isPdf(head);
                    if (psd) {
                        kind = "PSD";
                        byte[] all = readAll(uri);
                        DesignCore.Psd p = DesignCore.decodePsd(all);
                        String base = name + "  ·  " + p.width + " x " + p.height
                            + "  ·  " + DesignCore.modeName(p.colorMode) + ", " + p.depth + "-bit";
                        if (p.ok && p.argb != null) {
                            if ((long) p.width * p.height > MAX_PIXELS) {
                                if (p.thumbnail != null) {
                                    bmp = BitmapFactory.decodeByteArray(p.thumbnail, 0, p.thumbnail.length);
                                    info = base + "  ·  too big to show at full size, showing the file's own preview";
                                } else {
                                    info = base + "  ·  too big to show on the phone";
                                }
                            } else {
                                bmp = Bitmap.createBitmap(p.argb, p.width, p.height, Bitmap.Config.ARGB_8888);
                                info = base + "  ·  " + DesignCore.compressionName(p.compression)
                                    + "  ·  " + human(all.length);
                            }
                        } else if (p.thumbnail != null) {
                            bmp = BitmapFactory.decodeByteArray(p.thumbnail, 0, p.thumbnail.length);
                            info = base + "  ·  " + (p.error == null ? "" : p.error + "  ·  ")
                                + "showing the file's own small preview";
                        } else {
                            info = base + "  ·  " + (p.error == null ? "could not read the picture" : p.error);
                        }
                    } else if (pdf) {
                        kind = "AI";
                        File tmp = new File(getCacheDir(), "page.pdf");
                        copy(uri, tmp);
                        PdfRenderer.Page page = null;
                        PdfRenderer r = null;
                        ParcelFileDescriptor fd = null;
                        try {
                            fd = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY);
                            r = new PdfRenderer(fd);
                            int count = r.getPageCount();
                            page = r.openPage(0);
                            float scale = Math.min(3f, 2000f / Math.max(page.getWidth(), page.getHeight()));
                            int w = Math.max(1, (int) (page.getWidth() * scale));
                            int h = Math.max(1, (int) (page.getHeight() * scale));
                            Bitmap b2 = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                            b2.eraseColor(Color.WHITE);
                            page.render(b2, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                            bmp = b2;
                            info = name + "  ·  PDF-compatible Illustrator file  ·  " + count
                                + (count == 1 ? " page" : " pages") + "  ·  page 1  ·  " + human(tmp.length());
                        } catch (Exception e) {
                            info = name + "  ·  this AI file has no PDF page inside, so it cannot be previewed on the phone";
                        } finally {
                            try { if (page != null) page.close(); } catch (Exception ignored) { }
                            try { if (r != null) r.close(); } catch (Exception ignored) { }
                            try { if (fd != null) fd.close(); } catch (Exception ignored) { }
                        }
                    } else {
                        info = name + "  ·  that file is not a PSD or an AI file";
                    }
                } catch (OutOfMemoryError e) {
                    info = name + "  ·  not enough memory to open a file this big";
                } catch (Exception e) {
                    info = name + "  ·  could not open it (" + e.getClass().getSimpleName() + ")";
                }
                final Bitmap fb = bmp;
                final String fi = info;
                final String fk = kind;
                ui.post(new Runnable() {
                    public void run() { show(name, uri, fb, fi, fk); }
                });
            }
        }).start();
    }

    private void show(String name, Uri uri, Bitmap bmp, String info, String kind) {
        pickBtn.setEnabled(true);
        current = bmp;
        currentName = name;
        infoText.setText(info);
        kindText.setText(kind);
        if (bmp != null) {
            preview.setImageBitmap(bmp);
            preview.setVisibility(View.VISIBLE);
            emptyHint.setVisibility(View.GONE);
            remember(uri, name);
            refreshRecent();
        } else {
            preview.setVisibility(View.GONE);
            emptyHint.setVisibility(View.VISIBLE);
        }
    }

    private void clearPreview() {
        current = null;
        currentName = "";
        preview.setImageDrawable(null);
        preview.setVisibility(View.GONE);
        emptyHint.setVisibility(View.VISIBLE);
        infoText.setText("Ready.");
        kindText.setText("no file");
    }

    private void savePreview() {
        if (current == null) {
            infoText.setText("Open a file first, then save its preview.");
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/png");
        String base = currentName;
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);
        i.putExtra(Intent.EXTRA_TITLE, base + "-preview.png");
        try {
            startActivityForResult(i, REQ_SAVE);
        } catch (Exception e) {
            infoText.setText("No place to save on this phone.");
        }
    }

    private void writePreviewTo(final Uri uri) {
        final Bitmap bmp = current;
        if (bmp == null) return;
        new Thread(new Runnable() {
            public void run() {
                String msg;
                try {
                    OutputStream out = getContentResolver().openOutputStream(uri);
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
                    out.close();
                    msg = "Preview saved as a PNG.";
                } catch (Exception e) {
                    msg = "Could not save the preview.";
                }
                final String m = msg;
                ui.post(new Runnable() {
                    public void run() { infoText.setText(m); }
                });
            }
        }).start();
    }

    // ---------- recent files ----------

    private SharedPreferences prefs() {
        return getSharedPreferences("recent", MODE_PRIVATE);
    }

    private void remember(Uri uri, String name) {
        List<String> items = new ArrayList<String>();
        String prev = prefs().getString("items", "");
        if (prev.length() > 0) {
            for (String s : prev.split("\n")) {
                if (s.trim().length() > 0 && !s.startsWith(uri.toString() + "\t")) items.add(s);
            }
        }
        items.add(0, uri.toString() + "\t" + name);
        while (items.size() > 5) items.remove(items.size() - 1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(items.get(i));
        }
        prefs().edit().putString("items", sb.toString()).apply();
    }

    private void refreshRecent() {
        recentRow.removeAllViews();
        String prev = prefs().getString("items", "");
        if (prev.trim().length() == 0) {
            recentRow.setVisibility(View.GONE);
            recentEmpty.setVisibility(View.VISIBLE);
            return;
        }
        recentRow.setVisibility(View.VISIBLE);
        recentEmpty.setVisibility(View.GONE);
        for (String line : prev.split("\n")) {
            if (line.trim().length() == 0) continue;
            String[] parts = line.split("\t");
            if (parts.length < 2) continue;
            final Uri u = Uri.parse(parts[0]);
            String label = parts[1];
            if (label.length() > 15) label = label.substring(0, 15) + "...";
            TextView chip = new TextView(this);
            chip.setText(label);
            chip.setTextSize(11);
            chip.setTextColor(0xFF141414);
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(6);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { open(u); }
            });
            recentRow.addView(chip);
        }
    }

    // ---------- io helpers ----------

    private String displayName(Uri uri) {
        String name = null;
        try {
            android.database.Cursor c = getContentResolver().query(uri, null, null, null, null);
            if (c != null) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (c.moveToFirst() && idx >= 0) name = c.getString(idx);
                c.close();
            }
        } catch (Exception ignored) { }
        if (name == null) {
            String p = uri.getLastPathSegment();
            name = p == null ? "file" : p;
        }
        return name;
    }

    private byte[] readHead(Uri uri, int n) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[n];
        int got = in.read(buf);
        in.close();
        if (got > 0) out.write(buf, 0, got);
        return out.toByteArray();
    }

    private byte[] readAll(Uri uri) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        long total = 0;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            total += n;
            if (total > MAX_BYTES) {
                in.close();
                throw new java.io.IOException("file too large");
            }
        }
        in.close();
        return out.toByteArray();
    }

    private void copy(Uri uri, File dst) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        FileOutputStream out = new FileOutputStream(dst);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.close();
    }

    private String human(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.0f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
