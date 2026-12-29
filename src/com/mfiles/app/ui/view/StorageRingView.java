package com.mfiles.app.ui.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/**
 * Thick rounded-cap circular storage progress ring with centered percentage and "used" label.
 */
public class StorageRingView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pctPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();

    private float progress = 0f;
    private int trackColor = 0xFFF1F1F4;
    private int accentColor = 0xFF7C5CFF;
    private int subTextColor = 0xFF787885;

    public StorageRingView(Context ctx) {
        super(ctx);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);

        pctPaint.setTextAlign(Paint.Align.CENTER);
        pctPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        subPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTypeface(Typeface.SANS_SERIF);
    }

    public void setColors(int trackColor, int accentColor, int subTextColor) {
        this.trackColor = trackColor;
        this.accentColor = accentColor;
        this.subTextColor = subTextColor;
        invalidate();
    }

    public void setProgress(float p) {
        this.progress = Math.max(0f, Math.min(1f, p));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        int size = Math.min(w, h);
        if (size <= 0) return;

        float stroke = size * 0.115f;
        float half = stroke * 0.5f + 4f;
        float left = (w - size) * 0.5f + half;
        float top = (h - size) * 0.5f + half;
        arcRect.set(left, top, left + size - half * 2f, top + size - half * 2f);

        trackPaint.setColor(trackColor);
        trackPaint.setStrokeWidth(stroke);
        canvas.drawOval(arcRect, trackPaint);

        progressPaint.setColor(accentColor);
        progressPaint.setStrokeWidth(stroke);
        float sweep = Math.max(4f, 360f * progress);
        canvas.drawArc(arcRect, -90f, sweep, false, progressPaint);

        float cx = w * 0.5f;
        float cy = h * 0.5f;
        int pct = Math.round(progress * 100f);

        pctPaint.setColor(accentColor);
        pctPaint.setTextSize(size * 0.17f);
        subPaint.setColor(subTextColor);
        subPaint.setTextSize(size * 0.085f);

        canvas.drawText(pct + "%", cx, cy + pctPaint.getTextSize() * 0.16f, pctPaint);
        canvas.drawText("used", cx, cy + pctPaint.getTextSize() * 0.16f + subPaint.getTextSize() * 1.45f, subPaint);
    }
}
