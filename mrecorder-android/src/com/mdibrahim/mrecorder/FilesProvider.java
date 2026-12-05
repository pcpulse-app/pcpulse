package com.mdibrahim.mrecorder;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/** Serves the downloaded update APK and, below Android 10, the saved recordings. */
public class FilesProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    static File recordingsDir() {
        return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "M Recorder");
    }

    File resolve(Uri uri) {
        java.util.List<String> seg = uri.getPathSegments();
        if (seg.isEmpty()) return null;
        if ("update".equals(seg.get(0))) return new File(getContext().getCacheDir(), "update.apk");
        if ("rec".equals(seg.get(0)) && seg.size() > 1) return new File(recordingsDir(), seg.get(1));
        return null;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolve(uri);
        if (f == null || !f.exists()) throw new FileNotFoundException(String.valueOf(uri));
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String sel, String[] args, String order) {
        File f = resolve(uri);
        MatrixCursor c = new MatrixCursor(new String[]{"_display_name", "_size"});
        if (f != null) c.addRow(new Object[]{f.getName(), f.length()});
        return c;
    }

    @Override public String getType(Uri uri) {
        String p = uri.getLastPathSegment();
        if (p != null && p.endsWith(".apk")) return "application/vnd.android.package-archive";
        if (p != null && p.endsWith(".mp4")) return "video/mp4";
        return "application/octet-stream";
    }

    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
