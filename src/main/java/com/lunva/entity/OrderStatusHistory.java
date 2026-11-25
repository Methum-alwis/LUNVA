package com.lunva.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "order_status_history")
public class OrderStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long bookingId;

    @Column(nullable = false, length = 50)
    private String status; // Pending, Confirmed, Processing, Packed, Shipped, Out for Delivery, Delivered, Failed Delivery, Returned, Cancelled

    @Column(length = 150)
    private String statusTitle;

    @Column(length = 500)
    private String statusDescription;

    @Column(length = 150)
    private String location; // e.g. "LUNVA Colombo Atelier", "Central Logistics Hub, Peliyagoda", "Out for Delivery"

    @Column(nullable = false)
    private LocalDateTime timestamp;

    @Column(length = 100)
    private String updatedBy = "System";

    public OrderStatusHistory() {
        this.timestamp = LocalDateTime.now();
    }

    public OrderStatusHistory(Long bookingId, String status, String statusTitle, String statusDescription, String location, String updatedBy) {
        this.bookingId = bookingId;
        this.status = status;
        this.statusTitle = statusTitle;
        this.statusDescription = statusDescription;
        this.location = location;
        this.updatedBy = updatedBy != null ? updatedBy : "System";
        this.timestamp = LocalDateTime.now();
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getStatusTitle() {
        return statusTitle;
    }

    public void setStatusTitle(String statusTitle) {
        this.statusTitle = statusTitle;
    }

    public String getStatusDescription() {
        return statusDescription;
    }

    public void setStatusDescription(String statusDescription) {
        this.statusDescription = statusDescription;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }
}
