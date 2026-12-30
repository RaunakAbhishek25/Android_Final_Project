package com.reusex.app.models;

/**
 * Model representing a promotional banner slide on the Home carousel.
 */
public class BannerSlide {
    public final String badge;
    public final String title;
    public final String subtitle;
    public final String ctaText;
    public final int backgroundRes;
    public final int actionType; // 0 = Explore Marketplace, 1 = Sell Product, 2 = Donate Item

    public BannerSlide(String badge, String title, String subtitle, String ctaText, int backgroundRes, int actionType) {
        this.badge = badge;
        this.title = title;
        this.subtitle = subtitle;
        this.ctaText = ctaText;
        this.backgroundRes = backgroundRes;
        this.actionType = actionType;
    }
}
