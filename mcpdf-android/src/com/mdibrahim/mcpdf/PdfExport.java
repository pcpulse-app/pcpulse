package com.mdibrahim.mcpdf;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Builds the PDF and puts a copy in Downloads. */
public class PdfExport {

    public static final class Result {
        public Uri shareUri;
        public String displayName;
        public long bytes;
    }

    public static Result build(Context c, List<File> pages) throws Exception {
        PdfWriter w = new PdfWriter();
        String stamp = new SimpleDateFormat("yyyy-MM-dd HHmm", Locale.US).format(new Date());
        String name = "M Cpdf " + stamp + ".pdf";
        w.setTitle(name);

        for (File f : pages) {
            Bitmap b = PageStore.load(f, 1700);
            if (b == null) continue;
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, 88, bos);
            w.addPage(bos.toByteArray(), b.getWidth(), b.getHeight());
            b.recycle();
        }
        if (w.pageCount() == 0) throw new Exception("no pages");

        File tmp = new File(FileBox.exportDir(c), name);
        FileOutputStream fos = new FileOutputStream(tmp);
        w.writeTo(fos);
        fos.close();

        Result r = new Result();
        r.displayName = name;
        r.bytes = tmp.length();

        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/M Cpdf");
            v.put(MediaStore.MediaColumns.IS_PENDING, 1);
            Uri item = c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (item != null) {
                OutputStream os = c.getContentResolver().openOutputStream(item);
                copy(new FileInputStream(tmp), os);
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                c.getContentResolver().update(item, done, null, null);
                r.shareUri = item;
            }
        }
        if (r.shareUri == null) {
            File dest = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), name);
            try {
                copy(new FileInputStream(tmp), new FileOutputStream(dest));
                r.shareUri = FileBox.exportUri(dest);
            } catch (Exception e) {
                r.shareUri = FileBox.exportUri(tmp);
            }
        }
        return r;
    }

    private static void copy(InputStream in, OutputStream out) throws Exception {
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.close();
    }
}
