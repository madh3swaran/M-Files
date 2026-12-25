package com.mfiles.app.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Mathematical sine/cosine wave graph progress bar that curves smoothly up and down.
 */
public class WaveProgressView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wavePath = new Path();
    private float progress = 0f;
    private float phase = 0f;
    private int trackColor = 0xFF283044;
    private int waveColor = 0xFF818CF8;
    private ValueAnimator animator;

    public WaveProgressView(Context ctx) {
        super(ctx);
        wavePaint.setStyle(Paint.Style.STROKE);
        wavePaint.setStrokeCap(Paint.Cap.ROUND);
        wavePaint.setStrokeJoin(Paint.Join.ROUND);

        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setColors(int trackColor, int waveColor) {
        this.trackColor = trackColor;
        this.waveColor = waveColor;
        invalidate();
    }

    public void setProgress(float p) {
        this.progress = Math.max(0f, Math.min(1f, p));
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
            animator.setDuration(1400);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cy = h * 0.5f;
        trackPaint.setColor(trackColor);
        canvas.drawRoundRect(new RectF(0, cy - h * 0.16f, w, cy + h * 0.16f), h * 0.16f, h * 0.16f, trackPaint);

        float endX = Math.max(w * 0.06f, w * progress);
        float amp = h * 0.30f;
        float freq = (float) ((Math.PI * 6.0) / Math.max(1f, w));

        wavePath.reset();
        for (float x = 0; x <= endX; x += 3f) {
            float y = cy + (float) (Math.sin(x * freq - phase) * amp * 0.78
                    + Math.cos(x * freq * 2.0f - phase * 2.0f) * amp * 0.22);
            if (x == 0) wavePath.moveTo(x, y);
            else wavePath.lineTo(x, y);
        }

        glowPaint.setColor(0x44FFFFFF & waveColor | 0x44000000);
        glowPaint.setStrokeWidth(Math.max(5f, h * 0.28f));
        canvas.drawPath(wavePath, glowPaint);

        wavePaint.setColor(waveColor);
        wavePaint.setStrokeWidth(Math.max(3f, h * 0.16f));
        canvas.drawPath(wavePath, wavePaint);
    }
}
