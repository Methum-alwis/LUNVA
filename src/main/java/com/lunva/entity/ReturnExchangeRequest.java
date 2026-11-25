package com.lunva.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "return_exchange_requests")
public class ReturnExchangeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long bookingId;

    @Column(nullable = false, length = 80)
    private String trackingNumber;

    @Column(nullable = false, length = 150)
    private String customerEmail;

    @Column(nullable = false, length = 30)
    private String requestType = "RETURN"; // RETURN, EXCHANGE

    @Column(nullable = false, length = 150)
    private String reason; // Size too large/small, Defect, Color mismatch, Mind changed, Style preference

    @Column(length = 200)
    private String preferredItem; // e.g. "Size L in Noir Black" or "Refund to Bank Account"

    @Column(columnDefinition = "TEXT")
    private String comments;

    @Column(nullable = false, length = 30)
    private String status = "PENDING"; // PENDING, APPROVED, REJECTED, COMPLETED

    @Column(length = 500)
    private String adminNotes;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column
    private LocalDateTime updatedAt;

    public ReturnExchangeRequest() {
        this.createdAt = LocalDateTime.now();
        this.status = "PENDING";
    }

    public ReturnExchangeRequest(Long bookingId, String trackingNumber, String customerEmail, String requestType, String reason, String preferredItem, String comments) {
        this.bookingId = bookingId;
        this.trackingNumber = trackingNumber;
        this.customerEmail = customerEmail;
        this.requestType = requestType;
        this.reason = reason;
        this.preferredItem = preferredItem;
        this.comments = comments;
        this.status = "PENDING";
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public void setTrackingNumber(String trackingNumber) {
        this.trackingNumber = trackingNumber;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public String getRequestType() {
        return requestType;
    }

    public void setRequestType(String requestType) {
        this.requestType = requestType;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getPreferredItem() {
        return preferredItem;
    }

    public void setPreferredItem(String preferredItem) {
        this.preferredItem = preferredItem;
    }

    public String getComments() {
        return comments;
    }

    public void setComments(String comments) {
        this.comments = comments;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }

    public String getAdminNotes() {
        return adminNotes;
    }

    public void setAdminNotes(String adminNotes) {
        this.adminNotes = adminNotes;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
