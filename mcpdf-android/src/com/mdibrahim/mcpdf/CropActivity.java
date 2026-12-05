package com.mdibrahim.mcpdf;

import android.app.Activity;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

public class CropActivity extends Activity {

    private ImageView preview;
    private CropView cropView;
    private ProgressBar busy;
    private TextView busyText;
    private TextView chipColour, chipGrey, chipBw;
    private TextView addBtn, adjustBtn;
    private View[] chips;

    private Bitmap work;
    private float[] quad;
    private int mode = CpdfCore.MODE_COLOUR;
    private boolean adjusting = false;
    private boolean working = false;
    private int renderToken = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_crop);

        preview = findViewById(R.id.preview);
        cropView = findViewById(R.id.cropView);
        busy = findViewById(R.id.busy);
        busyText = findViewById(R.id.busyText);
        chipColour = findViewById(R.id.chipColour);
        chipGrey = findViewById(R.id.chipGrey);
        chipBw = findViewById(R.id.chipBw);
        addBtn = findViewById(R.id.addBtn);
        adjustBtn = findViewById(R.id.adjustBtn);
        chips = new View[]{chipColour, chipGrey, chipBw};

        String path = getIntent().getStringExtra("path");
        work = path == null ? null : PageStore.load(new File(path), 2000);
        if (work == null) {
            Toast.makeText(this, R.string.err_open, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        findViewById(R.id.cancelBtn).setOnClickListener(v -> finish());
        addBtn.setOnClickListener(v -> addPage());
        adjustBtn.setOnClickListener(v -> toggleAdjust());
        findViewById(R.id.autoBtn).setOnClickListener(v -> autoDetect());

        chipColour.setOnClickListener(v -> setMode(CpdfCore.MODE_COLOUR));
        chipGrey.setOnClickListener(v -> setMode(CpdfCore.MODE_GREY));
        chipBw.setOnClickListener(v -> setMode(CpdfCore.MODE_BW));

        cropView.setBitmap(work);
        cropView.setListener(q -> {
            quad = q;
            renderPreview();
        });

        setMode(CpdfCore.MODE_COLOUR);
        autoDetect();
    }

    private void autoDetect() {
        final Bitmap src = work;
        busy.setVisibility(View.VISIBLE);
        new Thread(() -> {
            int w = src.getWidth(), h = src.getHeight();
            int[] px = new int[w * h];
            src.getPixels(px, 0, w, 0, 0, w, h);
            CpdfCore.Quad q = CpdfCore.detect(px, w, h);
            final float[] found;
            if (q == null) {
                float mx = w * 0.04f, my = h * 0.04f;
                found = new float[]{mx, my, w - mx, my, w - mx, h - my, mx, h - my};
            } else {
                found = q.flat();
            }
            runOnUiThread(() -> {
                quad = found;
                cropView.setQuad(found);
                busy.setVisibility(View.GONE);
                renderPreview();
            });
        }).start();
    }

    private void setMode(int m) {
        mode = m;
        for (int i = 0; i < chips.length; i++) {
            boolean on = i == m;
            chips[i].setSelected(on);
            ((TextView) chips[i]).setTextColor(on ? 0xFFFFFFFF : 0xFF141414);
        }
        if (!adjusting) renderPreview();
    }

    private void toggleAdjust() {
        adjusting = !adjusting;
        if (adjusting) {
            cropView.setQuad(quad);
            cropView.setVisibility(View.VISIBLE);
            preview.setVisibility(View.INVISIBLE);
            adjustBtn.setText(R.string.done);
        } else {
            cropView.setVisibility(View.GONE);
            preview.setVisibility(View.VISIBLE);
            adjustBtn.setText(R.string.adjust);
            renderPreview();
        }
    }

    private void renderPreview() {
        if (work == null || quad == null || adjusting) return;
        final int token = ++renderToken;
        final float[] q = quad.clone();
        final int m = mode;
        busy.setVisibility(View.VISIBLE);
        busyText.setVisibility(View.VISIBLE);
        new Thread(() -> {
            Bitmap out = process(work, q, m, 1000);
            runOnUiThread(() -> {
                if (token != renderToken) { if (out != null) out.recycle(); return; }
                busy.setVisibility(View.GONE);
                busyText.setVisibility(View.GONE);
                if (out != null) preview.setImageBitmap(out);
            });
        }).start();
    }

    /** Warp + enhance a copy of src scaled so its long side is at most maxSide. */
    static Bitmap process(Bitmap src, float[] quad, int mode, int maxSide) {
        int w = src.getWidth(), h = src.getHeight();
        float k = Math.min(1f, maxSide / (float) Math.max(w, h));
        Bitmap use = src;
        if (k < 1f) {
            use = Bitmap.createScaledBitmap(src, Math.max(16, Math.round(w * k)), Math.max(16, Math.round(h * k)), true);
        }
        int uw = use.getWidth(), uh = use.getHeight();
        float[] q = new float[8];
        for (int i = 0; i < 8; i += 2) {
            q[i] = quad[i] * uw / (float) w;
            q[i + 1] = quad[i + 1] * uh / (float) h;
        }
        int[] px = new int[uw * uh];
        use.getPixels(px, 0, uw, 0, 0, uw, uh);
        CpdfCore.Quad cq = new CpdfCore.Quad(
                new float[]{q[0], q[2], q[4], q[6]},
                new float[]{q[1], q[3], q[5], q[7]});
        int[] size = new int[2];
        int[] warped = CpdfCore.warp(px, uw, uh, cq, size);
        int[] done = CpdfCore.enhance(warped, size[0], size[1], mode);
        Bitmap out = Bitmap.createBitmap(size[0], size[1], Bitmap.Config.ARGB_8888);
        out.setPixels(done, 0, size[0], 0, 0, size[0], size[1]);
        if (use != src) use.recycle();
        return out;
    }

    private void addPage() {
        if (working || work == null || quad == null) return;
        working = true;
        addBtn.setEnabled(false);
        busy.setVisibility(View.VISIBLE);
        busyText.setVisibility(View.VISIBLE);
        final float[] q = quad.clone();
        final int m = mode;
        new Thread(() -> {
            Bitmap out = process(work, q, m, 2000);
            try {
                PageStore.add(CropActivity.this, out, 90);
            } catch (Exception e) {
                // fall through: report below
            }
            if (out != null) out.recycle();
            runOnUiThread(() -> {
                busy.setVisibility(View.GONE);
                busyText.setVisibility(View.GONE);
                setResult(RESULT_OK);
                finish();
            });
        }).start();
    }
}
