package com.lunva.dto;

import java.time.LocalDateTime;

public class OrderSummaryDto {
    private Long bookingId;
    private String eventName;
    private String venue;
    private LocalDateTime eventDate;
    private Integer numberOfSeats;
    private Double totalPrice;
    private String customerName;
    private String customerEmail;
    private String status;
    private LocalDateTime bookingDate;

    public OrderSummaryDto() {}

    public OrderSummaryDto(Long bookingId, String eventName, String venue, LocalDateTime eventDate,
                           Integer numberOfSeats, Double totalPrice, String customerName, String customerEmail,
                           String status, LocalDateTime bookingDate) {
        this.bookingId = bookingId;
        this.eventName = eventName;
        this.venue = venue;
        this.eventDate = eventDate;
        this.numberOfSeats = numberOfSeats;
        this.totalPrice = totalPrice;
        this.customerName = customerName;
        this.customerEmail = customerEmail;
        this.status = status;
        this.bookingDate = bookingDate;
    }

    // Getters and Setters
    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public String getEventName() {
        return eventName;
    }

    public void setEventName(String eventName) {
        this.eventName = eventName;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public LocalDateTime getEventDate() {
        return eventDate;
    }

    public void setEventDate(LocalDateTime eventDate) {
        this.eventDate = eventDate;
    }

    public Integer getNumberOfSeats() {
        return numberOfSeats;
    }

    public void setNumberOfSeats(Integer numberOfSeats) {
        this.numberOfSeats = numberOfSeats;
    }

    public Double getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(Double totalPrice) {
        this.totalPrice = totalPrice;
    }

    public Double getTotalAmount() {
        return totalPrice;
    }

    public void setTotalAmount(Double totalAmount) {
        this.totalPrice = totalAmount;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getBookingDate() {
        return bookingDate;
    }

    public void setBookingDate(LocalDateTime bookingDate) {
        this.bookingDate = bookingDate;
    }
}

