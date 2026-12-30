package com.reusex.app.utils;

import java.util.regex.Pattern;

/**
 * Input validation helpers for authentication, product listings, and Indian phone numbers.
 */
public final class ValidationUtils {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private ValidationUtils() {}

    private static boolean isEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }

    public static boolean isValidName(String name) {
        return !isEmpty(name) && name.trim().length() >= 2 && name.trim().length() <= 60;
    }

    public static boolean isValidEmail(String email) {
        return !isEmpty(email) && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    /**
     * Validates an Indian 10-digit mobile number (with optional +91 prefix).
     */
    public static boolean isValidIndianMobile(String mobile) {
        if (isEmpty(mobile)) return false;
        String cleaned = mobile.trim().replaceAll("[\\s-]", "");
        if (cleaned.startsWith("+91")) {
            cleaned = cleaned.substring(3);
        } else if (cleaned.startsWith("0") && cleaned.length() == 11) {
            cleaned = cleaned.substring(1);
        }
        return cleaned.matches("^[6-9]\\d{9}$");
    }

    public static String normalizeIndianMobile(String mobile) {
        if (isEmpty(mobile)) return "";
        String cleaned = mobile.trim().replaceAll("[\\s-]", "");
        if (cleaned.startsWith("+91")) {
            cleaned = cleaned.substring(3);
        } else if (cleaned.startsWith("0") && cleaned.length() == 11) {
            cleaned = cleaned.substring(1);
        }
        return cleaned;
    }

    public static boolean isValidPassword(String password) {
        return password != null && password.length() >= 8;
    }

    public static boolean isValidPrice(String priceText) {
        if (isEmpty(priceText)) return false;
        try {
            double val = Double.parseDouble(priceText.trim());
            return val >= 1 && val <= 10_000_000;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
