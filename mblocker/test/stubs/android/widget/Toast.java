package android.widget;
import android.content.Context;
public class Toast {
    public static final int LENGTH_LONG = 1;
    public static final int LENGTH_SHORT = 0;
    public static String last;
    public static Toast makeText(Context c, CharSequence s, int d) {
        last = String.valueOf(s);
        System.out.println("[Toast] " + s);
        return new Toast();
    }
    public void show() {}
}
