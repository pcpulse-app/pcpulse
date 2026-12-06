package android.content.res;
import android.util.DisplayMetrics;
public class Resources {
    private final DisplayMetrics dm = new DisplayMetrics();
    private final Theme theme = new Theme();
    public DisplayMetrics getDisplayMetrics() { return dm; }
    public Theme getTheme() { return theme; }
    public static class Theme {
        public boolean resolveAttribute(int id, android.util.TypedValue out, boolean resolveRefs) { return false; }
    }
}
