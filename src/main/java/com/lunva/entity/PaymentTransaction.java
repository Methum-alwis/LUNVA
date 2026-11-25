package com.lunva.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Append-only audit trail of every payment lifecycle event across Online Checkout,
 * PayHere IPN callbacks, Bank Transfer slip uploads/verifications, Cashier POS sales,
 * cancellations, failures, and authorized refunds.
 *
 * Designed so raw card numbers, expiry dates, CVVs, and gateway secrets are never stored.
 */
@Entity
@Table(
    name = "payment_transactions",
    indexes = {
        @Index(name = "idx_ptx_payment_id", columnList = "payment_id"),
        @Index(name = "idx_ptx_order_ref", columnList = "order_reference"),
        @Index(name = "idx_ptx_idempotency", columnList = "idempotency_key"),
        @Index(name = "idx_ptx_gateway_txn", columnList = "gateway_transaction_id"),
        @Index(name = "idx_ptx_created_at", columnList = "created_at")
    }
)
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id")
    private Order booking;

    @Column(name = "order_reference", length = 64, nullable = false)
    private String orderReference;

    @Column(name = "channel", length = 20, nullable = false)
    private String channel = "ONLINE"; // ONLINE | POS

    @Column(name = "payment_method", length = 32, nullable = false)
    private String paymentMethod; // COD | PAYHERE_CARD | BANK_TRANSFER | POS_CASH | POS_CARD_TERMINAL

    @Column(name = "provider", length = 32, nullable = false)
    private String provider = "INTERNAL"; // INTERNAL | PAYHERE | BANK | POS_TERMINAL

    @Column(name = "event_type", length = 48, nullable = false)
    private String eventType; // INITIATED | PAYHERE_CALLBACK | BANK_RECEIPT_SUBMITTED | ADMIN_VERIFIED | POS_SETTLED | CANCELLED | FAILED | REFUNDED

    @Column(name = "previous_status", length = 32)
    private String previousStatus;

    @Column(name = "payment_status", length = 32, nullable = false)
    private String paymentStatus; // PENDING | PENDING_VERIFICATION | PAID | FAILED | CANCELLED | REFUNDED

    @Column(nullable = false)
    private Double amount = 0.0;

    @Column(length = 8, nullable = false)
    private String currency = "LKR";

    @Column(name = "gateway_transaction_id", length = 128)
    private String gatewayTransactionId;

    @Column(name = "external_reference", length = 160)
    private String externalReference;

    @Column(name = "receipt_file_url", length = 500)
    private String receiptFileUrl;

    @Column(name = "gateway_status_code", length = 32)
    private String gatewayStatusCode;

    @Column(name = "signature_verified")
    private Boolean signatureVerified;

    @Column(name = "idempotency_key", length = 140)
    private String idempotencyKey;

    @Column(name = "actor", length = 140)
    private String actor;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "notes", length = 600)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public PaymentTransaction() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Payment getPayment() { return payment; }
    public void setPayment(Payment payment) { this.payment = payment; }

    public Order getBooking() { return booking; }
    public void setBooking(Order booking) { this.booking = booking; }

    public String getOrderReference() { return orderReference; }
    public void setOrderReference(String orderReference) { this.orderReference = orderReference; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public String getPreviousStatus() { return previousStatus; }
    public void setPreviousStatus(String previousStatus) { this.previousStatus = previousStatus; }

    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }

    public Double getAmount() { return amount; }
    public void setAmount(Double amount) { this.amount = amount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getGatewayTransactionId() { return gatewayTransactionId; }
    public void setGatewayTransactionId(String gatewayTransactionId) { this.gatewayTransactionId = gatewayTransactionId; }

    public String getExternalReference() { return externalReference; }
    public void setExternalReference(String externalReference) { this.externalReference = externalReference; }

    public String getReceiptFileUrl() { return receiptFileUrl; }
    public void setReceiptFileUrl(String receiptFileUrl) { this.receiptFileUrl = receiptFileUrl; }

    public String getGatewayStatusCode() { return gatewayStatusCode; }
    public void setGatewayStatusCode(String gatewayStatusCode) { this.gatewayStatusCode = gatewayStatusCode; }

    public Boolean getSignatureVerified() { return signatureVerified; }
    public void setSignatureVerified(Boolean signatureVerified) { this.signatureVerified = signatureVerified; }

    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }

    public String getActor() { return actor; }
    public void setActor(String actor) { this.actor = actor; }

    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
