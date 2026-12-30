package com.reusex.app.models;

public class OnboardingItem {
    private final String title;
    private final String description;
    private final int iconRes;
    private final String badge;

    public OnboardingItem(String title, String description, int iconRes, String badge) {
        this.title = title;
        this.description = description;
        this.iconRes = iconRes;
        this.badge = badge;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getIconRes() { return iconRes; }
    public String getBadge() { return badge; }
}
