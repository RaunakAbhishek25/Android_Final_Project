package com.reusex.app.utils;

import com.reusex.app.models.SellerReview;

import java.util.List;
import java.util.Locale;

/**
 * Computes and formats seller review ratings consistently across the app.
 */
public final class SellerRatingUtils {

    private SellerRatingUtils() {}

    public static double computeAverage(List<SellerReview> reviews) {
        if (reviews == null || reviews.isEmpty()) return 0.0;
        long total = 0;
        int count = 0;
        for (SellerReview r : reviews) {
            if (r != null && r.getRating() >= 1 && r.getRating() <= 5) {
                total += r.getRating();
                count++;
            }
        }
        return count == 0 ? 0.0 : (double) total / count;
    }

    public static String formatRatingBadge(List<SellerReview> reviews) {
        if (reviews == null || reviews.isEmpty()) {
            return "New";
        }
        int validCount = 0;
        long total = 0;
        for (SellerReview r : reviews) {
            if (r != null && r.getRating() >= 1 && r.getRating() <= 5) {
                total += r.getRating();
                validCount++;
            }
        }
        if (validCount == 0) return "New";
        double avg = (double) total / validCount;
        return String.format(Locale.US, "%.1f (%d)", avg, validCount);
    }
}
