package com.mfiles.app.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Smooth 1x-duration (~260-400ms) Material 3 & Anime touch/transition animations.
 */
public class AnimUtils {
    public static final int DUR_TOUCH_DOWN = 180;
    public static final int DUR_TOUCH_UP = 240;
    public static final int DUR_TRANSITION = 480;

    public static void attachTouchAnim(View view) {
        view.setClickable(true);
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate()
                            .scaleX(0.95f)
                            .scaleY(0.95f)
                            .alpha(0.88f)
                            .setDuration(DUR_TOUCH_DOWN)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(DUR_TOUCH_UP)
                            .setInterpolator(new OvershootInterpolator(1.4f))
                            .start();
                    break;
            }
            return false;
        });
    }

    public static void fadeSlideIn(View v) {
        v.setAlpha(0f);
        v.setTranslationY(36f);
        v.setVisibility(View.VISIBLE);
        v.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(DUR_TRANSITION)
                .setInterpolator(new DecelerateInterpolator(1.5f))
                .setListener(null)
                .start();
    }

    public static void slideUpFromBottom(View v, int heightPx) {
        v.setTranslationY(heightPx);
        v.setAlpha(0.5f);
        v.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(400)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    public static void popIn(View v) {
        if (v.getVisibility() == View.VISIBLE && v.getAlpha() == 1f) return;
        v.setAlpha(0f);
        v.setScaleX(0.92f);
        v.setScaleY(0.92f);
        v.setVisibility(View.VISIBLE);
        v.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(DUR_TRANSITION)
                .setInterpolator(new OvershootInterpolator(1.2f))
                .setListener(null)
                .start();
    }

    public static void popOut(View v) {
        if (v.getVisibility() != View.VISIBLE) return;
        v.animate()
                .alpha(0f)
                .scaleX(0.92f)
                .scaleY(0.92f)
                .setDuration(DUR_TOUCH_DOWN)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        v.setVisibility(View.GONE);
                        v.setAlpha(1f);
                        v.setScaleX(1f);
                        v.setScaleY(1f);
                    }
                })
                .start();
    }
}
