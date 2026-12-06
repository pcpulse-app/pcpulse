package android.view;
import android.content.Context;
import java.util.ArrayList;
import java.util.List;
public class ViewGroup extends View {
    public final List<View> children = new ArrayList<View>();
    public ViewGroup(Context c) { super(c); }
    public void addView(View child) {
        if (child.parent != null)
            throw new IllegalStateException("The specified child already has a parent. "
                    + "You must call removeView() on the child's parent first.");
        child.parent = this;
        children.add(child);
    }
    public void addView(View child, int index) {
        if (child.parent != null)
            throw new IllegalStateException("The specified child already has a parent. "
                    + "You must call removeView() on the child's parent first.");
        child.parent = this;
        children.add(index, child);
    }
    public void removeView(View child) {
        if (children.remove(child)) child.parent = null;
    }
    public void removeAllViews() {
        for (View v : children) v.parent = null;
        children.clear();
    }
    public int getChildCount() { return children.size(); }
    public View getChildAt(int i) { return children.get(i); }
    public static class LayoutParams extends View.LayoutParams {
        public LayoutParams(int w, int h) { super(w, h); }
    }
}
