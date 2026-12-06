package android.graphics;
public class Canvas {
    public void drawCircle(float x, float y, float r, Paint p) {}
    public void drawLine(float x1, float y1, float x2, float y2, Paint p) {}
    public void drawPath(Path p, Paint paint) {}
    public void drawText(String s, float x, float y, Paint p) {}
    public void drawRoundRect(RectF r, float rx, float ry, Paint p) {}
    public void drawRect(RectF r, Paint p) {}
    public void drawRect(float l, float t, float r, float b, Paint p) {}
    public int save() { return 0; }
    public void restore() {}
    public void restoreToCount(int c) {}
    public void clipRect(RectF r) {}
    public void clipRect(float l, float t, float r, float b) {}
    public void translate(float x, float y) {}
    public void scale(float x, float y) {}
}
