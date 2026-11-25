package com.lunva.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "payments")
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "payment_reference", length = 160)
    private String paymentReference;

    @Column(nullable = false)
    private String cardHolderName;

    @Column(nullable = false)
    private Double amount;
    
    @Column(nullable = false)
    private String paymentStatus;
    
    @Column(nullable = false)
    private LocalDateTime paymentDate;
    
    @Column(nullable = false)
    private String transactionId;
    
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false)
    private Order booking;

    @Column(name = "payment_method", length = 32)
    private String paymentMethod; // COD | PAYHERE_CARD | BANK_TRANSFER | POS_CASH | POS_CARD_TERMINAL

    @Column(name = "payment_channel", length = 20)
    private String paymentChannel = "ONLINE"; // ONLINE | POS

    @Column(name = "provider", length = 32)
    private String provider = "INTERNAL"; // INTERNAL | PAYHERE | BANK | POS_TERMINAL

    @Column(name = "currency", length = 8)
    private String currency = "LKR";

    @Column(name = "gateway_payment_id", length = 128)
    private String gatewayPaymentId;

    @Column(name = "external_reference", length = 160)
    private String externalReference;

    @Column(name = "receipt_file_url", length = 500)
    private String receiptFileUrl;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "verified_by", length = 140)
    private String verifiedBy;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "refunded_amount")
    private Double refundedAmount;

    @Column(name = "refund_reason", length = 500)
    private String refundReason;

    @Column(name = "refunded_by", length = 140)
    private String refundedBy;

    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    @Column(name = "idempotency_key", length = 140)
    private String idempotencyKey;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    // Constructors
    public Payment() {}
    
    public Payment(String paymentReference, String cardHolderName,
                  Double amount, String paymentStatus,
                  LocalDateTime paymentDate, String transactionId, Order booking) {
        this.paymentReference = paymentReference;
        this.cardHolderName = cardHolderName;
        this.amount = amount;
        this.paymentStatus = paymentStatus;
        this.paymentDate = paymentDate;
        this.transactionId = transactionId;
        this.booking = booking;
    }
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getPaymentReference() {
        return paymentReference;
    }
    
    public void setPaymentReference(String paymentReference) {
        this.paymentReference = paymentReference;
    }
    
    public String getCardHolderName() {
        return cardHolderName;
    }
    
    public void setCardHolderName(String cardHolderName) {
        this.cardHolderName = cardHolderName;
    }
    
    public Double getAmount() {
        return amount;
    }
    
    public void setAmount(Double amount) {
        this.amount = amount;
    }
    
    public String getPaymentStatus() {
        return paymentStatus;
    }
    
    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }
    
    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }
    
    public void setPaymentDate(LocalDateTime paymentDate) {
        this.paymentDate = paymentDate;
    }
    
    public String getTransactionId() {
        return transactionId;
    }
    
    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }
    
    public Order getBooking() {
        return booking;
    }
    
    public void setBooking(Order booking) {
        this.booking = booking;
    }

    public Long getBookingId() {
        return booking != null ? booking.getId() : null;
    }

    public String getPaymentMethod() {
        if (this.paymentMethod != null && !this.paymentMethod.isBlank()) {
            return this.paymentMethod;
        }
        if (booking != null && booking.getPaymentMethod() != null && !booking.getPaymentMethod().isBlank()) {
            return booking.getPaymentMethod();
        }
        return paymentReference != null ? paymentReference : "COD";
    }

    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getPaymentChannel() {
        if (this.paymentChannel != null && !this.paymentChannel.isBlank()) return this.paymentChannel;
        if (booking != null && booking.getOrderChannel() != null) return booking.getOrderChannel();
        return "ONLINE";
    }
    public void setPaymentChannel(String paymentChannel) { this.paymentChannel = paymentChannel; }

    public String getProvider() { return provider != null && !provider.isBlank() ? provider : "INTERNAL"; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getCurrency() { return currency != null && !currency.isBlank() ? currency : "LKR"; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getGatewayPaymentId() { return gatewayPaymentId; }
    public void setGatewayPaymentId(String gatewayPaymentId) { this.gatewayPaymentId = gatewayPaymentId; }

    public String getExternalReference() { return externalReference; }
    public void setExternalReference(String externalReference) { this.externalReference = externalReference; }

    public String getReceiptFileUrl() {
        if (receiptFileUrl != null && receiptFileUrl.startsWith("/uploads/receipts/")) {
            return "/api/payments/receipts/" + receiptFileUrl.substring("/uploads/receipts/".length());
        }
        return receiptFileUrl;
    }
    public void setReceiptFileUrl(String receiptFileUrl) { this.receiptFileUrl = receiptFileUrl; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }

    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }

    public Double getRefundedAmount() { return refundedAmount; }
    public void setRefundedAmount(Double refundedAmount) { this.refundedAmount = refundedAmount; }

    public String getRefundReason() { return refundReason; }
    public void setRefundReason(String refundReason) { this.refundReason = refundReason; }

    public String getRefundedBy() { return refundedBy; }
    public void setRefundedBy(String refundedBy) { this.refundedBy = refundedBy; }

    public LocalDateTime getRefundedAt() { return refundedAt; }
    public void setRefundedAt(LocalDateTime refundedAt) { this.refundedAt = refundedAt; }

    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    @Transient
    public String getNormalizedStatus() {
        return PaymentStatus.normalize(this.paymentStatus).name();
    }

    @Transient
    public boolean isPaid() {
        return PaymentStatus.isSettledPaid(this.paymentStatus);
    }

    @Transient
    public boolean isPendingVerification() {
        return PaymentStatus.normalize(this.paymentStatus) == PaymentStatus.PENDING_VERIFICATION;
    }
}

