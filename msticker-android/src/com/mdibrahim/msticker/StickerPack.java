package com.mdibrahim.msticker;

import android.content.Context;
import android.graphics.Bitmap;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** The sticker pack on disk: one folder, one tray image, numbered WebP stickers. */
public class StickerPack {

    public static final String IDENTIFIER = "mdibrahim_msticker_pack";
    public static final String NAME = "M Sticker";
    public static final String PUBLISHER = "Mohamed Ibrahim";
    public static final String AUTHORITY = "com.mdibrahim.msticker.stickercontentprovider";
    public static final int MAX_STICKERS = 30;

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "pack");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static List<File> stickers(Context c) {
        File[] fs = dir(c).listFiles((d, n) -> n.startsWith("sticker_") && n.endsWith(".webp"));
        List<File> out = new ArrayList<>();
        if (fs != null) {
            java.util.Arrays.sort(fs, (a, b) -> a.getName().compareTo(b.getName()));
            out.addAll(java.util.Arrays.asList(fs));
        }
        return out;
    }

    public static File tray(Context c) {
        return new File(dir(c), "tray.png");
    }

    /** Saves one sticker and keeps the tray image up to date. Returns the file or null. */
    public static File add(Context c, Bitmap sticker) {
        List<File> have = stickers(c);
        if (have.size() >= MAX_STICKERS) return null;
        File f = new File(dir(c), String.format(java.util.Locale.US, "sticker_%03d.webp", have.size() + 1));
        try (FileOutputStream fos = new FileOutputStream(f)) {
            sticker.compress(Bitmap.CompressFormat.WEBP, 90, fos);
        } catch (Exception e) {
            return null;
        }
        writeTray(c, sticker);
        return f;
    }

    private static void writeTray(Context c, Bitmap sticker) {
        Bitmap t = Bitmap.createScaledBitmap(sticker, 96, 96, true);
        try (FileOutputStream fos = new FileOutputStream(tray(c))) {
            t.compress(Bitmap.CompressFormat.PNG, 100, fos);
        } catch (Exception ignored) {
        } finally {
            if (t != sticker) t.recycle();
        }
    }

    /** WhatsApp re-reads the pack when this number changes. */
    public static String version(Context c) {
        return String.valueOf(stickers(c).size());
    }

    public static void clear(Context c) {
        for (File f : stickers(c)) f.delete();
        File t = tray(c);
        if (t.exists()) t.delete();
    }
}
