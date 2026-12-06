package android.view;
public class ViewPropertyAnimator {
    private final View v;
    public ViewPropertyAnimator(View v) { this.v = v; }
    public ViewPropertyAnimator rotation(float r) { v.rotation = r; return this; }
    public ViewPropertyAnimator setDuration(long d) { return this; }
    public void start() { v.rotation = target; }
    float target;
    public ViewPropertyAnimator setTarget(float t) { target = t; return this; }
}
