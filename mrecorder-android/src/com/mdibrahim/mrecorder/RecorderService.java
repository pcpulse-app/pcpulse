package com.mdibrahim.mrecorder;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.media.MediaRecorder;
import android.media.MediaScannerConnection;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Surface;
import android.view.WindowManager;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Records the screen with MediaProjection: one H.264 surface encoder for the picture, an AAC encoder fed
 * by a mix of the microphone and the device (playback) audio. The two audio sources are read as raw PCM and
 * summed here, because Android has no single encoder input that carries both.
 */
public class RecorderService extends Service {
    static final String TAG = "MRecorder";
    static final String ACT_START = "com.mdibrahim.mrecorder.action.START";
    static final String ACT_STOP = "com.mdibrahim.mrecorder.action.STOP";
    static final String EXTRA_CODE = "code";
    static final String EXTRA_DATA = "data";
    static final String EXTRA_MIC = "mic";
    static final String EXTRA_DEV = "dev";
    static final String EXTRA_MIC_VOL = "micVol";
    static final String EXTRA_DEV_VOL = "devVol";
    static final int NOTIF_ID = 41;
    static final String CHAN = "recording";
    static final int SR = 48000;
    static final int CHANNELS = 2;
    static final int AAC_BITRATE = 128000;

    // state the screen reads (polled by MainActivity)
    static volatile boolean active = false;
    static volatile long startedAt = 0L;
    static volatile String savedName = null;
    static volatile String lastError = null;
    static volatile String audioReport = "";

    MediaProjection projection;
    VirtualDisplay display;
    MediaCodec venc, aenc;
    MediaMuxer muxer;
    ParcelFileDescriptor pfd;
    Uri outUri;
    File outFile;
    String outName;
    Thread vthread, athread;
    final Object muxLock = new Object();
    int vtrack = -1, atrack = -1;
    final java.util.List<Sample> pendingV = new java.util.ArrayList<>();
    final java.util.List<Sample> pendingA = new java.util.ArrayList<>();
    boolean muxStarted = false;
    boolean videoDone = false, audioDone = false;
    volatile boolean stopRequested = false;
    volatile boolean eosSent = false;
    int width, height, dpi, bitrate;
    boolean useMic, useDev;
    float micGain = 1f, devGain = 1f;

    /** one encoded frame kept back until the muxer knows both tracks */
    static class Sample {
        byte[] data;
        long pts;
        int flags;
    }

    static class Src {
        AudioRecord rec;
        boolean mono;
        String note;
    }
    Src micSrc, devSrc;

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        String act = intent.getAction();
        if (ACT_STOP.equals(act)) {
            stopRequested = true;
            new Thread(this::finishRecording, "mrec-finish").start();
            return START_NOT_STICKY;
        }
        if (!ACT_START.equals(act)) { stopSelf(); return START_NOT_STICKY; }

        useMic = intent.getBooleanExtra(EXTRA_MIC, false);
        useDev = intent.getBooleanExtra(EXTRA_DEV, false);
        micGain = intent.getFloatExtra(EXTRA_MIC_VOL, 1f);
        devGain = intent.getFloatExtra(EXTRA_DEV_VOL, 1f);
        int code = intent.getIntExtra(EXTRA_CODE, 0);
        Intent data = intent.getParcelableExtra(EXTRA_DATA);
        lastError = null;
        audioReport = "";

        // Android 14 refuses getMediaProjection unless the service is already foreground with this type
        startForegroundNow();
        final int rc = code;
        final Intent rd = data;
        // encoders and the muxer take a moment to open; keep them off the main thread
        new Thread(() -> {
            try {
                begin(rc, rd);
            } catch (Throwable t) {
                Log.e(TAG, "start failed", t);
                lastError = String.valueOf(t.getMessage());
                cleanup();
                stopForeground(true);
                stopSelf();
            }
        }, "mrec-start").start();
        return START_NOT_STICKY;
    }

    void startForegroundNow() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHAN) == null) {
            NotificationChannel c = new NotificationChannel(CHAN, "Recording", NotificationManager.IMPORTANCE_LOW);
            c.setShowBadge(false);
            nm.createNotificationChannel(c);
        }
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent si = new Intent(this, RecorderService.class).setAction(ACT_STOP);
        PendingIntent stop = PendingIntent.getService(this, 1, si,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CHAN)
                .setContentTitle(getString(R.string.notif_title))
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(null, getString(R.string.notif_stop), stop).build())
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }

    // ---------------- setup ----------------

    void begin(int code, Intent data) throws Exception {
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        projection = mpm.getMediaProjection(code, data);
        if (projection == null) throw new IOException("no projection");
        // the user can end the share from the system UI; finish the file cleanly when that happens
        projection.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() {
                if (active && !stopRequested) {
                    stopRequested = true;
                    new Thread(RecorderService.this::finishRecording, "mrec-finish").start();
                }
            }
        }, new android.os.Handler(android.os.Looper.getMainLooper()));

        WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        int w = dm.widthPixels & ~1;
        int h = dm.heightPixels & ~1;
        int longSide = Math.max(w, h);
        if (longSide > 1080) {
            float s = 1080f / longSide;
            w = ((int) (w * s)) & ~1;
            h = ((int) (h * s)) & ~1;
        }
        width = Math.max(2, w);
        height = Math.max(2, h);
        dpi = dm.densityDpi;
        bitrate = Math.max(2500000, width * height / 1000 * 6);

        createOutput();
        muxer = new MediaMuxer(pfd.getFileDescriptor(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

        Surface surface = setupVideo();
        setupAudio();
        display = projection.createVirtualDisplay("MRecorder", width, height, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface, null, null);

        active = true;
        startedAt = System.currentTimeMillis();
        vthread = new Thread(this::videoLoop, "mrec-video");
        vthread.start();
        if (aenc != null) {
            athread = new Thread(this::audioLoop, "mrec-audio");
            athread.start();
        }
    }

    void createOutput() throws IOException {
        String name = "M Recorder " + new SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.US).format(new Date()) + ".mp4";
        outName = name;
        savedName = name;
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Video.Media.DISPLAY_NAME, name);
            v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            v.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/M Recorder");
            v.put(MediaStore.Video.Media.IS_PENDING, 1);
            ContentResolver cr = getContentResolver();
            outUri = cr.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
            if (outUri == null) throw new IOException("cannot create the file");
            pfd = cr.openFileDescriptor(outUri, "rw");
            if (pfd == null) throw new IOException("cannot open the file");
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "M Recorder");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("cannot create the folder");
            outFile = new File(dir, name);
            pfd = ParcelFileDescriptor.open(outFile, ParcelFileDescriptor.MODE_READ_WRITE
                    | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE);
        }
    }

    Surface setupVideo() throws IOException {
        MediaFormat f = MediaFormat.createVideoFormat("video/avc", width, height);
        f.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        f.setInteger(MediaFormat.KEY_BIT_RATE, bitrate);
        f.setInteger(MediaFormat.KEY_FRAME_RATE, 30);
        f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        venc = MediaCodec.createEncoderByType("video/avc");
        venc.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        Surface s = venc.createInputSurface();
        venc.start();
        return s;
    }

    void setupAudio() {
        StringBuilder rep = new StringBuilder();
        int minb = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        int buf = Math.max(minb * 2, SR);
        if (useDev) {
            if (Build.VERSION.SDK_INT < 29) {
                rep.append("device audio needs Android 10\n");
            } else {
                devSrc = openPlayback(buf);
                if (devSrc == null) rep.append("device audio: not available\n");
                else rep.append("device audio: on, ").append(devSrc.mono ? "mono" : "stereo").append('\n');
            }
        }
        if (useMic) {
            micSrc = openMic(buf);
            if (micSrc == null) rep.append("microphone: not available\n");
            else rep.append("microphone: on, ").append(micSrc.mono ? "mono" : "stereo").append('\n');
        }
        if (micSrc == null && devSrc == null) {
            audioReport = rep.toString().trim();
            return;
        }
        try {
            MediaFormat f = MediaFormat.createAudioFormat("audio/mp4a-latm", SR, CHANNELS);
            f.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            f.setInteger(MediaFormat.KEY_BIT_RATE, AAC_BITRATE);
            f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 32768);
            aenc = MediaCodec.createEncoderByType("audio/mp4a-latm");
            aenc.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            aenc.start();
            if (micSrc != null) micSrc.rec.startRecording();
            if (devSrc != null) devSrc.rec.startRecording();
        } catch (Throwable t) {
            Log.e(TAG, "audio setup", t);
            rep.append("audio encoder failed: ").append(t.getMessage()).append('\n');
            releaseAudioSources();
            aenc = null;
        }
        audioReport = rep.toString().trim();
    }

    Src openPlayback(int buf) {
        int[] masks = {AudioFormat.CHANNEL_IN_STEREO, AudioFormat.CHANNEL_IN_MONO};
        for (int mask : masks) {
            try {
                AudioPlaybackCaptureConfiguration cfg = new AudioPlaybackCaptureConfiguration.Builder(projection)
                        .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                        .addMatchingUsage(AudioAttributes.USAGE_GAME)
                        .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                        .build();
                AudioFormat af = new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SR)
                        .setChannelMask(mask)
                        .build();
                AudioRecord r = new AudioRecord.Builder()
                        .setAudioFormat(af)
                        .setBufferSizeInBytes(buf)
                        .setAudioPlaybackCaptureConfig(cfg)
                        .build();
                if (r.getState() == AudioRecord.STATE_INITIALIZED) {
                    Src s = new Src();
                    s.rec = r;
                    s.mono = mask == AudioFormat.CHANNEL_IN_MONO;
                    return s;
                }
                r.release();
            } catch (Throwable t) {
                Log.w(TAG, "playback capture: " + t);
            }
        }
        return null;
    }

    Src openMic(int buf) {
        int[] masks = {AudioFormat.CHANNEL_IN_STEREO, AudioFormat.CHANNEL_IN_MONO};
        for (int mask : masks) {
            try {
                AudioRecord r = new AudioRecord(MediaRecorder.AudioSource.MIC, SR, mask,
                        AudioFormat.ENCODING_PCM_16BIT, buf);
                if (r.getState() == AudioRecord.STATE_INITIALIZED) {
                    Src s = new Src();
                    s.rec = r;
                    s.mono = mask == AudioFormat.CHANNEL_IN_MONO;
                    return s;
                }
                r.release();
            } catch (Throwable t) {
                Log.w(TAG, "mic: " + t);
            }
        }
        return null;
    }

    // ---------------- video ----------------

    void videoLoop() {
        MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo();
        try {
            while (true) {
                if (stopRequested && !eosSent) {
                    eosSent = true;
                    try { venc.signalEndOfInputStream(); } catch (Throwable ignored) {}
                }
                int i = venc.dequeueOutputBuffer(bi, 10000);
                if (i == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (videoDone) break;
                    continue;
                }
                if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat f = venc.getOutputFormat();
                    synchronized (muxLock) { vtrack = muxer.addTrack(f); startMuxIfReady(); }
                    continue;
                }
                if (i >= 0) {
                    ByteBuffer b = venc.getOutputBuffer(i);
                    if (b != null && bi.size > 0 && (bi.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        write(vtrack, b, bi, true);
                    }
                    boolean eos = (bi.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    venc.releaseOutputBuffer(i, false);
                    if (eos) { videoDone = true; break; }
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "video loop", t);
            lastError = String.valueOf(t.getMessage());
            videoDone = true;
        }
    }

    // ---------------- audio ----------------

    void audioLoop() {
        final int FR = 1024;                       // frames per pass
        short[] mb = new short[FR * 2];
        short[] db = new short[FR * 2];
        byte[] out = new byte[FR * 2 * 2];
        long frames = 0;
        MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo();
        int silentPasses = 0;
        try {
            while (true) {
                int mn = 0, dn = 0;
                if (micSrc != null) mn = micSrc.rec.read(mb, 0, mb.length, AudioRecord.READ_NON_BLOCKING);
                if (devSrc != null) dn = devSrc.rec.read(db, 0, db.length, AudioRecord.READ_NON_BLOCKING);
                int mf = mn > 0 ? mn / (micSrc.mono ? 1 : 2) : 0;
                int df = dn > 0 ? dn / (devSrc.mono ? 1 : 2) : 0;
                int n = Math.max(mf, df);
                if (n > FR) n = FR;
                if (n <= 0) {
                    if (stopRequested) {
                        silentPasses++;
                        if (silentPasses > 4) break;
                    }
                    Thread.sleep(4);
                    drainAudio(bi, false);
                    continue;
                }
                int len = 0;
                for (int i = 0; i < n; i++) {
                    float l = 0f, r = 0f;
                    if (i < mf) {
                        if (micSrc.mono) { l += mb[i] * micGain; r += mb[i] * micGain; }
                        else { l += mb[i * 2] * micGain; r += mb[i * 2 + 1] * micGain; }
                    }
                    if (i < df) {
                        if (devSrc.mono) { l += db[i] * devGain; r += db[i] * devGain; }
                        else { l += db[i * 2] * devGain; r += db[i * 2 + 1] * devGain; }
                    }
                    out[len++] = (byte) (clamp(l) & 0xff);
                    out[len++] = (byte) ((clamp(l) >> 8) & 0xff);
                    out[len++] = (byte) (clamp(r) & 0xff);
                    out[len++] = (byte) ((clamp(r) >> 8) & 0xff);
                }
                int idx = aenc.dequeueInputBuffer(10000);
                if (idx >= 0) {
                    ByteBuffer ib = aenc.getInputBuffer(idx);
                    if (ib != null) {
                        ib.clear();
                        ib.put(out, 0, len);
                        aenc.queueInputBuffer(idx, 0, len, frames * 1000000L / SR, 0);
                        frames += n;
                    } else {
                        aenc.queueInputBuffer(idx, 0, 0, frames * 1000000L / SR, 0);
                    }
                }
                drainAudio(bi, false);
            }
            int idx = aenc.dequeueInputBuffer(50000);
            if (idx >= 0) {
                aenc.queueInputBuffer(idx, 0, 0, frames * 1000000L / SR, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            }
            long t0 = System.currentTimeMillis();
            while (!audioDone && System.currentTimeMillis() - t0 < 3000) drainAudio(bi, true);
        } catch (Throwable t) {
            Log.e(TAG, "audio loop", t);
        }
        audioDone = true;
    }

    static short clamp(float v) {
        if (v > 32767f) return 32767;
        if (v < -32768f) return -32768;
        return (short) v;
    }

    void drainAudio(MediaCodec.BufferInfo bi, boolean blocking) {
        if (aenc == null) return;
        try {
            while (true) {
                int i = aenc.dequeueOutputBuffer(bi, blocking ? 10000 : 0);
                if (i == MediaCodec.INFO_TRY_AGAIN_LATER) return;
                if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat f = aenc.getOutputFormat();
                    synchronized (muxLock) { atrack = muxer.addTrack(f); startMuxIfReady(); }
                    continue;
                }
                if (i >= 0) {
                    ByteBuffer b = aenc.getOutputBuffer(i);
                    if (b != null && bi.size > 0 && (bi.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        write(atrack, b, bi, false);
                    }
                    boolean eos = (bi.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    aenc.releaseOutputBuffer(i, false);
                    if (eos) { audioDone = true; return; }
                } else {
                    return;
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "drain audio: " + t);
        }
    }

    void startMuxIfReady() {
        if (muxStarted) return;
        boolean needAudio = aenc != null;
        if (vtrack >= 0 && (!needAudio || atrack >= 0)) {
            muxer.start();
            muxStarted = true;
            // the frames that arrived before both tracks were known are written now, in order, so the
            // file starts on the first keyframe instead of a second later
            flush(pendingV, vtrack);
            flush(pendingA, atrack);
        }
    }

    void flush(java.util.List<Sample> list, int track) {
        if (track < 0) { list.clear(); return; }
        for (Sample s : list) {
            MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo();
            bi.set(0, s.data.length, s.pts, s.flags);
            try {
                muxer.writeSampleData(track, ByteBuffer.wrap(s.data), bi);
            } catch (Throwable t) {
                Log.w(TAG, "flush: " + t);
            }
        }
        list.clear();
    }

    void write(int track, ByteBuffer b, MediaCodec.BufferInfo bi, boolean video) {
        synchronized (muxLock) {
            if (!muxStarted || track < 0) {
                if (!muxStarted && pendingV.size() + pendingA.size() < 300 && bi.size > 0) {
                    Sample s = new Sample();
                    s.data = new byte[bi.size];
                    s.pts = bi.presentationTimeUs;
                    s.flags = bi.flags;
                    try {
                        b.position(bi.offset);
                        b.limit(bi.offset + bi.size);
                        b.get(s.data);
                    } catch (Throwable ignored) {
                        return;
                    }
                    (video ? pendingV : pendingA).add(s);
                }
                return;
            }
            try {
                b.position(bi.offset);
                b.limit(bi.offset + bi.size);
                muxer.writeSampleData(track, b, bi);
            } catch (Throwable t) {
                Log.w(TAG, "write " + (video ? "video" : "audio") + ": " + t);
            }
        }
    }

    // ---------------- stop ----------------

    void finishRecording() {
        stopRequested = true;
        if (display != null) { try { display.release(); } catch (Throwable ignored) {} display = null; }
        try { if (vthread != null) vthread.join(6000); } catch (InterruptedException ignored) {}
        try { if (athread != null) athread.join(6000); } catch (InterruptedException ignored) {}
        releaseAudioSources();
        try { if (venc != null) venc.stop(); } catch (Throwable ignored) {}
        try { if (aenc != null) aenc.stop(); } catch (Throwable ignored) {}
        try { if (venc != null) venc.release(); } catch (Throwable ignored) {}
        try { if (aenc != null) aenc.release(); } catch (Throwable ignored) {}
        venc = null; aenc = null;
        synchronized (muxLock) {
            try { if (muxer != null && muxStarted) muxer.stop(); } catch (Throwable t) { Log.w(TAG, "muxer stop: " + t); }
            try { if (muxer != null) muxer.release(); } catch (Throwable ignored) {}
            muxer = null;
        }
        try { if (pfd != null) pfd.close(); } catch (Throwable ignored) {}
        pfd = null;
        if (outUri != null) {
            try {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Video.Media.IS_PENDING, 0);
                getContentResolver().update(outUri, v, null, null);
            } catch (Throwable t) { Log.w(TAG, "publish: " + t); }
        } else if (outFile != null) {
            try {
                MediaScannerConnection.scanFile(this, new String[]{outFile.getAbsolutePath()}, null, null);
            } catch (Throwable ignored) {}
        }
        long size = 0;
        try {
            if (outUri != null) {
                android.database.Cursor c = getContentResolver().query(outUri,
                        new String[]{MediaStore.Video.Media.SIZE}, null, null, null);
                if (c != null) {
                    if (c.moveToFirst()) size = c.getLong(0);
                    c.close();
                }
            } else if (outFile != null) {
                size = outFile.length();
            }
        } catch (Throwable ignored) {}
        if (size < 2000) lastError = getString(R.string.empty_rec);
        try { if (projection != null) projection.stop(); } catch (Throwable ignored) {}
        projection = null;
        active = false;
        stopForeground(true);
        stopSelf();
    }

    void releaseAudioSources() {
        if (micSrc != null) { try { micSrc.rec.stop(); } catch (Throwable ignored) {} try { micSrc.rec.release(); } catch (Throwable ignored) {} micSrc = null; }
        if (devSrc != null) { try { devSrc.rec.stop(); } catch (Throwable ignored) {} try { devSrc.rec.release(); } catch (Throwable ignored) {} devSrc = null; }
    }

    void cleanup() {
        active = false;
        try { if (display != null) display.release(); } catch (Throwable ignored) {}
        releaseAudioSources();
        try { if (venc != null) { venc.stop(); venc.release(); } } catch (Throwable ignored) {}
        try { if (aenc != null) { aenc.stop(); aenc.release(); } } catch (Throwable ignored) {}
        try { if (muxer != null) muxer.release(); } catch (Throwable ignored) {}
        try { if (pfd != null) pfd.close(); } catch (Throwable ignored) {}
        if (outUri != null) { try { getContentResolver().delete(outUri, null, null); } catch (Throwable ignored) {} }
        if (outFile != null) { try { outFile.delete(); } catch (Throwable ignored) {} }
    }

    @Override
    public void onDestroy() {
        if (active) {
            stopRequested = true;
            finishRecording();
        }
        super.onDestroy();
    }
}
