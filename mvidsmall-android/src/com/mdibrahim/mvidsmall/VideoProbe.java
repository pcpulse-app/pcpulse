package com.mdibrahim.mvidsmall;

import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import java.io.File;

/** Reads what the phone knows about a video before we touch it. */
public class VideoProbe {

    public long durationMs;
    public int width, height, rotation;
    public long bytes;
    public int audioBitrate;
    public long videoBitrate;
    public boolean hasAudio;
    public String mime;
    public String displayName;

    public static VideoProbe read(Context c, File f, String name) {
        VideoProbe p = new VideoProbe();
        p.bytes = f.length();
        p.displayName = name;
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(f.getAbsolutePath());
            p.durationMs = parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            p.width = (int) parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            p.height = (int) parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            p.rotation = (int) parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION));
            p.videoBitrate = parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE));
        } catch (Exception ignored) {
        } finally {
            try { r.release(); } catch (Exception ignored) { }
        }

        MediaExtractor ex = new MediaExtractor();
        try {
            ex.setDataSource(f.getAbsolutePath());
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat fmt = ex.getTrackFormat(i);
                String mime = fmt.getString(MediaFormat.KEY_MIME);
                if (mime == null) continue;
                if (mime.startsWith("video/") && p.mime == null) {
                    p.mime = mime;
                    if (p.width == 0) p.width = fmt.getInteger(MediaFormat.KEY_WIDTH);
                    if (p.height == 0) p.height = fmt.getInteger(MediaFormat.KEY_HEIGHT);
                    if (p.durationMs == 0) p.durationMs = fmt.getLong(MediaFormat.KEY_DURATION) / 1000;
                } else if (mime.startsWith("audio/")) {
                    p.hasAudio = true;
                    if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) p.audioBitrate = fmt.getInteger(MediaFormat.KEY_BIT_RATE);
                }
            }
        } catch (Exception ignored) {
        } finally {
            try { ex.release(); } catch (Exception ignored) { }
        }
        if (p.audioBitrate <= 0 && p.hasAudio) p.audioBitrate = 128000;
        return p;
    }

    private static long parseLong(String s) {
        if (s == null) return 0;
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return 0; }
    }

    public String prettySize() {
        return human(bytes);
    }

    public static String human(long b) {
        if (b >= 1024L * 1024 * 1024) return String.format(java.util.Locale.US, "%.2f GB", b / 1073741824.0);
        if (b >= 1024 * 1024) return String.format(java.util.Locale.US, "%.1f MB", b / 1048576.0);
        return String.format(java.util.Locale.US, "%d KB", Math.max(1, b / 1024));
    }

    public String prettyDuration() {
        long s = Math.round(durationMs / 1000.0);
        return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60);
    }
}
