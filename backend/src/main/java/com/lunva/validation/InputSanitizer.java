package com.lunva.validation;

/**
 * Shared input validation and sanitization utilities for LUNVA checkout, POS, and media uploads.
 */
public final class InputSanitizer {

    private InputSanitizer() {}

    public static boolean isValidEmail(String email) {
        return email != null && email.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }

    public static boolean isSafeFilename(String filename) {
        return filename != null && filename.matches("^[A-Za-z0-9._-]+$") && !filename.contains("..");
    }

    /** Detects raw 12–19 digit card PANs so they are never accepted or persisted in reference fields. */
    public static boolean looksLikeRawCardPan(String value) {
        if (value == null || value.isBlank()) return false;
        String digitsOnly = value.replaceAll("\\D", "");
        return digitsOnly.length() >= 12 && digitsOnly.length() <= 19;
    }

    public static String trimOrDefault(String value, String fallback, int maxLen) {
        String v = (value == null || value.trim().isEmpty()) ? fallback : value.trim();
        return v != null && v.length() > maxLen ? v.substring(0, maxLen) : v;
    }
}
