package com.lunva.dto;

import java.time.LocalDateTime;

public class PaymentResponseDto {
    private Long paymentId;
    private String transactionId;
    private String paymentStatus;
    private Double amount;
    private LocalDateTime paymentDate;
    private String eventName;
    private Integer numberOfSeats;
    private String customerName;

    public PaymentResponseDto() {}

    public PaymentResponseDto(Long paymentId, String transactionId, String paymentStatus, Double amount,
                            LocalDateTime paymentDate, String eventName, Integer numberOfSeats, String customerName) {
        this.paymentId = paymentId;
        this.transactionId = transactionId;
        this.paymentStatus = paymentStatus;
        this.amount = amount;
        this.paymentDate = paymentDate;
        this.eventName = eventName;
        this.numberOfSeats = numberOfSeats;
        this.customerName = customerName;
    }

    // Getters and Setters
    public Long getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(Long paymentId) {
        this.paymentId = paymentId;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public Double getAmount() {
        return amount;
    }

    public void setAmount(Double amount) {
        this.amount = amount;
    }

    public LocalDateTime getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDateTime paymentDate) {
        this.paymentDate = paymentDate;
    }

    public String getEventName() {
        return eventName;
    }

    public void setEventName(String eventName) {
        this.eventName = eventName;
    }

    public Integer getNumberOfSeats() {
        return numberOfSeats;
    }

    public void setNumberOfSeats(Integer numberOfSeats) {
        this.numberOfSeats = numberOfSeats;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }
}

