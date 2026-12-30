package com.reusex.app.models;

public class CategoryItem {
    private String categoryId;
    private String name;
    private int iconRes;
    private int bgColorRes;
    private String subtitle;
    private boolean active = true;

    public CategoryItem() {}

    public CategoryItem(String name, int iconRes, int bgColorRes, String subtitle) {
        this.name = name;
        this.iconRes = iconRes;
        this.bgColorRes = bgColorRes;
        this.subtitle = subtitle;
    }

    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getIconRes() { return iconRes; }
    public void setIconRes(int iconRes) { this.iconRes = iconRes; }

    public int getBgColorRes() { return bgColorRes; }
    public void setBgColorRes(int bgColorRes) { this.bgColorRes = bgColorRes; }

    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
