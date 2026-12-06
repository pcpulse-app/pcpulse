package android.widget;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
public class TextView extends View {
    public String text = "";
    public float textSize = 14f;
    public int color = 0;
    public int gravity = Gravity.LEFT;
    public boolean selectable = false;
    public float letterSpacing = 0f;
    public Typeface typeface;
    public int style = 0;
    public TextView(Context c) { super(c); }
    public void setText(CharSequence s) { text = s == null ? "" : s.toString(); }
    public CharSequence getText() { return text; }
    public void setTextColor(int c) { color = c; }
    public void setTextSize(float s) { textSize = s; }
    public void setTypeface(Typeface t) { typeface = t; }
    public void setTypeface(Typeface t, int s) { typeface = t; style = s; }
    public void setGravity(int g) { gravity = g; }
    public void setLineSpacing(float add, float mult) {}
    public void setLetterSpacing(float f) { letterSpacing = f; }
    public void setTextIsSelectable(boolean b) { selectable = b; }
    public void setTextDirection(int d) {}
    public void setSingleLine(boolean b) {}
    public void setMaxLines(int n) {}
    public void measure(int w, int h) { measuredHeight = (int) (textSize * 1.5f * lines()); height = measuredHeight; }
    private int lines() { return text.length() > 30 ? 2 : 1; }
}
