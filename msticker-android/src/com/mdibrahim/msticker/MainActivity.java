package com.mdibrahim.msticker;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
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

    private static final int REQ_PICK = 31;
    private static final int SIZE = 512;

    private ImageView preview;
    private TextView emptyHint, countText, addBtn, saveBtn, hint, packEmpty;
    private View modeRow, secondRow, chipFit, chipFill;
    private LinearLayout packRow;

    private Bitmap source;
    private Bitmap sticker;
    private int mode = StickerCore.MODE_FIT;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        preview = findViewById(R.id.preview);
        emptyHint = findViewById(R.id.emptyHint);
        countText = findViewById(R.id.countText);
        addBtn = findViewById(R.id.addBtn);
        saveBtn = findViewById(R.id.saveBtn);
        hint = findViewById(R.id.hint);
        packEmpty = findViewById(R.id.packEmpty);
        modeRow = findViewById(R.id.modeRow);
        secondRow = findViewById(R.id.secondRow);
        chipFit = findViewById(R.id.chipFit);
        chipFill = findViewById(R.id.chipFill);
        packRow = findViewById(R.id.packRow);

        String vn = "1.0.0";
        try {
            vn = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        ((TextView) findViewById(R.id.versionText)).setText(getString(R.string.version, vn));

        findViewById(R.id.pickBtn).setOnClickListener(v -> pick());
        findViewById(R.id.waBtn).setOnClickListener(v -> openWhatsApp());
        addBtn.setOnClickListener(v -> addToPack());
        saveBtn.setOnClickListener(v -> saveSticker());
        chipFit.setOnClickListener(v -> setMode(StickerCore.MODE_FIT));
        chipFill.setOnClickListener(v -> setMode(StickerCore.MODE_FILL));

        setMode(StickerCore.MODE_FIT);
        refreshPack();
    }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(i, REQ_PICK);
        } catch (Exception e) {
            Toast.makeText(this, R.string.err_open, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        Bitmap b = load(data.getData());
        if (b == null) {
            Toast.makeText(this, R.string.err_open, Toast.LENGTH_LONG).show();
            return;
        }
        if (source != null) source.recycle();
        source = b;
        rebuild();
    }

    private Bitmap load(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, o);
            if (in != null) in.close();
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / (sample * 2) > 2000) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            o2.inPreferredConfig = Bitmap.Config.ARGB_8888;
            in = getContentResolver().openInputStream(uri);
            Bitmap b = BitmapFactory.decodeStream(in, null, o2);
            if (in != null) in.close();
            return b;
        } catch (Exception e) {
            return null;
        }
    }

    private void setMode(int m) {
        mode = m;
        boolean fit = m == StickerCore.MODE_FIT;
        chipFit.setSelected(fit);
        chipFill.setSelected(!fit);
        ((TextView) chipFit).setTextColor(fit ? 0xFFFFFFFF : 0xFF141414);
        ((TextView) chipFill).setTextColor(fit ? 0xFF141414 : 0xFFFFFFFF);
        if (source != null) rebuild();
    }

    private void rebuild() {
        if (source == null) return;
        if (sticker != null) sticker.recycle();
        int w = source.getWidth(), h = source.getHeight();
        int[] px = new int[w * h];
        source.getPixels(px, 0, w, 0, 0, w, h);
        int[] out = StickerCore.square(px, w, h, SIZE, mode, 0);
        sticker = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        sticker.setPixels(out, 0, SIZE, 0, 0, SIZE, SIZE);

        preview.setImageBitmap(sticker);
        emptyHint.setVisibility(View.GONE);
        modeRow.setVisibility(View.VISIBLE);
        addBtn.setVisibility(View.VISIBLE);
        secondRow.setVisibility(View.VISIBLE);
    }

    private void addToPack() {
        if (sticker == null) return;
        File f = StickerPack.add(this, sticker);
        if (f == null) {
            Toast.makeText(this, R.string.full, Toast.LENGTH_LONG).show();
            return;
        }
        hint.setVisibility(View.VISIBLE);
        Toast.makeText(this, R.string.added, Toast.LENGTH_LONG).show();
        refreshPack();
    }

    private void refreshPack() {
        List<File> list = StickerPack.stickers(this);
        countText.setText(getString(R.string.count, list.size()));
        packRow.removeAllViews();
        packRow.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
        packEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        float d = getResources().getDisplayMetrics().density;
        int shown = Math.min(list.size(), 5);
        for (int i = 0; i < shown; i++) {
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (56 * d), (int) (56 * d));
            lp.rightMargin = (int) (8 * d);
            iv.setLayoutParams(lp);
            iv.setBackgroundResource(R.drawable.bg_checker);
            iv.setImageBitmap(BitmapFactory.decodeFile(list.get(i).getAbsolutePath()));
            packRow.addView(iv);
        }
        if (list.size() > shown) {
            TextView more = new TextView(this);
            more.setText("+" + (list.size() - shown));
            more.setTextColor(0xFF6B6B6B);
            more.setTextSize(12);
            packRow.addView(more);
        }
        if (!list.isEmpty()) hint.setVisibility(View.VISIBLE);
    }

    private void saveSticker() {
        if (sticker == null) return;
        String name = "M Sticker " + System.currentTimeMillis() + ".webp";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "image/webp");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/M Sticker");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri item = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (item != null) {
                    java.io.OutputStream os = getContentResolver().openOutputStream(item);
                    sticker.compress(Bitmap.CompressFormat.WEBP, 90, os);
                    os.close();
                    ContentValues done = new ContentValues();
                    done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    getContentResolver().update(item, done, null, null);
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "M Sticker");
                if (!dir.exists()) dir.mkdirs();
                FileOutputStream fos = new FileOutputStream(new File(dir, name));
                sticker.compress(Bitmap.CompressFormat.WEBP, 90, fos);
                fos.close();
            }
            Toast.makeText(this, R.string.saved, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.err_open, Toast.LENGTH_LONG).show();
        }
    }

    private void openWhatsApp() {
        Intent i = getPackageManager().getLaunchIntentForPackage("com.whatsapp");
        if (i == null) i = getPackageManager().getLaunchIntentForPackage("com.whatsapp.w4b");
        if (i == null) {
            Toast.makeText(this, R.string.no_wa, Toast.LENGTH_LONG).show();
            return;
        }
        startActivity(i);
    }
}
