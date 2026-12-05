package com.mdibrahim.mvidsmall;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/** Serves the camera temp file and exported PDFs to other apps. */
public class FileBox extends ContentProvider {

    static final String AUTHORITY = "com.mdibrahim.mvidsmall.files";

    static File tempDir(android.content.Context c) {
        File d = new File(c.getCacheDir(), "temp");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static File exportDir(android.content.Context c) {
        File d = new File(c.getFilesDir(), "export");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static Uri uriFor(android.content.Context c, File f) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("temp").appendPath(f.getName()).build();
    }

    static Uri exportUri(File f) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("export").appendPath(f.getName()).build();
    }

    private File resolve(Uri uri) {
        java.util.List<String> seg = uri.getPathSegments();
        if (seg.size() < 2) return null;
        String root = seg.get(0);
        File base = "temp".equals(root) ? tempDir(getContext()) : "export".equals(root) ? exportDir(getContext()) : null;
        if (base == null) return null;
        return new File(base, seg.get(1));
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolve(uri);
        if (f == null) throw new FileNotFoundException(String.valueOf(uri));
        if (mode != null && mode.contains("w")) {
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_TRUNCATE);
        }
        if (!f.exists()) throw new FileNotFoundException(String.valueOf(uri));
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String sel, String[] args, String order) {
        File f = resolve(uri);
        MatrixCursor c = new MatrixCursor(new String[]{"_display_name", "_size"});
        if (f != null) c.addRow(new Object[]{f.getName(), f.length()});
        return c;
    }

    @Override
    public String getType(Uri uri) {
        String p = uri.getLastPathSegment();
        if (p == null) return "application/octet-stream";
        if (p.endsWith(".pdf")) return "application/pdf";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        return "application/octet-stream";
    }

    @Override
    public AssetFileDescriptor openAssetFile(Uri uri, String mode) throws FileNotFoundException {
        ParcelFileDescriptor p = openFile(uri, mode);
        return p == null ? null : new AssetFileDescriptor(p, 0, AssetFileDescriptor.UNKNOWN_LENGTH);
    }

    @Override
    public Uri insert(Uri uri, ContentValues v) {
        return null;
    }

    @Override
    public int delete(Uri uri, String s, String[] a) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues v, String s, String[] a) {
        return 0;
    }
}
