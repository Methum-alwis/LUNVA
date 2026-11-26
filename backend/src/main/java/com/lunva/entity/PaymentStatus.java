package com.lunva.entity;

/**
 * Canonical payment lifecycle states for LUNVA Fashion (Online + Cashier POS).
 * Kept strictly separate from order fulfillment / delivery statuses.
 */
public enum PaymentStatus {
    PENDING,
    PENDING_VERIFICATION,
    PAID,
    FAILED,
    CANCELLED,
    REFUNDED;

    /**
     * Maps both canonical values and legacy database statuses (e.g. PENDING_COD,
     * PENDING_BANK_VERIFICATION, VERIFIED_PAID, SUCCESS, REJECTED) cleanly to a canonical state.
     */
    public static PaymentStatus normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return PENDING;
        }
        String u = raw.trim().toUpperCase();
        return switch (u) {
            case "PAID", "VERIFIED_PAID", "SUCCESS", "COMPLETED" -> PAID;
            case "PENDING_VERIFICATION", "PENDING_BANK_VERIFICATION", "AWAITING_VERIFICATION" -> PENDING_VERIFICATION;
            case "FAILED", "REJECTED", "DECLINED", "ERROR" -> FAILED;
            case "CANCELLED", "CANCELED", "VOIDED" -> CANCELLED;
            case "REFUNDED", "CHARGEBACK" -> REFUNDED;
            default -> PENDING;
        };
    }

    public static boolean isSettledPaid(String raw) {
        return normalize(raw) == PAID;
    }

    public static boolean isPendingLike(String raw) {
        PaymentStatus st = normalize(raw);
        return st == PENDING || st == PENDING_VERIFICATION;
    }

    public static boolean isTerminalNonRevenue(String raw) {
        PaymentStatus st = normalize(raw);
        return st == FAILED || st == CANCELLED || st == REFUNDED;
    }
}
