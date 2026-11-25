package com.lunva.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Tokenized saved payment method record (stores masked metadata + provider token only).
 * Stores ONLY permitted masked card metadata (brand, last 4 digits, expiry, cardholder name)
 * and the provider-issued customer token (never serialized to browsers).
 * Raw card numbers (PAN) and CVV/CVC are NEVER collected, processed, or persisted.
 */
@Entity
@Table(
    name = "saved_payment_methods",
    indexes = {
        @Index(name = "idx_spm_user_status", columnList = "user_id, status"),
        @Index(name = "idx_spm_preapproval_ref", columnList = "preapproval_order_ref")
    }
)
public class SavedPaymentMethod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @JsonIgnore
    private User user;

    @Column(name = "provider", length = 32, nullable = false)
    private String provider = "PAYHERE";

    @JsonIgnore
    @Column(name = "provider_token", length = 255)
    private String providerToken;

    @Column(name = "preapproval_order_ref", length = 64, unique = true)
    private String preapprovalOrderRef;

    @Column(name = "card_brand", length = 24, nullable = false)
    private String cardBrand = "VISA"; // VISA | MASTERCARD

    @Column(name = "card_last4", length = 4, nullable = false)
    private String cardLast4 = "0000";

    @Column(name = "expiry_month", length = 2)
    private String expiryMonth;

    @Column(name = "expiry_year", length = 4)
    private String expiryYear;

    @Column(name = "card_holder_name", length = 120)
    private String cardHolderName;

    @Column(name = "is_default", nullable = false)
    private Boolean isDefault = false;

    @Column(name = "consent_given", nullable = false)
    private Boolean consentGiven = false;

    @Column(name = "consent_timestamp")
    private LocalDateTime consentTimestamp;

    @Column(name = "consent_ip", length = 64)
    private String consentIp;

    @Column(name = "status", length = 24, nullable = false)
    private String status = "ACTIVE"; // PENDING | ACTIVE | REVOKED

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    public SavedPaymentMethod() {}

    @Transient
    public String getMaskedNumber() {
        String last4 = (cardLast4 != null && cardLast4.matches("^\\d{4}$")) ? cardLast4 : "\u2022\u2022\u2022\u2022";
        return "\u2022\u2022\u2022\u2022 \u2022\u2022\u2022\u2022 \u2022\u2022\u2022\u2022 " + last4;
    }

    @Transient
    public String getFormattedExpiry() {
        if (expiryMonth == null || expiryMonth.isBlank() || expiryYear == null || expiryYear.isBlank()) {
            return "—";
        }
        String yr = expiryYear.length() == 4 ? expiryYear.substring(2) : expiryYear;
        return expiryMonth + "/" + yr;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getProviderToken() { return providerToken; }
    public void setProviderToken(String providerToken) { this.providerToken = providerToken; }

    public String getPreapprovalOrderRef() { return preapprovalOrderRef; }
    public void setPreapprovalOrderRef(String preapprovalOrderRef) { this.preapprovalOrderRef = preapprovalOrderRef; }

    public String getCardBrand() { return cardBrand; }
    public void setCardBrand(String cardBrand) { this.cardBrand = cardBrand; }

    public String getCardLast4() { return cardLast4; }
    public void setCardLast4(String cardLast4) { this.cardLast4 = cardLast4; }

    public String getExpiryMonth() { return expiryMonth; }
    public void setExpiryMonth(String expiryMonth) { this.expiryMonth = expiryMonth; }

    public String getExpiryYear() { return expiryYear; }
    public void setExpiryYear(String expiryYear) { this.expiryYear = expiryYear; }

    public String getCardHolderName() { return cardHolderName; }
    public void setCardHolderName(String cardHolderName) { this.cardHolderName = cardHolderName; }

    public Boolean getIsDefault() { return isDefault; }
    public void setIsDefault(Boolean isDefault) { this.isDefault = isDefault; }

    public Boolean getConsentGiven() { return consentGiven; }
    public void setConsentGiven(Boolean consentGiven) { this.consentGiven = consentGiven; }

    public LocalDateTime getConsentTimestamp() { return consentTimestamp; }
    public void setConsentTimestamp(LocalDateTime consentTimestamp) { this.consentTimestamp = consentTimestamp; }

    public String getConsentIp() { return consentIp; }
    public void setConsentIp(String consentIp) { this.consentIp = consentIp; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getRevokedAt() { return revokedAt; }
    public void setRevokedAt(LocalDateTime revokedAt) { this.revokedAt = revokedAt; }
}
