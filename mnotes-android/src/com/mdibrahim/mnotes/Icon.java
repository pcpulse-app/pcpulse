package com.mdibrahim.mnotes;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Crisp vector glyphs drawn on a 24x24 grid so they stay sharp at any size. */
public class Icon extends View {
    public static final int BACK=0, PLUS=1, GEAR=2, SEARCH=3, SHIELD=4, FOLDER=5, LOCK=6, NOTE=7,
            TAG=8, BRIEF=9, CHEV=10, DOTS=11, TRASH=12, EDIT=13, SHARE=14, COPY=15, CLOSE=16,
            MOON=17, SUN=18, DOWNLOAD=19, UPLOAD=20, REFRESH=21, LINK=22, EYE=23, EYE_OFF=24,
            KEY=25, CHECK=26, LOCK_OPEN=27, INFO=28, MONITOR=29, GAMEPAD=30, BRUSH=31, CROSS=32, MUSIC=33, BACKSPACE=34;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();
    private int kind;
    private int color;

    public Icon(Context c, int kind, int color, float sizeDp) {
        super(c);
        this.kind = kind;
        this.color = color;
        setLayoutParams(new android.view.ViewGroup.LayoutParams(d(c, sizeDp), d(c, sizeDp)));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.9f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
    }

    public static int d(Context c, float dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    public int kind() { return kind; }

    public Icon tint(int c) { color = c; p.setColor(c); invalidate(); return this; }
    public Icon kind(int k) { kind = k; invalidate(); return this; }

    @Override protected void onDraw(Canvas cv) {
        float s = Math.min(getWidth(), getHeight()) / 24f;
        cv.save();
        cv.translate((getWidth() - 24 * s) / 2f, (getHeight() - 24 * s) / 2f);
        cv.scale(s, s);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.9f);
        path.reset();
        switch (kind) {
            case BACK: path.moveTo(14.5f, 5f); path.lineTo(7.5f, 12f); path.lineTo(14.5f, 19f); cv.drawPath(path, p); break;
            case CHEV: path.moveTo(9.5f, 5f); path.lineTo(16.5f, 12f); path.lineTo(9.5f, 19f); cv.drawPath(path, p); break;
            case PLUS:
                cv.drawLine(12, 4.5f, 12, 19.5f, p); cv.drawLine(4.5f, 12, 19.5f, 12, p); break;
            case CLOSE:
                cv.drawLine(6, 6, 18, 18, p); cv.drawLine(18, 6, 6, 18, p); break;
            case CHECK:
                path.moveTo(4.5f, 12.5f); path.lineTo(9.5f, 17.5f); path.lineTo(19.5f, 6.5f); cv.drawPath(path, p); break;
            case SEARCH:
                r.set(3.5f, 3.5f, 15.5f, 15.5f); cv.drawOval(r, p);
                cv.drawLine(15.2f, 15.2f, 20.5f, 20.5f, p); break;
            case GEAR:
                // sliders: the clearest "settings" glyph at small sizes
                p.setStyle(Paint.Style.STROKE);
                cv.drawLine(3.5f, 7f, 20.5f, 7f, p);
                cv.drawLine(3.5f, 17f, 20.5f, 17f, p);
                cv.drawLine(3.5f, 12f, 20.5f, 12f, p);
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(9f, 7f, 2.5f, p);
                cv.drawCircle(15.5f, 12f, 2.5f, p);
                cv.drawCircle(8f, 17f, 2.5f, p);
                break;
            case SHIELD:
                path.moveTo(12, 3.2f); path.lineTo(19.8f, 6.2f); path.lineTo(19.8f, 12.2f);
                path.cubicTo(19.8f, 16.4f, 16.6f, 19.6f, 12, 21.2f);
                path.cubicTo(7.4f, 19.6f, 4.2f, 16.4f, 4.2f, 12.2f);
                path.lineTo(4.2f, 6.2f); path.close(); cv.drawPath(path, p); break;
            case FOLDER:
                path.moveTo(3.4f, 7.4f); path.lineTo(9.6f, 7.4f); path.lineTo(11.6f, 9.8f);
                path.lineTo(20.6f, 9.8f); path.lineTo(20.6f, 18.6f); path.lineTo(3.4f, 18.6f); path.close();
                cv.drawPath(path, p); break;
            case LOCK:
                r.set(5f, 10.4f, 19f, 20.6f); cv.drawRoundRect(r, 2.2f, 2.2f, p);
                path.reset(); path.moveTo(8.4f, 10.4f); path.lineTo(8.4f, 8.2f);
                path.cubicTo(8.4f, 5.2f, 15.6f, 5.2f, 15.6f, 8.2f); path.lineTo(15.6f, 10.4f);
                cv.drawPath(path, p); break;
            case LOCK_OPEN:
                r.set(5f, 10.4f, 19f, 20.6f); cv.drawRoundRect(r, 2.2f, 2.2f, p);
                path.reset(); path.moveTo(8.4f, 10.4f); path.lineTo(8.4f, 7.4f);
                path.cubicTo(8.4f, 4.2f, 14.2f, 3.6f, 16.4f, 5.6f); cv.drawPath(path, p); break;
            case NOTE:
                r.set(4.4f, 3.2f, 19.6f, 20.8f); cv.drawRoundRect(r, 2.4f, 2.4f, p);
                cv.drawLine(8, 8.4f, 16, 8.4f, p); cv.drawLine(8, 12.2f, 16, 12.2f, p); cv.drawLine(8, 16f, 12.6f, 16f, p); break;
            case TAG:
                path.moveTo(4f, 4f); path.lineTo(12.4f, 4f); path.lineTo(20f, 11.6f); path.lineTo(12.2f, 19.4f);
                path.lineTo(4f, 11.6f); path.close(); cv.drawPath(path, p);
                p.setStyle(Paint.Style.FILL); cv.drawCircle(8.2f, 8.2f, 1.3f, p); break;
            case BRIEF:
                r.set(3.2f, 7.6f, 20.8f, 20.2f); cv.drawRoundRect(r, 2.4f, 2.4f, p);
                cv.drawLine(3.2f, 12.4f, 20.8f, 12.4f, p);
                path.reset(); path.moveTo(9f, 7.6f); path.lineTo(9f, 5.6f);
                path.cubicTo(9f, 4.2f, 15f, 4.2f, 15f, 5.6f); path.lineTo(15f, 7.6f); cv.drawPath(path, p); break;
            case DOTS:
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(12, 5.4f, 1.7f, p); cv.drawCircle(12, 12, 1.7f, p); cv.drawCircle(12, 18.6f, 1.7f, p); break;
            case TRASH:
                cv.drawLine(4.6f, 7f, 19.4f, 7f, p);
                path.moveTo(7.4f, 7f); path.lineTo(8.6f, 20.2f); path.lineTo(15.4f, 20.2f); path.lineTo(16.6f, 7f);
                cv.drawPath(path, p);
                path.reset(); path.moveTo(9.4f, 7f); path.lineTo(9.4f, 4.6f); path.lineTo(14.6f, 4.6f); path.lineTo(14.6f, 7f);
                cv.drawPath(path, p); break;
            case EDIT:
                path.moveTo(4.4f, 19.6f); path.lineTo(5.6f, 14.4f); path.lineTo(15.6f, 4.4f); path.lineTo(19.6f, 8.4f);
                path.lineTo(9.6f, 18.4f); path.close(); cv.drawPath(path, p);
                cv.drawLine(14.4f, 5.6f, 18.4f, 9.6f, p); break;
            case SHARE:
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(6.2f, 12, 2.2f, p); cv.drawCircle(17.8f, 6.4f, 2.2f, p); cv.drawCircle(17.8f, 17.6f, 2.2f, p);
                p.setStyle(Paint.Style.STROKE);
                cv.drawLine(8.2f, 11f, 15.8f, 7.2f, p); cv.drawLine(8.2f, 13f, 15.8f, 16.8f, p); break;
            case COPY:
                r.set(8.4f, 8.4f, 20.4f, 20.4f); cv.drawRoundRect(r, 2.2f, 2.2f, p);
                path.moveTo(15.6f, 8.4f); path.lineTo(15.6f, 5.8f); path.lineTo(3.6f, 5.8f); path.lineTo(3.6f, 15.6f);
                path.lineTo(8.4f, 15.6f); cv.drawPath(path, p); break;
            case MOON:
                path.moveTo(20f, 14.4f); path.cubicTo(18.6f, 15.2f, 16.9f, 15.6f, 15.2f, 15.6f);
                path.cubicTo(10.2f, 15.6f, 6.2f, 11.6f, 6.2f, 6.6f);
                path.cubicTo(6.2f, 5.6f, 6.3f, 4.6f, 6.6f, 3.7f);
                path.cubicTo(3.9f, 5.4f, 2.2f, 8.4f, 2.2f, 11.8f); path.cubicTo(2.2f, 16.9f, 6.3f, 21f, 11.4f, 21f);
                path.cubicTo(15.2f, 21f, 18.4f, 18.7f, 20f, 14.4f); path.close(); cv.drawPath(path, p); break;
            case SUN:
                cv.drawCircle(12, 12, 4.4f, p);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4.0;
                    cv.drawLine(12 + (float) Math.cos(a) * 7f, 12 + (float) Math.sin(a) * 7f,
                            12 + (float) Math.cos(a) * 9.4f, 12 + (float) Math.sin(a) * 9.4f, p);
                }
                break;
            case DOWNLOAD:
                cv.drawLine(12, 3.6f, 12, 15.4f, p);
                path.moveTo(6.6f, 10.2f); path.lineTo(12, 15.6f); path.lineTo(17.4f, 10.2f); cv.drawPath(path, p);
                cv.drawLine(4.6f, 20.2f, 19.4f, 20.2f, p); break;
            case UPLOAD:
                cv.drawLine(12, 15.6f, 12, 3.8f, p);
                path.moveTo(6.6f, 9f); path.lineTo(12, 3.4f); path.lineTo(17.4f, 9f); cv.drawPath(path, p);
                cv.drawLine(4.6f, 20.2f, 19.4f, 20.2f, p); break;
            case REFRESH:
                r.set(4.2f, 4.2f, 19.8f, 19.8f);
                cv.drawArc(r, -60, 280, false, p);
                path.moveTo(12.4f, 1.6f); path.lineTo(17.2f, 4.6f); path.lineTo(12.4f, 7.6f); cv.drawPath(path, p); break;
            case LINK:
                path.moveTo(9.4f, 14.6f); path.lineTo(14.6f, 9.4f); cv.drawPath(path, p);
                r.set(2.6f, 9.6f, 10.2f, 17.2f); cv.drawArc(r, 90, 180, false, p);
                r.set(13.8f, 6.8f, 21.4f, 14.4f); cv.drawArc(r, 270, 180, false, p); break;
            case EYE:
                path.moveTo(2.4f, 12f); path.cubicTo(6f, 6.4f, 18f, 6.4f, 21.6f, 12f);
                path.cubicTo(18f, 17.6f, 6f, 17.6f, 2.4f, 12f); cv.drawPath(path, p);
                cv.drawCircle(12, 12, 2.6f, p); break;
            case EYE_OFF:
                path.moveTo(2.4f, 12f); path.cubicTo(6f, 6.4f, 18f, 6.4f, 21.6f, 12f);
                path.cubicTo(18f, 17.6f, 6f, 17.6f, 2.4f, 12f); cv.drawPath(path, p);
                cv.drawCircle(12, 12, 2.6f, p);
                cv.drawLine(3.6f, 20.4f, 20.4f, 3.6f, p); break;
            case KEY:
                cv.drawCircle(6.6f, 12f, 4.2f, p);
                cv.drawLine(10.8f, 12f, 20.6f, 12f, p);
                cv.drawLine(15.6f, 12f, 15.6f, 16.2f, p);
                cv.drawLine(19.2f, 12f, 19.2f, 15.2f, p);
                break;
            case BACKSPACE:
                path.moveTo(9.2f, 5.4f); path.lineTo(20.4f, 5.4f); path.lineTo(20.4f, 18.6f);
                path.lineTo(9.2f, 18.6f); path.lineTo(3.6f, 12f); path.close();
                cv.drawPath(path, p);
                cv.drawLine(12.2f, 9.4f, 16.4f, 14.6f, p);
                cv.drawLine(16.4f, 9.4f, 12.2f, 14.6f, p);
                break;
            case MUSIC:
                p.setStyle(Paint.Style.FILL);
                cv.drawOval(new RectF(4.6f, 14.6f, 9.8f, 19.4f), p);
                cv.drawOval(new RectF(13.4f, 12.2f, 18.6f, 17f), p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.0f);
                cv.drawLine(9.4f, 17f, 9.4f, 5.6f, p);
                cv.drawLine(18.2f, 14.6f, 18.2f, 3.4f, p);
                cv.drawLine(9.4f, 5.6f, 18.2f, 3.4f, p);
                p.setStrokeWidth(1.9f); break;
            case CROSS:
                cv.drawCircle(12, 12, 9.2f, p);
                p.setStrokeWidth(2.6f);
                cv.drawLine(12, 6.4f, 12, 17.6f, p);
                cv.drawLine(6.4f, 12, 17.6f, 12, p);
                p.setStrokeWidth(1.9f); break;
            case BRUSH:
                path.moveTo(14.6f, 4.2f); path.lineTo(19.8f, 9.4f); path.lineTo(11.4f, 17.8f);
                path.lineTo(6.2f, 12.6f); path.close(); cv.drawPath(path, p);
                path.reset(); path.moveTo(6.2f, 12.6f); path.lineTo(4.4f, 19.6f); path.lineTo(11.4f, 17.8f);
                cv.drawPath(path, p); break;
            case MONITOR:
                r.set(2.8f, 4.2f, 21.2f, 16.2f); cv.drawRoundRect(r, 2.2f, 2.2f, p);
                cv.drawLine(9.4f, 20.4f, 14.6f, 20.4f, p);
                cv.drawLine(12f, 16.2f, 12f, 20.4f, p); break;
            case GAMEPAD:
                r.set(2.4f, 7.2f, 21.6f, 18.4f); cv.drawRoundRect(r, 5.4f, 5.4f, p);
                cv.drawLine(7.4f, 11.2f, 7.4f, 14.6f, p);
                cv.drawLine(5.6f, 12.9f, 9.2f, 12.9f, p);
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(16.2f, 11.6f, 1.25f, p);
                cv.drawCircle(18.4f, 14.2f, 1.25f, p);
                break;
            case INFO:
                cv.drawCircle(12, 12, 9f, p);
                p.setStyle(Paint.Style.FILL);
                cv.drawCircle(12, 7.4f, 1.3f, p);
                p.setStyle(Paint.Style.STROKE);
                cv.drawLine(12, 10.8f, 12, 17f, p); break;
            default: break;
        }
        cv.restore();
    }
}
