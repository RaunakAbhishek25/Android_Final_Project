package com.reusex.app.utils;

import android.annotation.SuppressLint;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/**
 * Lightweight, optimized UI animation helpers for cards, wishlist hearts, and press feedback.
 */
public final class UIAnimUtils {

    private UIAnimUtils() {}

    /**
     * Smooth fade + upward slide entrance animation for RecyclerView cards.
     */
    public static void animateCardEntrance(View view, int position) {
        if (view == null) return;
        view.setAlpha(0f);
        view.setTranslationY(24f);
        long delay = Math.min(position * 25L, 125L);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(260)
                .setStartDelay(delay)
                .start();
    }

    /**
     * Bouncy heart pop animation when toggling wishlist items.
     */
    public static void animateHeartPop(View heartView) {
        if (heartView == null) return;
        heartView.animate().cancel();
        heartView.setScaleX(0.7f);
        heartView.setScaleY(0.7f);
        heartView.animate()
                .scaleX(1.22f)
                .scaleY(1.22f)
                .setDuration(130)
                .setInterpolator(new OvershootInterpolator())
                .withEndAction(() -> heartView.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(120)
                        .start())
                .start();
    }

    /**
     * Subtle tactile press scale effect for buttons and featured cards.
     */
    @SuppressLint("ClickableViewAccessibility")
    public static void attachPressEffect(View view) {
        if (view == null) return;
        view.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(110).start();
                    break;
            }
            return false;
        });
    }

    /**
     * Creates an isolated pill drawable for carousel/onboarding indicator dots without mutating shared XML resources.
     */
    public static GradientDrawable createDotDrawable(int colorInt) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(100f);
        drawable.setColor(colorInt);
        return drawable;
    }
}
