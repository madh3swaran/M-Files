package com.mfiles.app.util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;

/**
 * Helper methods for density-independent pixels and Futuristic Hi-Tech HUD drawables.
 */
public class UiUtils {
    public static int dp(Context ctx, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics()));
    }

    public static Drawable roundedRect(int fillColor, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
        return gd;
    }

    public static Drawable topRoundedRect(int fillColor, int strokeColor, int strokePx, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setStroke(strokePx, strokeColor);
        gd.setCornerRadii(new float[]{radiusPx, radiusPx, radiusPx, radiusPx, 0, 0, 0, 0});
        return gd;
    }

    public static Drawable roundedRectStroke(int fillColor, int strokeColor, int strokePx, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setStroke(strokePx, strokeColor);
        gd.setCornerRadius(radiusPx);
        return gd;
    }

    public static Drawable hiTechCard(int startColor, int endColor, int strokeColor, int strokePx, int radiusPx) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{startColor, endColor});
        gd.setStroke(strokePx, strokeColor);
        gd.setCornerRadius(radiusPx);
        return gd;
    }

    /**
     * Futuristic chamfered sci-fi HUD panel with angled corners, gradient fill, and glowing corner reticles.
     */
    public static Drawable hudCard(int startColor, int endColor, int borderColor, int glowColor, int cutPx) {
        return new HudPanelDrawable(startColor, endColor, borderColor, glowColor, cutPx);
    }

    public static Drawable rippleRounded(int fillColor, int rippleColor, int radiusPx) {
        Drawable content = roundedRect(fillColor, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    private static class HudPanelDrawable extends Drawable {
        private final int startColor;
        private final int endColor;
        private final int borderColor;
        private final int glowColor;
        private final float cut;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint reticlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        HudPanelDrawable(int startColor, int endColor, int borderColor, int glowColor, int cutPx) {
            this.startColor = startColor;
            this.endColor = endColor;
            this.borderColor = borderColor;
            this.glowColor = glowColor;
            this.cut = Math.max(8f, cutPx);
            fillPaint.setStyle(Paint.Style.FILL);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(2f);
            reticlePaint.setStyle(Paint.Style.STROKE);
            reticlePaint.setStrokeWidth(4.5f);
            reticlePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void draw(Canvas canvas) {
            int w = getBounds().width();
            int h = getBounds().height();
            if (w <= 0 || h <= 0) return;

            float c = Math.min(cut, Math.min(w, h) * 0.28f);
            float r = Math.max(6f, c * 0.45f);
            Path p = new Path();
            p.moveTo(c, 1f);
            p.lineTo(w - r, 1f);
            p.lineTo(w - 1f, r);
            p.lineTo(w - 1f, h - c);
            p.lineTo(w - c, h - 1f);
            p.lineTo(r, h - 1f);
            p.lineTo(1f, h - r);
            p.lineTo(1f, c);
            p.close();

            fillPaint.setShader(new LinearGradient(0, 0, w, h, startColor, endColor, Shader.TileMode.CLAMP));
            canvas.drawPath(p, fillPaint);

            borderPaint.setColor(borderColor);
            canvas.drawPath(p, borderPaint);

            // Futuristic glowing corner reticles (top-left chamfer & bottom-right chamfer)
            reticlePaint.setColor(glowColor);
            float arm = Math.min(22f, Math.min(w, h) * 0.22f);
            canvas.drawLine(c, 2f, c + arm, 2f, reticlePaint);
            canvas.drawLine(2f, c, 2f, c + arm, reticlePaint);
            canvas.drawLine(w - c, h - 2f, w - c - arm, h - 2f, reticlePaint);
            canvas.drawLine(w - 2f, h - c, w - 2f, h - c - arm, reticlePaint);
        }

        @Override public void setAlpha(int a) { fillPaint.setAlpha(a); borderPaint.setAlpha(a); reticlePaint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { fillPaint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
