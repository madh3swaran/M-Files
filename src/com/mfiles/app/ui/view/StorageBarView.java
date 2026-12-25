package com.mfiles.app.ui.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Smooth rounded storage usage bar.
 */
public class StorageBarView extends View {
    private float ratio = 0f;
    private int trackColor = 0xFFE2E8F0;
    private int fillColor = 0xFF4F46E5;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public StorageBarView(Context context) {
        super(context);
    }

    public void setColors(int trackColor, int fillColor) {
        this.trackColor = trackColor;
        this.fillColor = fillColor;
        invalidate();
    }

    public void setProgress(float ratio) {
        this.ratio = Math.max(0f, Math.min(1f, ratio));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float r = h / 2f;

        paint.setColor(trackColor);
        canvas.drawRoundRect(new RectF(0, 0, w, h), r, r, paint);

        if (ratio > 0f) {
            float fillW = Math.max(h, w * ratio);
            paint.setColor(fillColor);
            canvas.drawRoundRect(new RectF(0, 0, fillW, h), r, r, paint);
        }
    }
}
