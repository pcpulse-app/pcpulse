package android.content.res;
import android.util.DisplayMetrics;
public class Resources {
    private final DisplayMetrics dm = new DisplayMetrics();
    public DisplayMetrics getDisplayMetrics() { return dm; }
    public Theme getTheme() { return new Theme(); }
    public static class Theme {
        public boolean resolveAttribute(int attr, android.util.TypedValue out, boolean resolveRefs) { return false; }
    }
}
