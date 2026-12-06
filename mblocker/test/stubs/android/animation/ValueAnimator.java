package android.animation;
import java.util.ArrayList;
import java.util.List;
/** Steps through its values synchronously so tests exercise every update listener. */
public class ValueAnimator extends Animator {
    public static final int INFINITE = -1;
    private final List<AnimatorUpdateListener> updates = new ArrayList<AnimatorUpdateListener>();
    private final List<AnimatorListenerAdapter> listeners = new ArrayList<AnimatorListenerAdapter>();
    private float from = 0f, to = 1f;
    private int repeat = 0;
    private Object current;
    public static ValueAnimator ofInt(int a, int b) { ValueAnimator v = new ValueAnimator(); v.from = a; v.to = b; return v; }
    public static ValueAnimator ofFloat(float a, float b) { ValueAnimator v = new ValueAnimator(); v.from = a; v.to = b; return v; }
    public static ValueAnimator ofArgb(int a, int b) { ValueAnimator v = new ValueAnimator(); return v; }
    public ValueAnimator setDuration(long d) { return this; }
    public ValueAnimator setRepeatCount(int r) { repeat = r; return this; }
    public ValueAnimator setInterpolator(Object i) { return this; }
    public void addUpdateListener(AnimatorUpdateListener l) { updates.add(l); }
    public void addListener(AnimatorListenerAdapter l) { listeners.add(l); }
    public Object getAnimatedValue() { return current; }
    @Override public void start() {
        boolean isInt = (from == Math.rint(from) && to == Math.rint(to));
        float[] steps = {0f, 0.5f, 1f};
        for (int i = 0; i < steps.length; i++) {
            float f = steps[i];
            current = isInt ? (Object) Integer.valueOf((int) (from + (to - from) * f)) : (Object) Float.valueOf(from + (to - from) * f);
            for (AnimatorUpdateListener l : updates) l.onAnimationUpdate(this);
        }
        if (repeat != INFINITE) {
            for (AnimatorListenerAdapter l : listeners) l.onAnimationEnd(this);
        }
    }
    @Override public void cancel() {
        for (AnimatorListenerAdapter l : listeners) l.onAnimationCancel(this);
    }
    public interface AnimatorUpdateListener { void onAnimationUpdate(ValueAnimator a); }
}
