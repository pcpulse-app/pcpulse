package com.mdibrahim.mremovebg;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQ_PICK = 11;
    private static final int REQ_CAPTURE = 12;
    private static final int REQ_WRITE = 13;
    private static final int WORK_SIDE = 1600;

    private ImageView preview;
    private TextView emptyHint;
    private TextView working;
    private TextView chipAfter;
    private TextView chipBefore;
    private ProgressBar progress;
    private LinearLayout actions;
    private View chips;
    private Button btnChoose;
    private Button btnCapture;
    private Button btnSave;
    private Button btnShare;

    private Bitmap original;
    private Bitmap cutout;
    private boolean showAfter = true;
    private boolean busy = false;
    private Uri captureUri;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_main);

        preview = findViewById(R.id.preview);
        emptyHint = findViewById(R.id.emptyHint);
        working = findViewById(R.id.working);
        progress = findViewById(R.id.progress);
        actions = findViewById(R.id.actions);
        chips = findViewById(R.id.chips);
        chipAfter = findViewById(R.id.chipAfter);
        chipBefore = findViewById(R.id.chipBefore);
        btnChoose = findViewById(R.id.btnChoose);
        btnCapture = findViewById(R.id.btnCapture);
        btnSave = findViewById(R.id.btnSave);
        btnShare = findViewById(R.id.btnShare);
        TextView versionText = findViewById(R.id.versionText);

        try {
            String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            versionText.setText(getString(R.string.version, v));
        } catch (PackageManager.NameNotFoundException e) {
            versionText.setText("");
        }

        btnChoose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (busy) return;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.setType("image/*");
                i.addCategory(Intent.CATEGORY_OPENABLE);
                try {
                    startActivityForResult(Intent.createChooser(i, getString(R.string.choose)), REQ_PICK);
                } catch (Exception e) {
                    toast(R.string.no_app);
                }
            }
        });

        btnCapture.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (busy) return;
                captureUri = ImageUtil.captureTarget(MainActivity.this);
                Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                i.putExtra(MediaStore.EXTRA_OUTPUT, captureUri);
                i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if (i.resolveActivity(getPackageManager()) == null) {
                    toast(R.string.no_app);
                    return;
                }
                startActivityForResult(i, REQ_CAPTURE);
            }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (cutout == null || busy) return;
                if (Build.VERSION.SDK_INT < 29
                        && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_WRITE);
                    return;
                }
                doSave();
            }
        });

        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (cutout == null || busy) return;
                doShare();
            }
        });

        chipAfter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setShowing(true);
            }
        });
        chipBefore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setShowing(false);
            }
        });
    }

    private void setShowing(boolean after) {
        showAfter = after;
        chipAfter.setBackgroundResource(after ? R.drawable.bg_chip_on : R.drawable.bg_chip);
        chipAfter.setTextColor(getColor(after ? R.color.red : R.color.muted));
        chipBefore.setBackgroundResource(after ? R.drawable.bg_chip : R.drawable.bg_chip_on);
        chipBefore.setTextColor(getColor(after ? R.color.muted : R.color.red));
        if (after) {
            preview.setImageBitmap(cutout);
        } else {
            preview.setImageBitmap(original);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK) return;
        Uri uri = null;
        if (req == REQ_PICK && data != null && data.getData() != null) uri = data.getData();
        if (req == REQ_CAPTURE) uri = captureUri;
        if (uri == null) return;
        start(uri);
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] granted) {
        if (req == REQ_WRITE && granted.length > 0 && granted[0] == PackageManager.PERMISSION_GRANTED) {
            doSave();
        } else {
            toast(R.string.err_run);
        }
    }

    private void start(final Uri uri) {
        setBusy(true);
        new Thread(new Runnable() {
            @Override
            public void run() {
                Bitmap src = null;
                try {
                    src = ImageUtil.load(MainActivity.this, uri, WORK_SIDE);
                } catch (Throwable t) {
                    final boolean mem = t instanceof OutOfMemoryError;
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false);
                            toast(mem ? R.string.err_mem : R.string.err_load);
                        }
                    });
                    return;
                }
                final Bitmap loaded = src;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (original != null && original != cutout) original.recycle();
                        original = loaded;
                        cutout = null;
                        actions.setVisibility(View.GONE);
                        chips.setVisibility(View.GONE);
                        emptyHint.setVisibility(View.GONE);
                        preview.setImageBitmap(original);
                    }
                });
                runModel(loaded);
            }
        }).start();
    }

    private void runModel(final Bitmap work) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    SegEngine.ensure(MainActivity.this);
                    float[] raw = SegEngine.runMask(work);
                    float[] alpha = GuidedFilter.normaliseLevels(raw, 0.25f, 0.75f);
                    float[] guide = SegEngine.guide(work);
                    float[] refined = GuidedFilter.refine(guide, alpha, SegEngine.SIZE, SegEngine.SIZE, 6, 1e-4f);
                    final Bitmap out = ImageUtil.applyAlpha(work, refined, SegEngine.SIZE, SegEngine.SIZE);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            cutout = out;
                            setBusy(false);
                            chips.setVisibility(View.VISIBLE);
                            actions.setVisibility(View.VISIBLE);
                            setShowing(true);
                        }
                    });
                } catch (final Throwable t) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false);
                            toast(t instanceof OutOfMemoryError ? R.string.err_mem : R.string.err_run);
                        }
                    });
                }
            }
        }).start();
    }

    private void setBusy(boolean b) {
        busy = b;
        progress.setVisibility(b ? View.VISIBLE : View.GONE);
        working.setVisibility(b ? View.VISIBLE : View.GONE);
        btnChoose.setEnabled(!b);
        btnCapture.setEnabled(!b);
        btnSave.setEnabled(!b);
        btnShare.setEnabled(!b);
    }

    private void doSave() {
        final Bitmap bmp = cutout;
        if (bmp == null) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    ImageUtil.savePng(MainActivity.this, bmp);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            toast(R.string.saved);
                        }
                    });
                } catch (Throwable t) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            toast(R.string.err_run);
                        }
                    });
                }
            }
        }).start();
    }

    private void doShare() {
        final Bitmap bmp = cutout;
        if (bmp == null) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final Uri uri = ImageUtil.shareFile(MainActivity.this, bmp);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            Intent send = new Intent(Intent.ACTION_SEND);
                            send.setType("image/png");
                            send.putExtra(Intent.EXTRA_STREAM, uri);
                            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            try {
                                startActivity(Intent.createChooser(send, getString(R.string.share_title)));
                            } catch (Exception e) {
                                toast(R.string.no_app);
                            }
                        }
                    });
                } catch (Throwable t) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            toast(R.string.err_run);
                        }
                    });
                }
            }
        }).start();
    }

    private void toast(int res) {
        Toast.makeText(this, res, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cutout != null) cutout.recycle();
        if (original != null && original != cutout) original.recycle();
    }
}
