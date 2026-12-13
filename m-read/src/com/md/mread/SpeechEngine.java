package com.md.mread;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** One speech engine for the whole app, shared by the screen and the listener. */
public class SpeechEngine {

    private static SpeechEngine instance;

    private final Context ctx;
    private TextToSpeech tts;
    private boolean ready;
    private boolean failed;
    private Runnable onReady;

    private final List<Voice> offlineVoices = new ArrayList<>();
    private final List<Voice> onlineVoices = new ArrayList<>();

    private SpeechEngine(Context c) {
        ctx = c.getApplicationContext();
        start();
    }

    public static synchronized SpeechEngine get(Context c) {
        if (instance == null) instance = new SpeechEngine(c);
        return instance;
    }

    public void setOnReady(Runnable r) {
        onReady = r;
    }

    private void start() {
        if (tts != null) return;
        tts = new TextToSpeech(ctx, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                if (status != TextToSpeech.SUCCESS) {
                    failed = true;
                    fireReady();
                    return;
                }
                ready = true;
                collectVoices();
                fireReady();
            }
        });
    }

    private void fireReady() {
        Runnable r = onReady;
        if (r != null) r.run();
    }

    private void collectVoices() {
        offlineVoices.clear();
        onlineVoices.clear();
        try {
            for (Voice v : tts.getVoices()) {
                Locale l = v.getLocale();
                if (l == null || !"ar".equals(l.getLanguage())) continue;
                if (v.isNetworkConnectionRequired()) onlineVoices.add(v);
                else offlineVoices.add(v);
            }
        } catch (Exception ignored) {
        }
        Comparator<Voice> byName = new Comparator<Voice>() {
            @Override
            public int compare(Voice a, Voice b) {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        };
        Collections.sort(offlineVoices, byName);
        Collections.sort(onlineVoices, byName);
    }

    public boolean isReady() {
        return ready;
    }

    public boolean isFailed() {
        return failed;
    }

    public List<Voice> offlineVoices() {
        return new ArrayList<>(offlineVoices);
    }

    public List<Voice> onlineVoices() {
        return new ArrayList<>(onlineVoices);
    }

    public int offlineCount() {
        return offlineVoices.size();
    }

    public Voice voiceByName(String name) {
        if (name == null || name.length() == 0) return null;
        for (Voice v : offlineVoices) {
            if (v.getName().equals(name)) return v;
        }
        for (Voice v : onlineVoices) {
            if (v.getName().equals(name)) return v;
        }
        return null;
    }

    /**
     * The voice that will actually speak. An online voice is only used when the
     * person picked it on purpose; otherwise the first offline Arabic voice wins,
     * and with no offline voice nothing is spoken.
     */
    public Voice activeVoice() {
        Voice chosen = voiceByName(Prefs.get(ctx).voiceName());
        if (chosen != null) {
            if (!chosen.isNetworkConnectionRequired()) return chosen;
            if (Prefs.get(ctx).networkConfirmed()) return chosen;
        }
        return offlineVoices.isEmpty() ? null : offlineVoices.get(0);
    }

    public boolean activeIsOnline() {
        Voice v = activeVoice();
        return v != null && v.isNetworkConnectionRequired();
    }

    public String activeVoiceLabel() {
        Voice v = activeVoice();
        if (v == null) return "none";
        return describeShort(v) + (v.isNetworkConnectionRequired() ? " · needs internet" : " · on this phone");
    }

    public static String describeShort(Voice v) {
        Locale l = v.getLocale();
        return l == null ? "Arabic" : "Arabic (" + l.getDisplayCountry(Locale.ENGLISH) + ")";
    }

    public static String describeMeta(Voice v) {
        return v.getName() + " · " + qualityName(v.getQuality()) + " · "
                + (v.isNetworkConnectionRequired() ? "needs internet" : "works offline");
    }

    public static String qualityName(int q) {
        switch (q) {
            case Voice.QUALITY_VERY_HIGH: return "very high quality";
            case Voice.QUALITY_HIGH: return "high quality";
            case Voice.QUALITY_NORMAL: return "normal quality";
            case Voice.QUALITY_LOW: return "low quality";
            case Voice.QUALITY_VERY_LOW: return "very low quality";
            default: return "normal quality";
        }
    }

    private float currentPitch() {
        return Prefs.get(ctx).isFemale() ? 1.22f : 0.78f;
    }

    /** Reads text exactly as written, no rewriting. */
    public void speak(String text) {
        if (text == null) return;
        String t = text.trim();
        if (t.length() == 0) return;
        start();
        if (!ready) return;
        Voice v = activeVoice();
        if (v == null) return;
        try {
            tts.setVoice(v);
            tts.setSpeechRate(1.0f);
            tts.setPitch(currentPitch());
            Bundle params = new Bundle();
            tts.speak(t, TextToSpeech.QUEUE_ADD, params, "mread" + System.nanoTime());
        } catch (Exception ignored) {
        }
    }

    public void stop() {
        try {
            if (tts != null) tts.stop();
        } catch (Exception ignored) {
        }
    }

    public void refresh() {
        // voice and pitch are applied on every speak call
    }
}
