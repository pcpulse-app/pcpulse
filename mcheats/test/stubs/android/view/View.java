package android.view;
import android.content.Context;
public class View {
    public static final int VISIBLE = 0;
    public static final int GONE = 8;
    public static final int LAYOUT_DIRECTION_LTR = 0;
    public static final int LAYOUT_DIRECTION_RTL = 1;
    public static final int TEXT_DIRECTION_RTL = 2;
    public static final int MEASURED_HEIGHT_STATE_SHIFT = 16;
    protected Context ctx;
    public ViewGroup parent;
    public int visibility = VISIBLE;
    public int height = 0;
    public int width = 0;
    public int measuredHeight = 0;
    public float rotation = 0f;
    private LayoutParams lp;
    private OnClickListener listener;
    public View(Context c) { this.ctx = c; }
    public void setOnClickListener(OnClickListener l) { this.listener = l; }
    public void performClick() { if (listener != null) listener.onClick(this); }
    public void setLayoutParams(LayoutParams p) { this.lp = p; }
    public LayoutParams getLayoutParams() {
        if (lp == null) lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        return lp;
    }
    public void setBackgroundResource(int id) {}
    public void setBackgroundColor(int c) {}
    public void setPadding(int l, int t, int r, int b) {}
    public void setVisibility(int v) { visibility = v; }
    public int getVisibility() { return visibility; }
    public void requestLayout() {}
    public void measure(int wSpec, int hSpec) { measuredHeight = height; }
    public int getMeasuredHeight() { return measuredHeight; }
    public int getHeight() { return height; }
    public int getWidth() { return width; }
    public ViewGroup getParent() { return parent; }
    public void setLayoutDirection(int d) {}
    public void setClickable(boolean b) {}
    public void setFocusable(boolean b) {}
    public void scrollTo(int x, int y) {}
    public void smoothScrollTo(int x, int y) {}
    public void post(Runnable r) { r.run(); }
    public ViewPropertyAnimator animate() { return new ViewPropertyAnimator(this); }
    public interface OnClickListener { void onClick(View v); }
    public static class MeasureSpec {
        public static final int UNSPECIFIED = 0;
        public static final int EXACTLY = 1;
        public static final int AT_MOST = 2;
        public static int makeMeasureSpec(int size, int mode) { return size; }
    }
    public static class LayoutParams {
        public static final int MATCH_PARENT = -1;
        public static final int WRAP_CONTENT = -2;
        public int width, height;
        public LayoutParams(int w, int h) { width = w; height = h; }
    }
}
