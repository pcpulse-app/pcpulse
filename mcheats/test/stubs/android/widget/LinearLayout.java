package android.widget;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
public class LinearLayout extends ViewGroup {
    public static final int HORIZONTAL = 0;
    public static final int VERTICAL = 1;
    public int orientation = HORIZONTAL;
    public int gravity = 0;
    public LinearLayout(Context c) { super(c); }
    public void setOrientation(int o) { orientation = o; }
    public void setGravity(int g) { gravity = g; }
    public void measure(int wSpec, int hSpec) {
        int total = 0;
        for (View v : children) total += Math.max(1, v.measuredHeight > 0 ? v.measuredHeight : (int) (14 * 1.5f));
        measuredHeight = total; height = total;
    }
    public static class LayoutParams extends ViewGroup.LayoutParams {
        public float weight = 0f;
        public int bottomMargin = 0;
        public int leftMargin = 0;
        public LayoutParams(int w, int h) { super(w, h); }
        public LayoutParams(int w, int h, float weight) { super(w, h); this.weight = weight; }
    }
}
