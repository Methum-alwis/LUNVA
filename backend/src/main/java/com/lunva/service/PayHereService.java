package com.lunva.service;

import com.lunva.entity.Order;
import com.lunva.entity.DeliverySetting;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Official PayHere Checkout API integration (Sandbox & Live).
 *
 * Security guarantees:
 * - Merchant ID and Merchant Secret are loaded strictly from environment variables / server config.
 * - Checkout request hash is computed exclusively on the backend; the secret is NEVER sent to browsers.
 * - Server-to-server IPN callbacks (/api/payments/payhere/notify) are verified with constant-time MD5
 *   signature verification plus merchant_id, order_id, amount, currency, and status_code checks.
 * - When credentials are absent, PayHere remains safely disabled and never simulates a paid order.
 */
@Service
public class PayHereService {

    public static final String SANDBOX_CHECKOUT_URL = "https://sandbox.payhere.lk/pay/checkout";
    public static final String LIVE_CHECKOUT_URL = "https://www.payhere.lk/pay/checkout";
    public static final String SANDBOX_PREAPPROVE_URL = "https://sandbox.payhere.lk/pay/preapprove";
    public static final String LIVE_PREAPPROVE_URL = "https://www.payhere.lk/pay/preapprove";
    public static final String DEFAULT_CURRENCY = "LKR";

    @Value("${lunva.payhere.merchant-id:}")
    private String merchantId;

    @Value("${lunva.payhere.merchant-secret:}")
    private String merchantSecret;

    @Value("${lunva.payhere.mode:SANDBOX}")
    private String envMode;

    @Value("${lunva.payhere.public-base-url:http://localhost:8080}")
    private String envPublicBaseUrl;

    @Value("${lunva.payhere.tokenization-enabled:false}")
    private boolean tokenizationEnabled;

    @Value("${lunva.payhere.charging-enabled:false}")
    private boolean chargingEnabled;

    @Autowired(required = false)
    private DeliveryService deliveryService;

    public boolean hasCredentials() {
        return merchantId != null && !merchantId.isBlank()
                && merchantSecret != null && !merchantSecret.isBlank();
    }

    public boolean isEnabledAndConfigured() {
        if (!hasCredentials()) return false;
        if (deliveryService != null) {
            try {
                DeliverySetting s = deliveryService.getSettings();
                if (s != null && Boolean.FALSE.equals(s.getPayhereEnabled())) {
                    return false;
                }
            } catch (Exception ignored) {}
        }
        return true;
    }

    public String getActiveMode() {
        if (deliveryService != null) {
            try {
                DeliverySetting s = deliveryService.getSettings();
                if (s != null && s.getPayhereMode() != null && !s.getPayhereMode().isBlank()) {
                    return "LIVE".equalsIgnoreCase(s.getPayhereMode().trim()) ? "LIVE" : "SANDBOX";
                }
            } catch (Exception ignored) {}
        }
        return "LIVE".equalsIgnoreCase(envMode != null ? envMode.trim() : "") ? "LIVE" : "SANDBOX";
    }

    public String getEffectiveMode() {
        return getActiveMode();
    }

    public boolean isSandbox() {
        return !"LIVE".equalsIgnoreCase(getActiveMode());
    }

    public String getCheckoutEndpointUrl() {
        return isSandbox() ? SANDBOX_CHECKOUT_URL : LIVE_CHECKOUT_URL;
    }

    public String getCheckoutEndpoint() {
        return getCheckoutEndpointUrl();
    }

    public boolean isTokenizationAvailable() {
        return isEnabledAndConfigured() && tokenizationEnabled;
    }

    public boolean isSavedCardChargingEnabled() {
        return isTokenizationAvailable() && chargingEnabled;
    }

    public String getPreapproveEndpointUrl() {
        return isSandbox() ? SANDBOX_PREAPPROVE_URL : LIVE_PREAPPROVE_URL;
    }

    public String getNotifyUrl() {
        return getPublicBaseUrl() + "/api/payments/payhere/notify";
    }

    public String getPreapproveNotifyUrl() {
        return getPublicBaseUrl() + "/api/payments/payhere/preapprove/notify";
    }

    public String getPublicBaseUrl() {
        String base = envPublicBaseUrl;
        if (deliveryService != null) {
            try {
                DeliverySetting s = deliveryService.getSettings();
                if (s != null && s.getPayhereBaseUrl() != null && !s.getPayhereBaseUrl().isBlank()) {
                    base = s.getPayhereBaseUrl().trim();
                }
            } catch (Exception ignored) {}
        }
        if (base == null || base.isBlank()) base = "http://localhost:8080";
        return base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }

    public String getMaskedMerchantId() {
        if (merchantId == null || merchantId.isBlank()) return "Not Configured";
        String m = merchantId.trim();
        if (m.length() <= 4) return "****";
        return m.substring(0, 2) + "****" + m.substring(m.length() - 2);
    }

    public String getConfiguredMerchantId() {
        return merchantId != null ? merchantId.trim() : "";
    }

    /**
     * Official PayHere Checkout API request hash:
     * UPPER(MD5(merchant_id + order_id + formatted_amount(2dp) + currency + UPPER(MD5(merchant_secret))))
     */
    public String generateCheckoutHash(String orderId, double amount, String currency) {
        if (!hasCredentials()) {
            throw new IllegalStateException("PayHere merchant credentials are not configured.");
        }
        String curr = (currency != null && !currency.isBlank()) ? currency.trim().toUpperCase(Locale.ROOT) : DEFAULT_CURRENCY;
        String formattedAmount = formatAmount(amount);
        String hashedSecret = md5Upper(merchantSecret.trim());
        return md5Upper(merchantId.trim() + orderId.trim() + formattedAmount + curr + hashedSecret);
    }

    /**
     * Official PayHere server-to-server IPN signature verification:
     * UPPER(MD5(merchant_id + order_id + payhere_amount + payhere_currency + status_code + UPPER(MD5(merchant_secret))))
     */
    public boolean verifyNotificationSignature(String incomingMerchantId,
                                               String orderId,
                                               String payhereAmount,
                                               String payhereCurrency,
                                               String statusCode,
                                               String providedMd5Sig) {
        if (!hasCredentials()) return false;
        if (incomingMerchantId == null || orderId == null || payhereAmount == null
                || payhereCurrency == null || statusCode == null || providedMd5Sig == null) {
            return false;
        }
        if (!merchantId.trim().equals(incomingMerchantId.trim())) {
            return false;
        }
        String hashedSecret = md5Upper(merchantSecret.trim());
        String expected = md5Upper(
                incomingMerchantId.trim()
                        + orderId.trim()
                        + payhereAmount.trim()
                        + payhereCurrency.trim()
                        + statusCode.trim()
                        + hashedSecret
        );
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        byte[] providedBytes = providedMd5Sig.trim().toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedBytes, providedBytes);
    }

    /**
     * Builds the signed PayHere Checkout POST form parameters for a server-verified order.
     * Never includes the merchant secret.
     */
    public Map<String, String> buildCheckoutFormPayload(Order primaryBooking,
                                                        String orderReference,
                                                        double authoritativeAmount,
                                                        String itemsSummary) {
        if (!isEnabledAndConfigured()) {
            throw new IllegalStateException("PayHere online card checkout is currently disabled or awaiting merchant credentials.");
        }
        String baseUrl = getPublicBaseUrl();
        String fullName = primaryBooking.getBookingName() != null ? primaryBooking.getBookingName().trim() : "LUNVA Client";
        String[] parts = fullName.split("\\s+", 2);
        String firstName = parts.length > 0 && !parts[0].isBlank() ? parts[0] : "LUNVA";
        String lastName = parts.length > 1 && !parts[1].isBlank() ? parts[1] : "Client";

        String formattedAmount = formatAmount(authoritativeAmount);
        String hash = generateCheckoutHash(orderReference, authoritativeAmount, DEFAULT_CURRENCY);

        Map<String, String> params = new LinkedHashMap<>();
        params.put("merchant_id", merchantId.trim());
        params.put("return_url", baseUrl + "/payment/payhere/return?order_id=" + orderReference);
        params.put("cancel_url", baseUrl + "/payment/payhere/cancel?order_id=" + orderReference);
        params.put("notify_url", baseUrl + "/api/payments/payhere/notify");
        params.put("order_id", orderReference);
        params.put("items", itemsSummary != null && !itemsSummary.isBlank() ? truncate(itemsSummary, 250) : "LUNVA Atelier Order " + orderReference);
        params.put("currency", DEFAULT_CURRENCY);
        params.put("amount", formattedAmount);
        params.put("first_name", truncate(firstName, 60));
        params.put("last_name", truncate(lastName, 60));
        params.put("email", primaryBooking.getCustomerEmail() != null ? primaryBooking.getCustomerEmail().trim() : "client@lunva.lk");
        params.put("phone", primaryBooking.getCustomerPhone() != null ? primaryBooking.getCustomerPhone().trim() : "0770000000");
        params.put("address", truncate(primaryBooking.getShippingAddress() != null ? primaryBooking.getShippingAddress() : "Colombo", 200));
        params.put("city", truncate(primaryBooking.getCity() != null ? primaryBooking.getCity() : "Colombo", 60));
        params.put("country", "Sri Lanka");
        params.put("hash", hash);
        return params;
    }

    /**
     * Builds the signed PayHere Preapproval API POST form parameters for hosted card tokenization.
     * Raw card numbers and CVVs are entered solely on PayHere's external hosted page.
     */
    public Map<String, String> buildPreapprovalFormPayload(com.lunva.entity.User user, String preapprovalRef) {
        if (!isTokenizationAvailable()) {
            throw new IllegalStateException("PayHere card tokenization (Preapproval API) is currently disabled or awaiting merchant credentials.");
        }
        String baseUrl = getPublicBaseUrl();
        String hash = generateCheckoutHash(preapprovalRef, 0.0, DEFAULT_CURRENCY);

        Map<String, String> params = new LinkedHashMap<>();
        params.put("merchant_id", merchantId.trim());
        params.put("return_url", baseUrl + "/payment/payhere/preapprove/return?ref=" + preapprovalRef);
        params.put("cancel_url", baseUrl + "/payment/payhere/preapprove/cancel?ref=" + preapprovalRef);
        params.put("notify_url", getPreapproveNotifyUrl());
        params.put("order_id", preapprovalRef);
        params.put("items", "LUNVA Saved Card Verification");
        params.put("currency", DEFAULT_CURRENCY);
        params.put("amount", formatAmount(0.0));
        params.put("first_name", truncate(user.getFirstName() != null ? user.getFirstName() : "LUNVA", 60));
        params.put("last_name", truncate(user.getLastName() != null ? user.getLastName() : "Client", 60));
        params.put("email", user.getEmail() != null ? user.getEmail().trim() : "client@lunva.lk");
        params.put("phone", user.getPhoneNumber() != null && !user.getPhoneNumber().isBlank() ? user.getPhoneNumber().trim() : "0770000000");
        params.put("address", truncate(user.getAddress() != null && !user.getAddress().isBlank() ? user.getAddress() : "Colombo 07", 200));
        params.put("city", truncate(user.getCity() != null && !user.getCity().isBlank() ? user.getCity() : "Colombo", 60));
        params.put("country", "Sri Lanka");
        params.put("hash", hash);
        return params;
    }

    public static String formatAmount(double amount) {
        return String.format(Locale.US, "%.2f", Math.max(0.0, amount));
    }

    public static String md5Upper(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).toUpperCase(Locale.ROOT);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to compute PayHere MD5 hash", e);
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
}
