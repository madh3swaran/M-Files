package com.mfiles.app.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Modern high-quality Material 3 Expressive waveform progress bar with
 * smooth quadratic Bezier curves, gradient shader, ambient echo wave, and start/end nodes.
 */
public class WaveProgressView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint echoPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint corePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path wavePath = new Path();
    private final Path echoPath = new Path();
    private final Path fillPath = new Path();

    private float progress = 0f;
    private float phase = 0f;
    private int trackColor = 0xFF283044;
    private int waveColor = 0xFF818CF8;
    private int secondaryColor = 0xFF38BDF8;
    private int lastWidth = -1;
    private ValueAnimator animator;

    public WaveProgressView(Context ctx) {
        super(ctx);
        trackPaint.setStyle(Paint.Style.FILL);

        wavePaint.setStyle(Paint.Style.STROKE);
        wavePaint.setStrokeCap(Paint.Cap.ROUND);
        wavePaint.setStrokeJoin(Paint.Join.ROUND);

        echoPaint.setStyle(Paint.Style.STROKE);
        echoPaint.setStrokeCap(Paint.Cap.ROUND);
        echoPaint.setStrokeJoin(Paint.Join.ROUND);

        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
        glowPaint.setStrokeJoin(Paint.Join.ROUND);

        fillPaint.setStyle(Paint.Style.FILL);
        nodePaint.setStyle(Paint.Style.FILL);
        corePaint.setStyle(Paint.Style.FILL);
    }

    public void setColors(int trackColor, int waveColor) {
        this.trackColor = trackColor;
        this.waveColor = waveColor;
        this.secondaryColor = shiftHueBright(waveColor);
        this.lastWidth = -1;
        invalidate();
    }

    public void setProgress(float p) {
        this.progress = Math.max(0f, Math.min(1f, p));
        invalidate();
    }

    private int shiftHueBright(int c) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        hsv[0] = (hsv[0] + 38f) % 360f;
        hsv[1] = Math.min(1f, hsv[1] * 0.9f + 0.1f);
        hsv[2] = Math.min(1f, hsv[2] + 0.12f);
        return Color.HSVToColor(Color.alpha(c), hsv);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
            animator.setDuration(2400);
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

    private float waveY(float x, float startX, float span, float cy, float amp, float freq, float phaseShift) {
        float t = span > 1f ? Math.max(0f, Math.min(1f, (x - startX) / span)) : 0f;
        float envelope = (float) Math.sin(t * Math.PI);
        float shapedAmp = amp * (0.35f + 0.65f * envelope);
        return cy + (float) (Math.sin(x * freq - phase + phaseShift) * shapedAmp * 0.76
                + Math.cos(x * freq * 1.9f - phase * 1.5f + phaseShift) * shapedAmp * 0.24);
    }

    private void buildSmoothPath(Path path, float startX, float endX, float span, float cy, float amp, float freq, float phaseShift) {
        path.reset();
        float y0 = waveY(startX, startX, span, cy, amp, freq, phaseShift);
        path.moveTo(startX, y0);
        if (endX <= startX + 0.5f) return;

        float step = 2.0f;
        float prevX = startX;
        float prevY = y0;
        for (float x = startX + step; x < endX; x += step) {
            float y = waveY(x, startX, span, cy, amp, freq, phaseShift);
            float midX = (prevX + x) * 0.5f;
            float midY = (prevY + y) * 0.5f;
            path.quadTo(prevX, prevY, midX, midY);
            prevX = x;
            prevY = y;
        }
        float endY = waveY(endX, startX, span, cy, amp, freq, phaseShift);
        path.quadTo(prevX, prevY, endX, endY);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cy = h * 0.5f;
        float pad = Math.max(8f, h * 0.26f);
        float usableW = Math.max(1f, w - pad * 2f);

        if (lastWidth != w) {
            lastWidth = w;
            wavePaint.setShader(new LinearGradient(
                    pad, 0, w - pad, 0,
                    new int[]{waveColor, secondaryColor, waveColor},
                    new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP));
            fillPaint.setShader(new LinearGradient(
                    0, 0, 0, h,
                    (waveColor & 0x00FFFFFF) | 0x36000000,
                    (waveColor & 0x00FFFFFF) | 0x02000000,
                    Shader.TileMode.CLAMP));
        }

        // Modern pill track
        trackPaint.setColor(trackColor);
        float trackH = Math.max(3f, h * 0.14f);
        canvas.drawRoundRect(new RectF(pad, cy - trackH * 0.5f, w - pad, cy + trackH * 0.5f),
                trackH * 0.5f, trackH * 0.5f, trackPaint);

        float startX = pad;
        float endX = startX + usableW * progress;
        float span = Math.max(1f, endX - startX);
        float amp = h * 0.29f;
        float freq = (float) ((Math.PI * 5.5) / usableW);

        // Ambient echo wave
        if (progress > 0.02f) {
            buildSmoothPath(echoPath, startX, endX, span, cy, amp * 0.72f, freq, 1.15f);
            echoPaint.setColor((secondaryColor & 0x00FFFFFF) | 0x42000000);
            echoPaint.setStrokeWidth(Math.max(2f, h * 0.10f));
            canvas.drawPath(echoPath, echoPaint);
        }

        // Primary smooth waveform + ambient underfill
        buildSmoothPath(wavePath, startX, endX, span, cy, amp, freq, 0f);
        if (progress > 0.02f) {
            fillPath.set(wavePath);
            fillPath.lineTo(endX, cy + h * 0.34f);
            fillPath.lineTo(startX, cy + h * 0.34f);
            fillPath.close();
            canvas.drawPath(fillPath, fillPaint);
        }

        glowPaint.setColor((waveColor & 0x00FFFFFF) | 0x38000000);
        glowPaint.setStrokeWidth(Math.max(6f, h * 0.30f));
        canvas.drawPath(wavePath, glowPaint);

        wavePaint.setStrokeWidth(Math.max(3.2f, h * 0.17f));
        canvas.drawPath(wavePath, wavePaint);

        float startY = waveY(startX, startX, span, cy, amp, freq, 0f);
        float endY = waveY(endX, startX, span, cy, amp, freq, 0f);

        // Starting anchor node
        float dotR = Math.max(3.6f, h * 0.19f);
        nodePaint.setColor((waveColor & 0x00FFFFFF) | 0x44000000);
        canvas.drawCircle(startX, startY, dotR * 1.55f, nodePaint);
        nodePaint.setColor(waveColor);
        canvas.drawCircle(startX, startY, dotR, nodePaint);
        corePaint.setColor(0xFFFFFFFF);
        canvas.drawCircle(startX, startY, dotR * 0.44f, corePaint);

        // Ending anchor node
        nodePaint.setColor((secondaryColor & 0x00FFFFFF) | 0x55000000);
        canvas.drawCircle(endX, endY, dotR * 1.8f, nodePaint);
        nodePaint.setColor(secondaryColor);
        canvas.drawCircle(endX, endY, dotR * 1.12f, nodePaint);
        corePaint.setColor(0xFFFFFFFF);
        canvas.drawCircle(endX, endY, dotR * 0.48f, corePaint);
    }
}
