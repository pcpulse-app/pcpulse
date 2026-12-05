package com.mdibrahim.msticker;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/**
 * The bridge WhatsApp reads to list the pack and open each sticker.
 * Paths: /metadata, /metadata/<id>, /metadata/<id>/<version>,
 *        /stickers_asset/<id>/<file>, /tray_asset/<id>/<file>
 */
public class StickerProvider extends ContentProvider {

    static final String META = "metadata";
    static final String STICKER_ASSET = "stickers_asset";
    static final String TRAY_ASSET = "tray_asset";

    private static final String[] COLS = {
            "sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher",
            "sticker_pack_icon", "android_play_store_link", "ios_app_download_link",
            "sticker_file_name", "sticker_emoji", "image_data_version",
            "avoid_cache", "animated_sticker_pack"
    };

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        List<String> seg = uri.getPathSegments();
        if (seg.isEmpty() || !META.equals(seg.get(0))) {
            return new MatrixCursor(COLS, 0);
        }
        String id = seg.size() > 1 ? seg.get(1) : StickerPack.IDENTIFIER;
        if (!StickerPack.IDENTIFIER.equals(id)) {
            return new MatrixCursor(COLS, 0);
        }
        String version = seg.size() > 2 ? seg.get(2) : StickerPack.version(getContext());
        List<File> stickers = StickerPack.stickers(getContext());
        MatrixCursor c = new MatrixCursor(COLS, Math.max(1, stickers.size()));
        String icon = StickerPack.tray(getContext()).exists() ? "tray.png" : "";
        for (File f : stickers) {
            c.addRow(new Object[]{
                    StickerPack.IDENTIFIER, StickerPack.NAME, StickerPack.PUBLISHER,
                    icon, "", "",
                    f.getName(), "\uD83D\uDE00", version,
                    "false", "false"
            });
        }
        return c;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        List<String> seg = uri.getPathSegments();
        if (seg.size() < 3) throw new FileNotFoundException(String.valueOf(uri));
        String kind = seg.get(0);
        String id = seg.get(1);
        String name = seg.get(seg.size() - 1);
        if (!StickerPack.IDENTIFIER.equals(id)) throw new FileNotFoundException(String.valueOf(uri));
        File base = StickerPack.dir(getContext());
        File f;
        if (STICKER_ASSET.equals(kind)) f = new File(base, name);
        else if (TRAY_ASSET.equals(kind)) f = StickerPack.tray(getContext());
        else throw new FileNotFoundException(String.valueOf(uri));
        if (!f.exists()) throw new FileNotFoundException(String.valueOf(uri));
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        List<String> seg = uri.getPathSegments();
        if (!seg.isEmpty() && META.equals(seg.get(0))) {
            return "vnd.android.cursor.dir/vnd." + StickerPack.AUTHORITY + "." + META;
        }
        return "image/webp";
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
