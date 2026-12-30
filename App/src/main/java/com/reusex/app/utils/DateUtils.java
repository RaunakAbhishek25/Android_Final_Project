package com.reusex.app.utils;

import com.reusex.app.models.Timestamp;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Date and relative timestamp formatting helpers using Indian locale.
 */
public final class DateUtils {

    private static final Locale INDIA_LOCALE = new Locale("en", "IN");

    private DateUtils() {}

    public static String formatRelativeTime(Timestamp timestamp) {
        if (timestamp == null) return "Just now";
        long diffMs = System.currentTimeMillis() - timestamp.toDate().getTime();
        if (diffMs < 0) return "Just now";

        long minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs);
        if (minutes < 1) return "Just now";
        if (minutes < 60) return minutes + "m ago";

        long hours = TimeUnit.MILLISECONDS.toHours(diffMs);
        if (hours < 24) return hours + "h ago";

        long days = TimeUnit.MILLISECONDS.toDays(diffMs);
        if (days < 7) return days + "d ago";

        return formatShortDate(timestamp);
    }

    public static String formatShortDate(Timestamp timestamp) {
        if (timestamp == null) return "";
        Date date = timestamp.toDate();
        return new SimpleDateFormat("dd MMM yyyy", INDIA_LOCALE).format(date);
    }

    public static String formatDateTime(Timestamp timestamp) {
        if (timestamp == null) return "";
        Date date = timestamp.toDate();
        return new SimpleDateFormat("dd MMM yyyy, hh:mm a", INDIA_LOCALE).format(date);
    }

    public static String formatChatTime(Timestamp timestamp) {
        if (timestamp == null) return "";
        Date date = timestamp.toDate();
        return new SimpleDateFormat("hh:mm a", INDIA_LOCALE).format(date);
    }
}
