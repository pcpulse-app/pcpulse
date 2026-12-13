package com.md.mread;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** A small red/black switch that looks the same on every phone. */
public class ToggleView extends View {

    public interface OnCheckedChangeListener {
        void onCheckedChanged(boolean checked);
    }

    private static final int OFF_TRACK = Color.parseColor("#FF2A2A33");
    private static final int ON_TRACK = Color.parseColor("#FFE11D2A");

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArgbEvaluator evaluator = new ArgbEvaluator();

    private boolean checked = true;
    private float progress = 1f;
    private ValueAnimator anim;
    private OnCheckedChangeListener listener;

    public ToggleView(Context c) {
        super(c);
        setClickable(true);
    }

    public ToggleView(Context c, AttributeSet a) {
        super(c, a);
        setClickable(true);
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener l) {
        listener = l;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean value) {
        checked = value;
        animateTo(value ? 1f : 0f);
        invalidate();
    }

    private void animateTo(float target) {
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(progress, target);
        anim.setDuration(180);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                progress = (float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = resolve(widthSpec, dp(50));
        int h = resolve(heightSpec, dp(29));
        setMeasuredDimension(w, h);
    }

    private int resolve(int spec, int fallback) {
        int mode = MeasureSpec.getMode(spec);
        int size = MeasureSpec.getSize(spec);
        if (mode == MeasureSpec.EXACTLY) return size;
        if (mode == MeasureSpec.AT_MOST) return Math.min(size, fallback);
        return fallback;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float r = h / 2f;

        paint.setColor((Integer) evaluator.evaluate(progress, OFF_TRACK, ON_TRACK));
        canvas.drawRoundRect(0, 0, w, h, r, r, paint);

        float knobR = r - dp(3);
        float cx = r + (w - 2 * r) * progress;
        paint.setColor(Color.WHITE);
        canvas.drawCircle(cx, r, knobR, paint);
    }

    @Override
    public boolean performClick() {
        checked = !checked;
        animateTo(checked ? 1f : 0f);
        if (listener != null) listener.onCheckedChanged(checked);
        return true;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
