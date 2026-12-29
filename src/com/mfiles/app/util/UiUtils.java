package com.mfiles.app.util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;

/**
 * Helper methods for density-independent pixels and Modern Material 3 / Glassmorphic drawables.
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
     * Smooth modern rounded glassmorphic panel (replaces angular rectangle HUD panels system-wide).
     */
    public static Drawable hudCard(int startColor, int endColor, int borderColor, int glowColor, int radiusBasePx) {
        int r = Math.max(18, Math.round(radiusBasePx * 1.6f));
        return hiTechCard(startColor, endColor, borderColor, 2, r);
    }

    public static Drawable rippleCard(int startColor, int endColor, int borderColor, int rippleColor, int radiusPx) {
        Drawable content = hiTechCard(startColor, endColor, borderColor, 2, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    public static Drawable rippleRounded(int fillColor, int rippleColor, int radiusPx) {
        Drawable content = roundedRect(fillColor, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }
}
