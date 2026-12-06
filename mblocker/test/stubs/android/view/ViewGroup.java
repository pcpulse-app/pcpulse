package android.view;
import android.content.Context;
import android.util.AttributeSet;
import java.util.ArrayList;
import java.util.List;
public class ViewGroup extends View {
    public final List<View> children = new ArrayList<View>();
    public ViewGroup(Context c) { super(c); }
    public ViewGroup(Context c, AttributeSet a) { super(c, a); }
    public ViewGroup(Context c, AttributeSet a, int defStyle) { super(c, a, defStyle); }
    public void addView(View v) { addView(v, -1); }
    public void addView(View v, int index) {
        if (v.parent != null && v.parent != this) {
            throw new IllegalStateException("The specified child already has a parent. You must call removeView() on the child's parent first.");
        }
        v.parent = this;
        if (index < 0 || index > children.size()) children.add(v); else children.add(index, v);
    }
    public void removeView(View v) { children.remove(v); if (v.parent == this) v.parent = null; }
    public void removeAllViews() { for (View v : children) if (v.parent == this) v.parent = null; children.clear(); }
    public int getChildCount() { return children.size(); }
    public View getChildAt(int i) { return children.get(i); }
    public static class LayoutParams extends View.LayoutParams {
        public LayoutParams(int w, int h) { super(w, h); }
    }
}
