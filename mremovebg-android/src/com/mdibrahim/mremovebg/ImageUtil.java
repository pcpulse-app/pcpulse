package com.mdibrahim.mremovebg;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class ImageUtil {

    /** Loads a photo, downsampled to at most maxSide, honouring EXIF rotation. */
    public static Bitmap load(Context ctx, Uri uri, int maxSide) throws Exception {
        ContentResolver cr = ctx.getContentResolver();
        BitmapFactory.Options probe = new BitmapFactory.Options();
        probe.inJustDecodeBounds = true;
        InputStream in = cr.openInputStream(uri);
        BitmapFactory.decodeStream(in, null, probe);
        in.close();
        int sample = 1;
        int longest = Math.max(probe.outWidth, probe.outHeight);
        while (longest / (sample * 2) >= maxSide) sample *= 2;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        in = cr.openInputStream(uri);
        Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
        in.close();
        if (bmp == null) throw new IllegalStateException("decode failed");

        int rot = 0;
        try {
            in = cr.openInputStream(uri);
            ExifInterface exif = new ExifInterface(in);
            int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (o == ExifInterface.ORIENTATION_ROTATE_90) rot = 90;
            else if (o == ExifInterface.ORIENTATION_ROTATE_180) rot = 180;
            else if (o == ExifInterface.ORIENTATION_ROTATE_270) rot = 270;
            in.close();
        } catch (Exception ignored) {
        }
        if (rot != 0) {
            Matrix m = new Matrix();
            m.postRotate(rot);
            Bitmap r = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            if (r != bmp) bmp.recycle();
            bmp = r;
        }
        return limit(bmp, maxSide);
    }

    public static Bitmap limit(Bitmap bmp, int maxSide) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int longest = Math.max(w, h);
        if (longest <= maxSide) return bmp;
        float s = maxSide / (float) longest;
        Bitmap out = Bitmap.createScaledBitmap(bmp, Math.max(1, (int) (w * s)), Math.max(1, (int) (h * s)), true);
        if (out != bmp) bmp.recycle();
        return out;
    }

    /** Upscales the model-resolution alpha to the photo and applies it. */
    public static Bitmap applyAlpha(Bitmap work, float[] alpha, int aw, int ah) {
        int w = work.getWidth(), h = work.getHeight();
        int[] px = new int[w * h];
        work.getPixels(px, 0, w, 0, 0, w, h);
        float sxStep = (float) aw / w;
        float syStep = (float) ah / h;
        for (int y = 0; y < h; y++) {
            float sy = (y + 0.5f) * syStep - 0.5f;
            int y0 = (int) Math.floor(sy);
            float fy = sy - y0;
            if (y0 < 0) { y0 = 0; fy = 0; }
            int y1 = Math.min(ah - 1, y0 + 1);
            int row0 = y0 * aw, row1 = y1 * aw;
            for (int x = 0; x < w; x++) {
                float sx = (x + 0.5f) * sxStep - 0.5f;
                int x0 = (int) Math.floor(sx);
                float fx = sx - x0;
                if (x0 < 0) { x0 = 0; fx = 0; }
                int x1 = Math.min(aw - 1, x0 + 1);
                float a = alpha[row0 + x0] * (1 - fx) * (1 - fy)
                        + alpha[row0 + x1] * fx * (1 - fy)
                        + alpha[row1 + x0] * (1 - fx) * fy
                        + alpha[row1 + x1] * fx * fy;
                if (a < 0) a = 0;
                if (a > 1) a = 1;
                int ai = (int) (a * 255f + 0.5f);
                int c = px[y * w + x];
                px[y * w + x] = (ai << 24) | (c & 0x00FFFFFF);
            }
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, w, 0, 0, w, h);
        return out;
    }

    /** Writes the cutout into Pictures / M remove BG and returns a human readable note. */
    public static String savePng(Context ctx, Bitmap bmp) throws Exception {
        String name = "cutout_" + System.currentTimeMillis() + ".png";
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/M remove BG");
            Uri uri = ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IllegalStateException("insert failed");
            OutputStream os = ctx.getContentResolver().openOutputStream(uri);
            bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.close();
            return "Pictures/M remove BG/" + name;
        }
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "M remove BG");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("no dir");
        File f = new File(dir, name);
        FileOutputStream fo = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        MediaScannerConnection.scanFile(ctx, new String[]{f.getAbsolutePath()}, new String[]{"image/png"}, null);
        return f.getAbsolutePath();
    }

    /** Writes the cutout into the share cache and returns its content uri. */
    public static Uri shareFile(Context ctx, Bitmap bmp) throws Exception {
        File f = new File(ShareProvider.shareDir(ctx), "cutout.png");
        FileOutputStream fo = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
        fo.close();
        return Uri.parse("content://com.mdibrahim.mremovebg.files/share/cutout.png");
    }

    public static Uri captureTarget(Context ctx) {
        File f = new File(ShareProvider.shareDir(ctx), "capture.jpg");
        if (f.exists()) f.delete();
        return Uri.parse("content://com.mdibrahim.mremovebg.files/share/capture.jpg");
    }
}
