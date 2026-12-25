package com.mfiles.app.util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;

/**
 * Helper methods for density-independent pixels and Material 3 rounded drawables.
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

    public static Drawable rippleRounded(int fillColor, int rippleColor, int radiusPx) {
        Drawable content = roundedRect(fillColor, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }
}
