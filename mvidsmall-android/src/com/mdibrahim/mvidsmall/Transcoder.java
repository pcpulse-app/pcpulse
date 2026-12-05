package com.mdibrahim.mvidsmall;

import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Re-encodes the video track at a chosen bitrate and copies the audio track as it is.
 * The resolution stays the same, so no colour-plane conversion is needed: the decoder's
 * frames go straight into the encoder.
 */
public class Transcoder {

    public interface Progress {
        void onProgress(int percent);
    }

    public static class Failure extends Exception {
        public Failure(String m) { super(m); }
    }

    public static void run(File in, File out, int videoBitrate, int frameRate, Progress progress, AtomicBoolean cancel)
            throws Exception {

        MediaExtractor ex = new MediaExtractor();
        MediaCodec decoder = null, encoder = null;
        MediaMuxer muxer = null;
        boolean muxStarted = false;
        try {
            ex.setDataSource(in.getPath());
            int videoTrack = -1, audioTrack = -1;
            MediaFormat videoFmt = null, audioFmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime == null) continue;
                if (mime.startsWith("video/") && videoTrack < 0) { videoTrack = i; videoFmt = f; }
                else if (mime.startsWith("audio/") && audioTrack < 0) { audioTrack = i; audioFmt = f; }
            }
            if (videoTrack < 0 || videoFmt == null) throw new Failure("no video track");

            String mime = videoFmt.getString(MediaFormat.KEY_MIME);
            int w = videoFmt.getInteger(MediaFormat.KEY_WIDTH);
            int h = videoFmt.getInteger(MediaFormat.KEY_HEIGHT);
            int rotation = videoFmt.containsKey("rotation-degrees") ? videoFmt.getInteger("rotation-degrees") : 0;
            long durationUs = videoFmt.containsKey(MediaFormat.KEY_DURATION)
                    ? videoFmt.getLong(MediaFormat.KEY_DURATION) : 0;

            // encoder input is a Surface-free YUV buffer of the same size as the decoder output
            MediaFormat enc = MediaFormat.createVideoFormat("video/avc", w, h);
            enc.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
            enc.setInteger(MediaFormat.KEY_BIT_RATE, Math.max(120_000, videoBitrate));
            enc.setInteger(MediaFormat.KEY_FRAME_RATE, Math.max(15, Math.min(60, frameRate)));
            enc.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);

            encoder = MediaCodec.createEncoderByType("video/avc");
            try {
                encoder.configure(enc, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            } catch (Exception e) {
                throw new Failure("this phone's encoder would not take the settings: " + e.getMessage());
            }
            decoder = MediaCodec.createDecoderByType(mime);
            decoder.configure(videoFmt, null, null, 0);

            muxer = new MediaMuxer(out.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            if (rotation != 0) muxer.setOrientationHint(rotation);

            decoder.start();
            encoder.start();

            int videoOutTrack = -1;
            int audioOutTrack = -1;
            boolean audioCopied = false;

            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false, outputDone = false;
            ex.selectTrack(videoTrack);

            while (!outputDone) {
                if (cancel != null && cancel.get()) throw new Failure("cancelled");

                if (!inputDone) {
                    int inIdx = decoder.dequeueInputBuffer(10000);
                    if (inIdx >= 0) {
                        ByteBuffer buf = decoder.getInputBuffer(inIdx);
                        int size = ex.readSampleData(buf, 0);
                        if (size < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            long pts = ex.getSampleTime();
                            decoder.queueInputBuffer(inIdx, 0, size, pts, 0);
                            ex.advance();
                            if (durationUs > 0 && progress != null) {
                                progress.onProgress((int) Math.min(99, pts * 100 / durationUs));
                            }
                        }
                    }
                }

                // decoder -> encoder
                int outIdx = decoder.dequeueOutputBuffer(info, 10000);
                if (outIdx >= 0) {
                    boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    if (info.size > 0) {
                        ByteBuffer src = decoder.getOutputBuffer(outIdx);
                        int encIdx = dequeueEncoderInput(encoder);
                        if (encIdx < 0) throw new Failure("the encoder stopped taking frames");
                        ByteBuffer dst = encoder.getInputBuffer(encIdx);
                        dst.clear();
                        src.position(info.offset);
                        src.limit(info.offset + info.size);
                        if (dst.capacity() < info.size) {
                            throw new Failure("frame does not fit the encoder buffer (" + info.size + " > " + dst.capacity() + ")");
                        }
                        dst.put(src);
                        encoder.queueInputBuffer(encIdx, 0, info.size, info.presentationTimeUs, 0);
                    }
                    decoder.releaseOutputBuffer(outIdx, false);
                    if (eos) {
                        int encIdx = dequeueEncoderInput(encoder);
                        if (encIdx >= 0) encoder.queueInputBuffer(encIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                    }
                }

                // encoder -> muxer
                int encOut = encoder.dequeueOutputBuffer(info, 10000);
                if (encOut == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat fmt = encoder.getOutputFormat();
                    videoOutTrack = muxer.addTrack(fmt);
                    if (audioFmt != null) audioOutTrack = muxer.addTrack(audioFmt);
                    muxer.start();
                    muxStarted = true;
                    if (audioFmt != null && audioOutTrack >= 0) {
                        copyAudio(ex, audioTrack, muxer, audioOutTrack);
                        audioCopied = true;
                    }
                } else if (encOut >= 0) {
                    ByteBuffer buf = encoder.getOutputBuffer(encOut);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                        info.size = 0;
                    }
                    if (info.size > 0 && muxStarted && videoOutTrack >= 0) {
                        buf.position(info.offset);
                        buf.limit(info.offset + info.size);
                        muxer.writeSampleData(videoOutTrack, buf, info);
                    }
                    encoder.releaseOutputBuffer(encOut, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true;
                }
            }
            if (!muxStarted) throw new Failure("the encoder produced no track");
            if (progress != null) progress.onProgress(100);
        } finally {
            try { if (decoder != null) decoder.stop(); } catch (Exception ignored) { }
            try { if (decoder != null) decoder.release(); } catch (Exception ignored) { }
            try { if (encoder != null) encoder.stop(); } catch (Exception ignored) { }
            try { if (encoder != null) encoder.release(); } catch (Exception ignored) { }
            try { if (muxStarted && muxer != null) muxer.stop(); } catch (Exception ignored) { }
            try { if (muxer != null) muxer.release(); } catch (Exception ignored) { }
            try { ex.release(); } catch (Exception ignored) { }
        }
    }

    private static int dequeueEncoderInput(MediaCodec encoder) {
        for (int i = 0; i < 200; i++) {
            int idx = encoder.dequeueInputBuffer(5000);
            if (idx >= 0) return idx;
        }
        return -1;
    }

    /** The audio track is passed through untouched, which keeps quality and avoids a second encoder. */
    private static void copyAudio(MediaExtractor ex, int audioTrack, MediaMuxer muxer, int outTrack) {
        ex.selectTrack(audioTrack);
        ByteBuffer buf = ByteBuffer.allocate(256 * 1024);
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        while (true) {
            int size = ex.readSampleData(buf, 0);
            if (size < 0) break;
            info.offset = 0;
            info.size = size;
            info.presentationTimeUs = ex.getSampleTime();
            info.flags = ex.getSampleFlags();
            muxer.writeSampleData(outTrack, buf, info);
            ex.advance();
        }
    }
}
