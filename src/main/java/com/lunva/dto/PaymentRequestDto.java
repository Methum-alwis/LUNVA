package com.lunva.dto;

public class PaymentRequestDto {
    private Long bookingId;
    private String paymentMethod;
    private String paymentReference;
    private String cardHolderName;

    public PaymentRequestDto() {}

    public PaymentRequestDto(Long bookingId, String paymentMethod, String paymentReference, String cardHolderName) {
        this.bookingId = bookingId;
        this.paymentMethod = paymentMethod;
        this.paymentReference = paymentReference;
        this.cardHolderName = cardHolderName;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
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
}
