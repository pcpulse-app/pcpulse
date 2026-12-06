package android.view;
public class ViewPropertyAnimator {
    private final View v;
    public ViewPropertyAnimator(View v) { this.v = v; }
    public ViewPropertyAnimator alpha(float a) { v.setAlpha(a); return this; }
    public ViewPropertyAnimator translationY(float t) { return this; }
    public ViewPropertyAnimator translationX(float t) { return this; }
    public ViewPropertyAnimator scaleX(float s) { return this; }
    public ViewPropertyAnimator scaleY(float s) { return this; }
    public ViewPropertyAnimator rotation(float r) { return this; }
    public ViewPropertyAnimator setDuration(long d) { return this; }
    public ViewPropertyAnimator setStartDelay(long d) { return this; }
    public ViewPropertyAnimator withEndAction(Runnable r) { if (r != null) r.run(); return this; }
    public void start() {}
}
