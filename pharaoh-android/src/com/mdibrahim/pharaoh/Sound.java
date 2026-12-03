package com.mdibrahim.pharaoh;

/** Procedural chiptune audio: every sound is synthesised at runtime, no audio assets. */
public class Sound {
    public static final int JUMP = 0, SLASH = 1, HIT = 2, COIN = 3, HURT = 4, HEART = 5,
            PAP = 6, ROAR = 7, DEATH = 8, SELECT = 9, GEM = 10, SHOT = 11, LAND = 12, BOSS_HIT = 13;

    public interface Out {
        void sfx(int id);

        void music(boolean on);
    }

    static final int SR = 22050;
    static short[][] fx;
    static short[] loop;

    public static synchronized void build() {
        if (fx != null) return;
        fx = new short[16][];
        fx[JUMP] = sweep(0.13f, 320, 720, 0.35f, 0);
        fx[SLASH] = noise(0.10f, 0.30f, 2200, 600);
        fx[HIT] = mix(noise(0.07f, 0.30f, 1800, 400), sweep(0.07f, 220, 110, 0.30f, 1));
        fx[COIN] = seq(new int[]{988, 1319}, new float[]{0.05f, 0.09f}, 0.30f, 2);
        fx[HURT] = sweep(0.26f, 300, 70, 0.40f, 1);
        fx[HEART] = seq(new int[]{523, 659, 784}, new float[]{0.07f, 0.07f, 0.12f}, 0.30f, 2);
        fx[PAP] = seq(new int[]{440, 554, 659, 880}, new float[]{0.07f, 0.07f, 0.07f, 0.16f}, 0.26f, 2);
        fx[ROAR] = mix(sweep(0.75f, 90, 45, 0.55f, 1), noise(0.75f, 0.35f, 700, 200));
        fx[DEATH] = sweep(0.9f, 420, 55, 0.45f, 1);
        fx[SELECT] = sweep(0.06f, 660, 880, 0.22f, 2);
        fx[GEM] = seq(new int[]{1568, 2093}, new float[]{0.06f, 0.14f}, 0.26f, 2);
        fx[SHOT] = sweep(0.12f, 900, 320, 0.30f, 0);
        fx[LAND] = noise(0.05f, 0.18f, 900, 300);
        fx[BOSS_HIT] = mix(sweep(0.16f, 140, 70, 0.45f, 1), noise(0.12f, 0.25f, 1400, 500));
        loop = new short[0]; // music removed in 1.0.1
    }

    // ---------------- synthesis ----------------

    static short[] sweep(float dur, float f0, float f1, float vol, int wave) {
        int n = (int) (dur * SR);
        short[] o = new short[n];
        double ph = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) n;
            float f = f0 + (f1 - f0) * t;
            ph += 2 * Math.PI * f / SR;
            float s = wave == 0 ? (Math.sin(ph) > 0 ? 1 : -1)
                    : wave == 1 ? (float) ((ph / Math.PI) % 2 - 1)
                    : (float) Math.sin(ph);
            float env = (1 - t) * (t < 0.02f ? t / 0.02f : 1);
            o[i] = (short) (s * env * vol * 32767);
        }
        return o;
    }

    static short[] noise(float dur, float vol, float fc0, float fc1) {
        int n = (int) (dur * SR);
        short[] o = new short[n];
        java.util.Random rnd = new java.util.Random(3);
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) n;
            float fc = fc0 + (fc1 - fc0) * t;
            float a = Math.min(0.99f, fc / SR * 6f);
            lp += a * (rnd.nextFloat() * 2 - 1 - lp);
            o[i] = (short) (lp * (1 - t) * vol * 32767);
        }
        return o;
    }

    static short[] seq(int[] freqs, float[] durs, float vol, int wave) {
        int total = 0;
        for (float d : durs) total += (int) (d * SR);
        short[] o = new short[total];
        int p = 0;
        for (int i = 0; i < freqs.length; i++) {
            int n = (int) (durs[i] * SR);
            double ph = 0;
            for (int k = 0; k < n && p + k < total; k++) {
                float t = k / (float) n;
                ph += 2 * Math.PI * freqs[i] / SR;
                float s = wave == 2 ? (float) Math.sin(ph) : (Math.sin(ph) > 0 ? 1 : -1);
                float env = (1 - t) * (t < 0.05f ? t / 0.05f : 1);
                o[p + k] = (short) (s * env * vol * 32767);
            }
            p += n;
        }
        return o;
    }

    static short[] mix(short[] a, short[] b) {
        short[] o = new short[Math.max(a.length, b.length)];
        for (int i = 0; i < o.length; i++) {
            int v = (i < a.length ? a[i] : 0) + (i < b.length ? b[i] : 0);
            o[i] = (short) Math.max(-32768, Math.min(32767, v));
        }
        return o;
    }

    /** 16 second loop: hijaz flavoured chiptune, square lead + bass + tick */
    static short[] musicLoop() {
        // Hijaz on D: D Eb F# G A Bb C  (semitones from D)
        int[] scale = {0, 1, 4, 5, 7, 8, 10, 12};
        int[] melody = {4, 3, 2, 3, 4, 4, 5, 4, 3, 2, 1, 2, 3, 3, 2, 1,
                4, 5, 6, 5, 4, 4, 3, 2, 1, 2, 3, 2, 1, 0, 1, 2};
        int[] bass = {0, 0, 0, 0, 3, 3, 3, 3, 4, 4, 4, 4, 3, 3, 2, 2,
                0, 0, 0, 0, 3, 3, 3, 3, 4, 4, 5, 5, 4, 4, 2, 2};
        float beat = 0.5f;
        int perBeat = (int) (beat * SR);
        short[] o = new short[perBeat * melody.length];
        double base = 146.83; // D3
        for (int i = 0; i < melody.length; i++) {
            int mNote = (int) (base * Math.pow(2, scale[melody[i] % scale.length] / 12.0));
            int bNote = (int) (base / 2 * Math.pow(2, scale[bass[i] % scale.length] / 12.0));
            for (int k = 0; k < perBeat; k++) {
                float t = k / (float) perBeat;
                float env = Math.min(1f, t * 12f) * (1 - t * 0.85f);
                // lead: pulse
                double ph1 = 2 * Math.PI * mNote * k / SR;
                float lead = (Math.sin(ph1) > 0.15 ? 1f : Math.sin(ph1) < -0.15 ? -1f : 0f) * env * 0.16f;
                // bass: triangle
                double ph2 = 2 * Math.PI * bNote * k / SR;
                float bs = (float) ((ph2 / Math.PI) % 2 - 1) * 0.20f * (1 - t * 0.4f);
                // tick on the beat
                float tick = k < 700 ? (float) Math.sin(2 * Math.PI * 1800 * k / SR) * 0.05f * (1 - k / 700f) : 0;
                float v = lead + bs + tick;
                o[i * perBeat + k] = (short) (Math.max(-1f, Math.min(1f, v)) * 30000);
            }
        }
        return o;
    }
}
