package javax.sound.sampled;

import java.util.Collections;
import java.util.Map;

/** Minimal stand-in so the LAME encoder (jump3r) runs on Android, which has no javax.sound. */
public class AudioFormat {
    public static class Encoding {
        public static final Encoding PCM_SIGNED = new Encoding("PCM_SIGNED");
        private final String name;
        public Encoding(String name) { this.name = name; }
        @Override public String toString() { return name; }
        @Override public boolean equals(Object o) { return o instanceof Encoding && name.equals(((Encoding) o).name); }
        @Override public int hashCode() { return name.hashCode(); }
    }
    private final Encoding enc; private final float rate; private final int bits, ch, frame; private final float frameRate; private final boolean big; private final Map<String, Object> props;
    public AudioFormat(Encoding e, float rate, int bits, int ch, int frame, float frameRate, boolean big, Map<String, Object> p) {
        this.enc = e; this.rate = rate; this.bits = bits; this.ch = ch; this.frame = frame; this.frameRate = frameRate; this.big = big;
        this.props = p == null ? Collections.<String, Object>emptyMap() : p;
    }
    public AudioFormat(Encoding e, float rate, int bits, int ch, int frame, float frameRate, boolean big) { this(e, rate, bits, ch, frame, frameRate, big, null); }
    public Encoding getEncoding() { return enc; }
    public float getSampleRate() { return rate; }
    public int getSampleSizeInBits() { return bits; }
    public int getChannels() { return ch; }
    public int getFrameSize() { return frame; }
    public float getFrameRate() { return frameRate; }
    public boolean isBigEndian() { return big; }
    public Map<String, Object> properties() { return props; }
}
