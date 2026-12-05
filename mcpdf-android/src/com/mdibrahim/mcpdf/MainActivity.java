package com.mdibrahim.mcpdf;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_CAMERA = 11;
    private static final int REQ_IMPORT = 12;

    private LinearLayout pageArea;
    private TextView emptyHint, pageCount, pdfBtn;
    private File pendingCapture;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        pageArea = findViewById(R.id.pageArea);
        emptyHint = findViewById(R.id.emptyHint);
        pageCount = findViewById(R.id.pageCount);
        pdfBtn = findViewById(R.id.pdfBtn);

        String vn = "1.0.0";
        try {
            vn = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        ((TextView) findViewById(R.id.versionText)).setText(getString(R.string.version, vn));

        findViewById(R.id.scanBtn).setOnClickListener(v -> startCamera());
        findViewById(R.id.importBtn).setOnClickListener(v -> startImport());
        pdfBtn.setOnClickListener(v -> makePdf());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void startCamera() {
        pendingCapture = PageStore.newTemp(this);
        Uri out = FileBox.uriFor(this, pendingCapture);
        Intent i = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, out);
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(i, REQ_CAMERA);
        } catch (Exception e) {
            Toast.makeText(this, R.string.camera_missing, Toast.LENGTH_LONG).show();
        }
    }

    private void startImport() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK) return;
        File file = null;
        if (req == REQ_CAMERA) {
            if (pendingCapture != null && pendingCapture.length() > 0) file = pendingCapture;
        } else if (req == REQ_IMPORT && data != null && data.getData() != null) {
            file = copyIn(data.getData());
        }
        if (file == null) {
            Toast.makeText(this, R.string.err_open, Toast.LENGTH_LONG).show();
            return;
        }
        Intent crop = new Intent(this, CropActivity.class);
        crop.putExtra("path", file.getAbsolutePath());
        startActivity(crop);
    }

    private File copyIn(Uri uri) {
        try {
            File f = PageStore.newTemp(this);
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) return null;
            FileOutputStream out = new FileOutputStream(f);
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            out.close();
            return f;
        } catch (Exception e) {
            return null;
        }
    }

    private void refresh() {
        List<File> pages = PageStore.list(this);
        pageArea.removeAllViews();
        if (pages.isEmpty()) {
            pageArea.setVisibility(View.GONE);
            emptyHint.setVisibility(View.VISIBLE);
            pageCount.setText("");
            pdfBtn.setVisibility(View.GONE);
            return;
        }
        pageArea.setVisibility(View.VISIBLE);
        emptyHint.setVisibility(View.GONE);
        pdfBtn.setVisibility(View.VISIBLE);
        pageCount.setText(getString(R.string.pages_count, pages.size()));

        int cols = 3;
        float d = getResources().getDisplayMetrics().density;
        LinearLayout row = null;
        for (int i = 0; i < pages.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rp.bottomMargin = (int) (8 * d);
                row.setLayoutParams(rp);
                pageArea.addView(row);
            }
            final File page = pages.get(i);
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            cp.rightMargin = (int) (8 * d);
            cell.setLayoutParams(cp);

            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, (int) (118 * d)));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundResource(R.drawable.bg_page);
            Bitmap t = PageStore.thumb(page, 320);
            if (t != null) iv.setImageBitmap(t);
            cell.addView(iv);

            TextView del = new TextView(this);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            dp.gravity = Gravity.END;
            del.setLayoutParams(dp);
            del.setText("Delete");
            del.setTextSize(11);
            del.setTextColor(0xFF940000);
            del.setTypeface(Typeface.DEFAULT_BOLD);
            del.setPadding(0, (int) (4 * d), 0, (int) (2 * d));
            del.setOnClickListener(v -> {
                PageStore.delete(this, page);
                refresh();
            });
            cell.addView(del);

            row.addView(cell);
        }
        // keep the last row aligned with empty cells
        int rem = pages.size() % cols;
        if (rem != 0 && row != null) {
            for (int i = rem; i < cols; i++) {
                View spacer = new View(this);
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, 1, 1f);
                sp.rightMargin = (int) (8 * d);
                spacer.setLayoutParams(sp);
                row.addView(spacer);
            }
        }
    }

    private void makePdf() {
        List<File> pages = PageStore.list(this);
        if (pages.isEmpty()) return;
        pdfBtn.setEnabled(false);
        pdfBtn.setText(R.string.working);
        new Thread(() -> {
            try {
                final PdfExport.Result r = PdfExport.build(this, pages);
                runOnUiThread(() -> {
                    pdfBtn.setEnabled(true);
                    pdfBtn.setText(R.string.make_pdf);
                    Toast.makeText(this, R.string.saved, Toast.LENGTH_LONG).show();
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("application/pdf");
                    share.putExtra(Intent.EXTRA_STREAM, r.shareUri);
                    share.putExtra(Intent.EXTRA_SUBJECT, r.displayName);
                    share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(share, getString(R.string.share_pdf)));
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    pdfBtn.setEnabled(true);
                    pdfBtn.setText(R.string.make_pdf);
                    Toast.makeText(this, R.string.err_pdf, Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }
}
