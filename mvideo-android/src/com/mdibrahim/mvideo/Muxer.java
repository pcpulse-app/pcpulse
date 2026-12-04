package com.mdibrahim.mvideo;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;

/** Merges the video track of one MP4 with the audio track of another. Both must be MP4 (H.264 + AAC). */
class Muxer {

    static void merge(File video, File audio, File out) throws IOException {
        MediaExtractor vx = new MediaExtractor();
        MediaExtractor ax = new MediaExtractor();
        MediaMuxer mux = null;
        try {
            vx.setDataSource(video.getPath());
            ax.setDataSource(audio.getPath());
            int vt = pick(vx, "video/");
            int at = pick(ax, "audio/");
            if (vt < 0 || at < 0) throw new IOException("The video or the sound track could not be read.");
            vx.selectTrack(vt);
            ax.selectTrack(at);
            MediaFormat vf = vx.getTrackFormat(vt);
            MediaFormat af = ax.getTrackFormat(at);
            mux = new MediaMuxer(out.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int vOut = mux.addTrack(vf);
            int aOut = mux.addTrack(af);
            mux.start();

            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            int cap = Math.max(maxInput(vf), maxInput(af));
            if (cap <= 0) cap = 1 << 20;
            cap = Math.min(cap, 64 << 20);
            ByteBuffer buf = ByteBuffer.allocateDirect(cap);
            long vTime = vx.getSampleTime();
            long aTime = ax.getSampleTime();
            while (vTime >= 0 || aTime >= 0) {
                boolean takeVideo = aTime < 0 || (vTime >= 0 && vTime <= aTime);
                MediaExtractor src = takeVideo ? vx : ax;
                int track = takeVideo ? vOut : aOut;
                int size = src.readSampleData(buf, 0);
                if (size > 0) {
                    info.offset = 0;
                    info.size = size;
                    info.presentationTimeUs = src.getSampleTime();
                    info.flags = (src.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                            ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
                    mux.writeSampleData(track, buf, info);
                }
                src.advance();
                if (takeVideo) vTime = vx.getSampleTime();
                else aTime = ax.getSampleTime();
            }
            mux.stop();
        } finally {
            try { vx.release(); } catch (Exception ignored) {}
            try { ax.release(); } catch (Exception ignored) {}
            if (mux != null) try { mux.release(); } catch (Exception ignored) {}
        }
    }

    static int maxInput(MediaFormat f) {
        try { return f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE) ? f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) : 0; }
        catch (Exception e) { return 0; }
    }

    static int pick(MediaExtractor ex, String prefix) {
        for (int i = 0; i < ex.getTrackCount(); i++) {
            MediaFormat f = ex.getTrackFormat(i);
            String mime = f.getString(MediaFormat.KEY_MIME);
            if (mime != null && mime.startsWith(prefix)) return i;
        }
        return -1;
    }
}
