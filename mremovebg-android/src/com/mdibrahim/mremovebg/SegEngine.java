package com.mdibrahim.mremovebg;

import android.content.Context;
import android.graphics.Bitmap;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.util.Collections;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

/** Runs the bundled IS-Net segmentation model on the phone. */
public class SegEngine {

    public static final int SIZE = 1024;
    private static OrtEnvironment env;
    private static OrtSession session;
    private static String inputName;

    public static synchronized void ensure(Context ctx) throws Exception {
        if (session != null) return;
        File model = new File(ctx.getFilesDir(), "isnet.onnx");
        if (!model.exists() || model.length() < 50_000_000L) {
            InputStream in = ctx.getAssets().open("isnet.onnx");
            FileOutputStream out = new FileOutputStream(model);
            byte[] buf = new byte[1 << 20];
            int r;
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            out.close();
            in.close();
        }
        env = OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions o = new OrtSession.SessionOptions();
        int cores = Runtime.getRuntime().availableProcessors();
        o.setIntraOpNumThreads(Math.max(2, Math.min(4, cores)));
        o.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
        session = env.createSession(model.getAbsolutePath(), o);
        inputName = session.getInputNames().iterator().next();
    }

    /** @return raw mask scores, SIZE*SIZE, row major. */
    public static float[] runMask(Bitmap src) throws Exception {
        Bitmap s = Bitmap.createScaledBitmap(src, SIZE, SIZE, true);
        int[] px = new int[SIZE * SIZE];
        s.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE);
        float[] in = new float[3 * SIZE * SIZE];
        int n = SIZE * SIZE;
        for (int i = 0; i < n; i++) {
            int c = px[i];
            in[i] = ((c >> 16) & 0xFF) / 255f;
            in[n + i] = ((c >> 8) & 0xFF) / 255f;
            in[2 * n + i] = (c & 0xFF) / 255f;
        }
        OnnxTensor t = OnnxTensor.createTensor(env, FloatBuffer.wrap(in), new long[]{1, 3, SIZE, SIZE});
        OrtSession.Result res = session.run(Collections.singletonMap(inputName, t));
        float[][][][] out = (float[][][][]) res.get(0).getValue();
        float[] mask = new float[n];
        float[][] plane = out[0][0];
        for (int y = 0; y < SIZE; y++) {
            System.arraycopy(plane[y], 0, mask, y * SIZE, SIZE);
        }
        res.close();
        t.close();
        return mask;
    }

    /** @return rgb guide at model resolution, interleaved, 0..1. */
    public static float[] guide(Bitmap src) {
        Bitmap s = Bitmap.createScaledBitmap(src, SIZE, SIZE, true);
        int[] px = new int[SIZE * SIZE];
        s.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE);
        float[] g = new float[SIZE * SIZE * 3];
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            g[i * 3] = ((c >> 16) & 0xFF) / 255f;
            g[i * 3 + 1] = ((c >> 8) & 0xFF) / 255f;
            g[i * 3 + 2] = (c & 0xFF) / 255f;
        }
        return g;
    }

    public static void release() {
        try {
            if (session != null) session.close();
        } catch (Exception ignored) {
        }
        session = null;
    }
}
