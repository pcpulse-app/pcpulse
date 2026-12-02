package com.mdibrahim.mvolume;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.media.audiofx.Virtualizer;

import java.util.HashMap;
import java.util.Map;

/** Holds the settings and applies them to every audio session we are attached to. */
public class Engine {
    static final double[] FREQ = {31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000};
    static boolean on;
    static final float[] bands = new float[10]; // dB
    static int bass, boost, virt;               // 0..100
    static String preset = "Flat";
    static final Map<Integer, Fx> fxs = new HashMap<>();
    static String lastError = "";

    static class Fx {
        int session;
        Equalizer eq; BassBoost bb; LoudnessEnhancer le; Virtualizer vz;
    }

    static void load(Context c) {
        SharedPreferences p = c.getSharedPreferences("mvol", Context.MODE_PRIVATE);
        on = p.getBoolean("on", false);
        String[] s = p.getString("bands", "0,0,0,0,0,0,0,0,0,0").split(",");
        for (int i = 0; i < 10; i++) { try { bands[i] = Float.parseFloat(s[i]); } catch (Exception e) { bands[i] = 0; } }
        bass = p.getInt("bass", 0);
        boost = p.getInt("boost", 0);
        virt = p.getInt("virt", 0);
        preset = p.getString("preset", "Flat");
    }

    static void save(Context c) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 10; i++) { if (i > 0) b.append(','); b.append(bands[i]); }
        c.getSharedPreferences("mvol", Context.MODE_PRIVATE).edit()
                .putBoolean("on", on).putString("bands", b.toString())
                .putInt("bass", bass).putInt("boost", boost).putInt("virt", virt).putString("preset", preset).apply();
    }

    static synchronized boolean attach(int session) {
        if (fxs.containsKey(session)) { apply(); return true; }
        Fx f = new Fx();
        f.session = session;
        try { f.eq = new Equalizer(0, session); } catch (Throwable t) { lastError = "EQ: " + t.getMessage(); }
        try { f.bb = new BassBoost(0, session); } catch (Throwable t) { }
        try { f.le = new LoudnessEnhancer(session); } catch (Throwable t) { }
        try { f.vz = new Virtualizer(0, session); } catch (Throwable t) { }
        if (f.eq == null && f.bb == null && f.le == null && f.vz == null) return false;
        fxs.put(session, f);
        apply();
        return true;
    }

    static synchronized void release(int session) {
        Fx f = fxs.remove(session);
        if (f == null) return;
        try { if (f.eq != null) f.eq.release(); } catch (Throwable ignored) {}
        try { if (f.bb != null) f.bb.release(); } catch (Throwable ignored) {}
        try { if (f.le != null) f.le.release(); } catch (Throwable ignored) {}
        try { if (f.vz != null) f.vz.release(); } catch (Throwable ignored) {}
    }

    static synchronized void releaseAll() {
        for (Integer s : new java.util.ArrayList<>(fxs.keySet())) release(s);
    }

    static synchronized void apply() {
        for (Fx f : fxs.values()) {
            try {
                if (f.eq != null) {
                    short n = f.eq.getNumberOfBands();
                    short[] r = f.eq.getBandLevelRange();
                    for (short b = 0; b < n; b++) {
                        double hz = f.eq.getCenterFreq(b) / 1000.0;
                        double db = on ? interp(hz) : 0;
                        int mb = (int) Math.round(db * 100);
                        mb = Math.max(r[0], Math.min(r[1], mb));
                        f.eq.setBandLevel(b, (short) mb);
                    }
                    f.eq.setEnabled(on);
                }
            } catch (Throwable ignored) {}
            try { if (f.bb != null && f.bb.getStrengthSupported()) { f.bb.setStrength((short) (on ? bass * 10 : 0)); f.bb.setEnabled(on && bass > 0); } } catch (Throwable ignored) {}
            try { if (f.le != null) { f.le.setTargetGain(on ? boost * 10 : 0); f.le.setEnabled(on && boost > 0); } } catch (Throwable ignored) {}
            try { if (f.vz != null && f.vz.getStrengthSupported()) { f.vz.setStrength((short) (on ? virt * 10 : 0)); f.vz.setEnabled(on && virt > 0); } } catch (Throwable ignored) {}
        }
    }

    /** Level in dB at a frequency, interpolated on a log-frequency axis between our 10 sliders. */
    static double interp(double hz) {
        if (hz <= FREQ[0]) return bands[0];
        if (hz >= FREQ[9]) return bands[9];
        for (int i = 0; i < 9; i++) {
            if (hz <= FREQ[i + 1]) {
                double t = (Math.log(hz) - Math.log(FREQ[i])) / (Math.log(FREQ[i + 1]) - Math.log(FREQ[i]));
                return bands[i] + (bands[i + 1] - bands[i]) * t;
            }
        }
        return 0;
    }
}
