package com.lunva.dto;

import java.util.List;
import java.util.Map;

public class CheckoutResponseDto {
    private boolean success;
    private String message;
    private String orderReference;
    private Long primaryBookingId;
    private Long paymentId;
    private List<Long> bookingIds;
    private Double subtotal;
    private Double discountAmount;
    private Double deliveryFee;
    private Double grandTotal;
    private String paymentMethod;
    private String paymentStatus;
    private String deliveryStatus;
    private String trackingNumber;
    private boolean requiresRedirect;
    private String payhereCheckoutUrl;
    private Boolean payhereSandbox;
    private Map<String, String> payhereParams;

    public CheckoutResponseDto() {}

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getOrderReference() {
        return orderReference;
    }

    public void setOrderReference(String orderReference) {
        this.orderReference = orderReference;
    }

    public Long getPrimaryBookingId() {
        return primaryBookingId;
    }

    public void setPrimaryBookingId(Long primaryBookingId) {
        this.primaryBookingId = primaryBookingId;
    }

    public List<Long> getBookingIds() {
        return bookingIds;
    }

    public void setBookingIds(List<Long> bookingIds) {
        this.bookingIds = bookingIds;
    }

    public Double getGrandTotal() {
        return grandTotal;
    }

    public void setGrandTotal(Double grandTotal) {
        this.grandTotal = grandTotal;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getDeliveryStatus() {
        return deliveryStatus;
    }

    public void setDeliveryStatus(String deliveryStatus) {
        this.deliveryStatus = deliveryStatus;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public void setTrackingNumber(String trackingNumber) {
        this.trackingNumber = trackingNumber;
    }

    public Long getPaymentId() { return paymentId; }
    public void setPaymentId(Long paymentId) { this.paymentId = paymentId; }

    public Double getSubtotal() { return subtotal; }
    public void setSubtotal(Double subtotal) { this.subtotal = subtotal; }

    public Double getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(Double discountAmount) { this.discountAmount = discountAmount; }

    public Double getDeliveryFee() { return deliveryFee; }
    public void setDeliveryFee(Double deliveryFee) { this.deliveryFee = deliveryFee; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public boolean isRequiresRedirect() { return requiresRedirect; }
    public void setRequiresRedirect(boolean requiresRedirect) { this.requiresRedirect = requiresRedirect; }

    public String getPayhereCheckoutUrl() { return payhereCheckoutUrl; }
    public void setPayhereCheckoutUrl(String payhereCheckoutUrl) { this.payhereCheckoutUrl = payhereCheckoutUrl; }

    public Boolean getPayhereSandbox() { return payhereSandbox; }
    public void setPayhereSandbox(Boolean payhereSandbox) { this.payhereSandbox = payhereSandbox; }

    public Map<String, String> getPayhereParams() { return payhereParams; }
    public void setPayhereParams(Map<String, String> payhereParams) { this.payhereParams = payhereParams; }
}
