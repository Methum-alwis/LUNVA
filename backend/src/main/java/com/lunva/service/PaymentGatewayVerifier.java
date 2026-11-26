package com.lunva.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Verifies card-payment confirmations returned by the payment gateway.
 *
 * A confirmation reference must have the form {@code <gatewayTransactionId>:<hmacHex>} where
 * {@code hmacHex = HMAC-SHA256(gatewaySecret, gatewayTransactionId + "|" + amount(2dp))}.
 * Only the gateway (which shares {@code lunva.payment.gateway-secret}) can produce a valid signature,
 * so a browser can no longer mark an order as paid by sending a made-up token.
 * When no secret is configured, card payments are always refused (never simulated).
 */
@Service
public class PaymentGatewayVerifier {

    @Value("${lunva.payment.gateway-secret:}")
    private String gatewaySecret;

    public boolean isConfigured() {
        return gatewaySecret != null && !gatewaySecret.isBlank();
    }

    /** @return the verified gateway transaction id, or null if the reference is missing/forged. */
    public String verify(String reference, double amount) {
        if (!isConfigured() || reference == null) return null;
        int sep = reference.lastIndexOf(':');
        if (sep <= 0 || sep == reference.length() - 1) return null;
        String txnId = reference.substring(0, sep).trim();
        String providedSig = reference.substring(sep + 1).trim().toLowerCase(Locale.ROOT);
        String expected = sign(txnId + "|" + String.format(Locale.ROOT, "%.2f", amount));
        boolean ok = MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                providedSig.getBytes(StandardCharsets.UTF_8));
        return ok ? txnId : null;
    }

    private String sign(String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(gatewaySecret.trim().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to verify payment signature", e);
        }
    }
}
