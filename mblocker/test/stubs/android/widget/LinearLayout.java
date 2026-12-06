package android.widget;
import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;
public class LinearLayout extends ViewGroup {
    public static final int HORIZONTAL = 0;
    public static final int VERTICAL = 1;
    public int orientation = HORIZONTAL;
    public int gravity = 0;
    public LinearLayout(Context c) { super(c); }
    public LinearLayout(Context c, AttributeSet a) { super(c, a); }
    public LinearLayout(Context c, AttributeSet a, int defStyle) { super(c, a, defStyle); }
    public void setOrientation(int o) { orientation = o; }
    public void setGravity(int g) { gravity = g; }
    public void setWeightSum(float f) {}
    public static class LayoutParams extends ViewGroup.LayoutParams {
        public float weight;
        public int gravity;
        public int bottomMargin;
        public int topMargin;
        public int leftMargin;
        public int rightMargin;
        public LayoutParams(int w, int h) { super(w, h); }
        public LayoutParams(int w, int h, float weight) { super(w, h); this.weight = weight; }
        public LayoutParams(ViewGroup.LayoutParams p) { super(p.width, p.height); }
    }
}
