package com.lunva.service;

import com.lunva.entity.SavedPaymentMethod;
import com.lunva.entity.User;
import com.lunva.repository.SavedPaymentMethodRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Manages customer saved payment methods via PayHere Preapproval tokenization.
 * Strictly owner-scoped and consent-gated (never collects or stores raw card numbers or CVV).
 */
@Service
@Transactional
public class SavedPaymentMethodService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String ALPHANUM = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    @Autowired
    private SavedPaymentMethodRepository savedCardRepository;

    @Autowired
    private PayHereService payHereService;

    private static String randomCode(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(ALPHANUM.charAt(SECURE_RANDOM.nextInt(ALPHANUM.length())));
        }
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getActiveCardsForUser(Long userId) {
        if (userId == null) return List.of();
        return savedCardRepository.findByUserIdAndStatusOrderByIsDefaultDescCreatedAtDesc(userId, "ACTIVE")
                .stream()
                .map(this::toSafeDto)
                .toList();
    }

    public Map<String, Object> toSafeDto(SavedPaymentMethod card) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", card.getId());
        dto.put("provider", card.getProvider());
        dto.put("cardBrand", card.getCardBrand());
        dto.put("cardLast4", card.getCardLast4());
        dto.put("maskedNumber", card.getMaskedNumber());
        dto.put("expiryMonth", card.getExpiryMonth());
        dto.put("expiryYear", card.getExpiryYear());
        dto.put("formattedExpiry", card.getFormattedExpiry());
        dto.put("cardHolderName", card.getCardHolderName());
        dto.put("isDefault", Boolean.TRUE.equals(card.getIsDefault()));
        dto.put("consentGiven", Boolean.TRUE.equals(card.getConsentGiven()));
        dto.put("createdAt", card.getCreatedAt() != null ? card.getCreatedAt().toString() : "");
        return dto;
    }

    /**
     * Initiates a PayHere Preapproval session to tokenize a Visa/Mastercard on PayHere's hosted page.
     * Requires explicit customer consent and configured PayHere tokenization credentials.
     */
    public Map<String, Object> initiatePayHereAddCard(User user, boolean consentGiven, String clientIp) {
        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException("You must be signed in to save a payment method.");
        }
        if (!consentGiven) {
            throw new IllegalArgumentException("Explicit customer consent is required before saving a payment method.");
        }
        if (!payHereService.isTokenizationAvailable()) {
            throw new IllegalStateException(
                    "PayHere card tokenization is currently disabled or awaiting merchant credentials. "
                            + "LUNVA never collects raw card numbers or CVVs directly.");
        }

        String preapprovalRef = "LNV-CARD-" + user.getId() + "-" + randomCode(8);
        SavedPaymentMethod pending = new SavedPaymentMethod();
        pending.setUser(user);
        pending.setProvider("PAYHERE");
        pending.setPreapprovalOrderRef(preapprovalRef);
        pending.setCardBrand("CARD");
        pending.setCardLast4("0000");
        pending.setCardHolderName(user.getFullName().toUpperCase(Locale.ROOT));
        pending.setConsentGiven(true);
        pending.setConsentTimestamp(LocalDateTime.now());
        pending.setConsentIp(clientIp != null && clientIp.length() > 64 ? clientIp.substring(0, 64) : clientIp);
        pending.setStatus("PENDING");
        pending.setIsDefault(false);
        pending.setCreatedAt(LocalDateTime.now());
        savedCardRepository.save(pending);

        Map<String, String> params = payHereService.buildPreapprovalFormPayload(user, preapprovalRef);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("preapprovalRef", preapprovalRef);
        result.put("preapproveUrl", payHereService.getPreapproveEndpointUrl());
        result.put("sandbox", payHereService.isSandbox());
        result.put("params", params);
        return result;
    }

    /**
     * Processes PayHere server-to-server Preapproval IPN webhook.
     * Verifies MD5 signature, merchant_id, and status_code before saving masked card metadata + provider token.
     */
    public Map<String, Object> handlePayHerePreapprovalNotify(Map<String, String> params) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (!payHereService.hasCredentials()) {
            result.put("accepted", false);
            result.put("message", "PayHere gateway is not configured.");
            return result;
        }

        String incomingMerchant = params.getOrDefault("merchant_id", "").trim();
        String orderId = params.getOrDefault("order_id", "").trim();
        String payhereAmount = params.getOrDefault("payhere_amount", "").trim();
        String payhereCurrency = params.getOrDefault("payhere_currency", "").trim();
        String statusCode = params.getOrDefault("status_code", "").trim();
        String md5sig = params.getOrDefault("md5sig", "").trim();
        String customerToken = params.getOrDefault("customer_token", "").trim();
        String method = params.getOrDefault("method", "").trim().toUpperCase(Locale.ROOT);
        String cardNo = params.getOrDefault("card_no", "").trim();
        String cardExpiry = params.getOrDefault("card_expiry", "").trim();
        String cardHolder = params.getOrDefault("card_holder_name", "").trim();

        boolean sigValid = payHereService.verifyNotificationSignature(
                incomingMerchant, orderId, payhereAmount, payhereCurrency, statusCode, md5sig);
        if (!sigValid) {
            result.put("accepted", false);
            result.put("message", "Invalid PayHere preapproval signature.");
            return result;
        }

        Optional<SavedPaymentMethod> opt = savedCardRepository.findByPreapprovalOrderRef(orderId);
        if (opt.isEmpty()) {
            result.put("accepted", false);
            result.put("message", "Preapproval reference not found: " + orderId);
            return result;
        }

        SavedPaymentMethod card = opt.get();
        if ("ACTIVE".equalsIgnoreCase(card.getStatus())) {
            result.put("accepted", true);
            result.put("duplicate", true);
            return result;
        }

        if (!"2".equals(statusCode) || customerToken.isEmpty()) {
            card.setStatus("REVOKED");
            card.setRevokedAt(LocalDateTime.now());
            savedCardRepository.save(card);
            result.put("accepted", true);
            result.put("saved", false);
            result.put("message", "Preapproval did not succeed (status_code=" + statusCode + ").");
            return result;
        }

        // Only support Visa & Mastercard
        String normalizedBrand = method.contains("MASTER") ? "MASTERCARD" : (method.contains("VISA") ? "VISA" : null);
        if (normalizedBrand == null) {
            card.setStatus("REVOKED");
            card.setRevokedAt(LocalDateTime.now());
            savedCardRepository.save(card);
            result.put("accepted", false);
            result.put("message", "Only Visa and Mastercard are supported for saved cards.");
            return result;
        }

        // Extract strictly last 4 digits (never store full PAN)
        String digits = cardNo.replaceAll("\\D", "");
        String last4 = digits.length() >= 4 ? digits.substring(digits.length() - 4) : "0000";

        String expMonth = null;
        String expYear = null;
        if (cardExpiry.matches("^\\d{2}/\\d{2,4}$")) {
            String[] parts = cardExpiry.split("/");
            expMonth = parts[0];
            expYear = parts[1].length() == 2 ? ("20" + parts[1]) : parts[1];
        }

        List<SavedPaymentMethod> existingActive = savedCardRepository
                .findByUserIdAndStatusOrderByIsDefaultDescCreatedAtDesc(card.getUser().getId(), "ACTIVE");

        card.setProviderToken(customerToken);
        card.setCardBrand(normalizedBrand);
        card.setCardLast4(last4);
        card.setExpiryMonth(expMonth);
        card.setExpiryYear(expYear);
        if (!cardHolder.isBlank()) {
            card.setCardHolderName(cardHolder.toUpperCase(Locale.ROOT));
        }
        card.setStatus("ACTIVE");
        card.setIsDefault(existingActive.isEmpty());
        savedCardRepository.save(card);

        result.put("accepted", true);
        result.put("saved", true);
        result.put("cardId", card.getId());
        return result;
    }

    public Map<String, Object> setDefaultCard(Long userId, Long cardId) {
        SavedPaymentMethod target = savedCardRepository.findByIdAndUserId(cardId, userId)
                .filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus()))
                .orElseThrow(() -> new IllegalArgumentException("Saved payment method not found."));

        List<SavedPaymentMethod> all = savedCardRepository
                .findByUserIdAndStatusOrderByIsDefaultDescCreatedAtDesc(userId, "ACTIVE");
        for (SavedPaymentMethod c : all) {
            boolean isTarget = c.getId().equals(target.getId());
            if (!Boolean.valueOf(isTarget).equals(c.getIsDefault())) {
                c.setIsDefault(isTarget);
                savedCardRepository.save(c);
            }
        }
        return toSafeDto(target);
    }

    /**
     * Revokes the provider token locally and removes the saved card from active customer selection.
     * Strictly verifies authenticated card ownership.
     */
    public void removeCard(Long userId, Long cardId) {
        SavedPaymentMethod target = savedCardRepository.findByIdAndUserId(cardId, userId)
                .filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus()))
                .orElseThrow(() -> new IllegalArgumentException("Saved payment method not found."));

        boolean wasDefault = Boolean.TRUE.equals(target.getIsDefault());
        target.setStatus("REVOKED");
        target.setProviderToken(null); // Clear provider token on revocation
        target.setIsDefault(false);
        target.setRevokedAt(LocalDateTime.now());
        savedCardRepository.save(target);

        if (wasDefault) {
            List<SavedPaymentMethod> remaining = savedCardRepository
                    .findByUserIdAndStatusOrderByIsDefaultDescCreatedAtDesc(userId, "ACTIVE");
            if (!remaining.isEmpty()) {
                SavedPaymentMethod next = remaining.get(0);
                next.setIsDefault(true);
                savedCardRepository.save(next);
            }
        }
    }
}
