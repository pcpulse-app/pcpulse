package com.mdibrahim.mcpdf;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Pages of the current document, kept as JPEG files in the app's own storage. */
public class PageStore {

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "pages");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static List<File> list(Context c) {
        File[] fs = dir(c).listFiles((d, n) -> n.startsWith("page_") && n.endsWith(".jpg"));
        List<File> out = new ArrayList<>();
        if (fs != null) {
            Arrays.sort(fs, Comparator.comparing(File::getName));
            out.addAll(Arrays.asList(fs));
        }
        return out;
    }

    public static File add(Context c, Bitmap bmp, int quality) throws Exception {
        String name = "page_" + String.format(java.util.Locale.US, "%013d", System.currentTimeMillis()) + ".jpg";
        File f = new File(dir(c), name);
        FileOutputStream fos = new FileOutputStream(f);
        bmp.compress(Bitmap.CompressFormat.JPEG, quality, fos);
        fos.close();
        return f;
    }

    public static void delete(Context c, File f) {
        if (f != null && f.exists()) f.delete();
    }

    public static File newTemp(Context c) {
        return new File(FileBox.tempDir(c), "capture_" + System.currentTimeMillis() + ".jpg");
    }

    public static Bitmap thumb(File f, int target) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        int sample = 1;
        while (o.outWidth / (sample * 2) >= target && o.outHeight / (sample * 2) >= target) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        o2.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
    }

    public static Bitmap load(File f, int maxSide) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= maxSide) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        o2.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
        if (b == null) return null;
        int longSide = Math.max(b.getWidth(), b.getHeight());
        if (longSide > maxSide) {
            float k = maxSide / (float) longSide;
            Bitmap s = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * k), Math.round(b.getHeight() * k), true);
            if (s != b) b.recycle();
            b = s;
        }
        return b;
    }
}
