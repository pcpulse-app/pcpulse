package android.graphics;
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public enum Style { FILL, STROKE, FILL_AND_STROKE }
    public enum Align { LEFT, CENTER, RIGHT }
    public enum Cap { BUTT, ROUND, SQUARE }
    public Paint() {}
    public Paint(int flags) {}
    public void setStyle(Style s) {}
    public void setStrokeWidth(float w) {}
    public void setColor(int c) {}
    public void setStrokeCap(Cap c) {}
    public void setTextSize(float s) {}
    public void setFakeBoldText(boolean b) {}
    public void setTextAlign(Align a) {}
    public void setAntiAlias(boolean b) {}
    public float ascent() { return -10f; }
    public float descent() { return 3f; }
}
