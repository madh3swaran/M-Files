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
 * Mathematical sine/cosine wave graph progress bar with distinct starting and end point nodes.
 */
public class WaveProgressView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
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

        nodePaint.setStyle(Paint.Style.FILL);
        corePaint.setStyle(Paint.Style.FILL);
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
            animator.setDuration(2600);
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

    private float waveY(float x, float cy, float amp, float freq) {
        return cy + (float) (Math.sin(x * freq - phase) * amp * 0.78
                + Math.cos(x * freq * 2.0f - phase * 2.0f) * amp * 0.22);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cy = h * 0.5f;
        float pad = Math.max(7f, h * 0.24f);
        float usableW = Math.max(1f, w - pad * 2f);

        trackPaint.setColor(trackColor);
        canvas.drawRoundRect(new RectF(pad, cy - h * 0.14f, w - pad, cy + h * 0.14f), h * 0.14f, h * 0.14f, trackPaint);

        float startX = pad;
        float endX = startX + usableW * progress;
        float amp = h * 0.28f;
        float freq = (float) ((Math.PI * 6.0) / usableW);

        wavePath.reset();
        float startY = waveY(startX, cy, amp, freq);
        wavePath.moveTo(startX, startY);
        for (float x = startX + 3f; x <= endX; x += 3f) {
            wavePath.lineTo(x, waveY(x, cy, amp, freq));
        }
        float endY = waveY(endX, cy, amp, freq);
        wavePath.lineTo(endX, endY);

        glowPaint.setColor((waveColor & 0x00FFFFFF) | 0x44000000);
        glowPaint.setStrokeWidth(Math.max(5f, h * 0.28f));
        canvas.drawPath(wavePath, glowPaint);

        wavePaint.setColor(waveColor);
        wavePaint.setStrokeWidth(Math.max(3f, h * 0.16f));
        canvas.drawPath(wavePath, wavePaint);

        // Starting point node
        float dotR = Math.max(3.5f, h * 0.20f);
        nodePaint.setColor((waveColor & 0x00FFFFFF) | 0x55000000);
        canvas.drawCircle(startX, startY, dotR * 1.45f, nodePaint);
        nodePaint.setColor(waveColor);
        canvas.drawCircle(startX, startY, dotR, nodePaint);
        corePaint.setColor(0xFFFFFFFF);
        canvas.drawCircle(startX, startY, dotR * 0.45f, corePaint);

        // Ending point node
        nodePaint.setColor((waveColor & 0x00FFFFFF) | 0x66000000);
        canvas.drawCircle(endX, endY, dotR * 1.65f, nodePaint);
        nodePaint.setColor(waveColor);
        canvas.drawCircle(endX, endY, dotR * 1.10f, nodePaint);
        corePaint.setColor(0xFFFFFFFF);
        canvas.drawCircle(endX, endY, dotR * 0.50f, corePaint);
    }
}
