package com.reusex.app.utils;

/**
 * Formats all prices strictly in Indian Rupees (INR / ₹) using Indian numbering grouping (e.g., ₹1,50,000).
 */
public final class CurrencyUtils {

    private CurrencyUtils() {}

    /**
     * Formats an INR amount deterministically as ₹199, ₹1,299, ₹25,000, ₹1,50,000.
     * Never outputs foreign currencies and avoids OEM ICU/CLDR inconsistencies.
     */
    public static String formatInr(double amount) {
        if (amount <= 0) {
            return "₹0";
        }
        long rounded = Math.round(amount);
        String digits = Long.toString(rounded);
        if (digits.length() <= 3) {
            return "₹" + digits;
        }
        String lastThree = digits.substring(digits.length() - 3);
        String remaining = digits.substring(0, digits.length() - 3);
        StringBuilder prefix = new StringBuilder();
        int len = remaining.length();
        for (int i = 0; i < len; i++) {
            prefix.append(remaining.charAt(i));
            int remainingFromHere = len - 1 - i;
            if (remainingFromHere > 0 && remainingFromHere % 2 == 0) {
                prefix.append(',');
            }
        }
        return "₹" + prefix + "," + lastThree;
    }

    /**
     * Formats a donation price as FREE (₹0) or FREE.
     */
    public static String formatDonationLabel(boolean includeZeroInr) {
        return includeZeroInr ? "FREE (₹0)" : "FREE";
    }

    /**
     * Checks whether a given INR price fits the selected price bracket string.
     */
    public static boolean matchesPriceBracket(double price, String bracket) {
        if (bracket == null || Constants.PRICE_ALL.equals(bracket)) {
            return true;
        }
        switch (bracket) {
            case Constants.PRICE_UNDER_500:
                return price < 500;
            case Constants.PRICE_500_1000:
                return price >= 500 && price <= 1000;
            case Constants.PRICE_1000_5000:
                return price >= 1000 && price <= 5000;
            case Constants.PRICE_5000_10000:
                return price >= 5000 && price <= 10000;
            case Constants.PRICE_ABOVE_10000:
                return price > 10000;
            default:
                return true;
        }
    }
}
