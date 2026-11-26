package com.lunva.dto;

import java.time.LocalDateTime;

public class PaymentTrendData {
    private LocalDateTime date;
    private Double amount;

    public PaymentTrendData() {}

    public PaymentTrendData(LocalDateTime date, Double amount) {
        this.date = date;
        this.amount = amount;
    }

    // Getters and Setters
    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    public Double getAmount() {
        return amount;
    }

    public void setAmount(Double amount) {
        this.amount = amount;
    }
}

