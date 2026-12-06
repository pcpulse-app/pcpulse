package android.animation;
import java.util.ArrayList;
import java.util.List;
public class ValueAnimator extends Animator {
    private final List<AnimatorUpdateListener> updates = new ArrayList<AnimatorUpdateListener>();
    private final List<AnimatorListenerAdapter> listeners = new ArrayList<AnimatorListenerAdapter>();
    private int start, end;
    public static ValueAnimator ofInt(int a, int b) { ValueAnimator v = new ValueAnimator(); v.start = a; v.end = b; return v; }
    public ValueAnimator setDuration(long d) { return this; }
    public void addUpdateListener(AnimatorUpdateListener l) { updates.add(l); }
    public void addListener(AnimatorListenerAdapter l) { listeners.add(l); }
    public Object getAnimatedValue() { return end; }
    @Override public void start() {
        for (AnimatorUpdateListener l : updates) l.onAnimationUpdate(this);
        for (AnimatorListenerAdapter l : listeners) l.onAnimationEnd(this);
    }
    public interface AnimatorUpdateListener { void onAnimationUpdate(ValueAnimator a); }
}
