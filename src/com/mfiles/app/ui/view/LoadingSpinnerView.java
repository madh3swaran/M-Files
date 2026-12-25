package com.mfiles.app.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Fast, unique hi-tech orbital loading spinner icon.
 */
public class LoadingSpinnerView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float angle = 0f;
    private int primaryColor = 0xFF818CF8;
    private int secondaryColor = 0xFF38BDF8;
    private ValueAnimator anim;

    public LoadingSpinnerView(Context ctx) {
        super(ctx);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setColors(int primary, int secondary) {
        this.primaryColor = primary;
        this.secondaryColor = secondary;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0f, 360f);
            anim.setDuration(750);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> {
                angle = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w * 0.5f, cy = h * 0.5f;
        float r1 = Math.min(w, h) * 0.40f;
        float r2 = Math.min(w, h) * 0.25f;

        p.setStrokeWidth(Math.max(3f, w * 0.08f));
        p.setColor(primaryColor);
        c.drawArc(new RectF(cx - r1, cy - r1, cx + r1, cy + r1), angle, 210f, false, p);

        p.setStrokeWidth(Math.max(2.5f, w * 0.06f));
        p.setColor(secondaryColor);
        c.drawArc(new RectF(cx - r2, cy - r2, cx + r2, cy + r2), -angle * 1.5f, 160f, false, p);
    }
}
