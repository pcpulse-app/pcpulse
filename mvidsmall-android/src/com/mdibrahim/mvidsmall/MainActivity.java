package com.mdibrahim.mvidsmall;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {

    private static final int REQ_PICK = 21;

    private TextView fileName, fileDetails, emptyHint, resultText, runBtn, shareBtn;
    private ProgressBar progress;
    private View[] chips;

    private File source;
    private VideoProbe probe;
    private long targetBytes = 15L * 1024 * 1024;
    private int targetChip = 1;
    private Uri resultUri;
    private String resultName;
    private boolean busy;
    private final AtomicBoolean cancel = new AtomicBoolean(false);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        fileName = findViewById(R.id.fileName);
        fileDetails = findViewById(R.id.fileDetails);
        emptyHint = findViewById(R.id.emptyHint);
        resultText = findViewById(R.id.resultText);
        runBtn = findViewById(R.id.runBtn);
        shareBtn = findViewById(R.id.shareBtn);
        progress = findViewById(R.id.progress);
        chips = new View[]{findViewById(R.id.chip8), findViewById(R.id.chip15),
                findViewById(R.id.chip25), findViewById(R.id.chipHalf)};

        String vn = "1.0.0";
        try {
            vn = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        ((TextView) findViewById(R.id.versionText)).setText(getString(R.string.version, vn));

        findViewById(R.id.pickBtn).setOnClickListener(v -> pickVideo());
        runBtn.setOnClickListener(v -> startCompress());
        shareBtn.setOnClickListener(v -> shareResult());
        for (int i = 0; i < chips.length; i++) {
            final int idx = i;
            chips[i].setOnClickListener(v -> setChip(idx));
        }
        setChip(1);
        refreshUi();
    }

    private void setChip(int idx) {
        targetChip = idx;
        for (int i = 0; i < chips.length; i++) {
            boolean on = i == idx;
            chips[i].setSelected(on);
            ((TextView) chips[i]).setTextColor(on ? 0xFFFFFFFF : 0xFF141414);
        }
        targetBytes = idx == 0 ? 8L * 1024 * 1024
                : idx == 1 ? 15L * 1024 * 1024
                : idx == 2 ? 25L * 1024 * 1024
                : (probe != null ? Math.max(1024 * 1024, probe.bytes / 2) : 15L * 1024 * 1024);
    }

    private void pickVideo() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("video/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (Exception e) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        File f = copyIn(data.getData());
        if (f == null) {
            Toast.makeText(this, R.string.err_open, Toast.LENGTH_LONG).show();
            return;
        }
        source = f;
        probe = VideoProbe.read(this, f, queryName(data.getData()));
        resultUri = null;
        resultText.setVisibility(View.GONE);
        shareBtn.setVisibility(View.GONE);
        if (targetChip == 3) setChip(3);
        refreshUi();
    }

    private String queryName(Uri uri) {
        try (android.database.Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (i >= 0) return c.getString(i);
            }
        } catch (Exception ignored) {
        }
        return "video.mp4";
    }

    private File copyIn(Uri uri) {
        try {
            File f = new File(getCacheDir(), "in_" + System.currentTimeMillis() + ".mp4");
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

    private void refreshUi() {
        boolean has = probe != null;
        fileName.setVisibility(has ? View.VISIBLE : View.GONE);
        fileDetails.setVisibility(has ? View.VISIBLE : View.GONE);
        emptyHint.setVisibility(has ? View.GONE : View.VISIBLE);
        runBtn.setVisibility(has ? View.VISIBLE : View.GONE);
        if (has) {
            fileName.setText(probe.displayName);
            fileDetails.setText(getString(R.string.details, VideoProbe.human(probe.bytes),
                    probe.prettyDuration(), probe.width, probe.height));
        }
    }

    private void startCompress() {
        if (busy || probe == null || source == null) return;
        RatePlan.Plan plan = RatePlan.plan(probe.durationMs, probe.bytes, targetBytes,
                probe.hasAudio ? probe.audioBitrate : 0, probe.videoBitrate);
        if (plan.copyOnly) {
            resultText.setText(R.string.already);
            resultText.setVisibility(View.VISIBLE);
            return;
        }
        busy = true;
        runBtn.setEnabled(false);
        progress.setProgress(0);
        progress.setVisibility(View.VISIBLE);
        resultText.setText(R.string.working);
        resultText.setVisibility(View.VISIBLE);
        shareBtn.setVisibility(View.GONE);

        final File out = new File(getCacheDir(), "out_" + System.currentTimeMillis() + ".mp4");
        final int fps = 30;
        final RatePlan.Plan p = plan;
        new Thread(() -> {
            try {
                Transcoder.run(source, out, p.videoBitrate, fps, percent -> runOnUiThread(() -> progress.setProgress(percent)), cancel);
                // refuse to hand back a file that is not a readable video
                VideoProbe check = VideoProbe.read(MainActivity.this, out, "result");
                if (out.length() < 2048 || check.durationMs <= 0) {
                    out.delete();
                    throw new Exception("output failed the sanity check");
                }
                final Uri published = publish(out);
                runOnUiThread(() -> {
                    busy = false;
                    runBtn.setEnabled(true);
                    progress.setVisibility(View.GONE);
                    resultUri = published;
                    resultName = "M vid small " + System.currentTimeMillis() + ".mp4";
                    resultText.setText(getString(R.string.result, VideoProbe.human(probe.bytes), VideoProbe.human(out.length())));
                    resultText.setVisibility(View.VISIBLE);
                    shareBtn.setVisibility(published != null ? View.VISIBLE : View.GONE);
                    Toast.makeText(this, R.string.saved, Toast.LENGTH_LONG).show();
                });
            } catch (final Exception e) {
                runOnUiThread(() -> {
                    busy = false;
                    runBtn.setEnabled(true);
                    progress.setVisibility(View.GONE);
                    resultText.setText(R.string.err_run);
                    resultText.setVisibility(View.VISIBLE);
                });
            }
        }).start();
    }

    /** Copies the result into Movies / M vid small and returns a shareable uri. */
    private Uri publish(File f) {
        String name = "M vid small " + System.currentTimeMillis() + ".mp4";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/M vid small");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri item = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
                if (item != null) {
                    OutputStream os = getContentResolver().openOutputStream(item);
                    copy(new FileInputStream(f), os);
                    ContentValues done = new ContentValues();
                    done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    getContentResolver().update(item, done, null, null);
                    return item;
                }
            }
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "M vid small");
            if (!dir.exists()) dir.mkdirs();
            File dest = new File(dir, name);
            copy(new FileInputStream(f), new FileOutputStream(dest));
            return FileBox.uriFor(this, dest);
        } catch (Exception e) {
            return null;
        }
    }

    private static void copy(InputStream in, OutputStream out) throws Exception {
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.close();
    }

    private void shareResult() {
        if (resultUri == null) return;
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("video/mp4");
        share.putExtra(Intent.EXTRA_STREAM, resultUri);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(share, getString(R.string.share)));
    }
}
