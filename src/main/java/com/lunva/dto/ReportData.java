package com.lunva.dto;

import java.util.List;
import java.util.Map;

public class ReportData {
    private Long totalUsers;
    private Long totalEvents;
    private Long totalPayments;
    private Long totalOrders;
    private Long verifiedPaymentsCount;
    private Double totalRevenue;
    private Double pendingRevenue;
    private Double averageTransaction;
    private Integer inStockPercentage;
    private Integer imageVerifiedPercentage;
    private Long lowStockCount;
    private Long needsImageCount;
    private Map<String, Long> categoryBreakdown;
    private List<PaymentTrendData> paymentTrends;

    public ReportData() {}

    public ReportData(Long totalUsers, Long totalEvents, Long totalPayments, 
                     Double totalRevenue, Double averageTransaction, 
                     List<PaymentTrendData> paymentTrends) {
        this.totalUsers = totalUsers;
        this.totalEvents = totalEvents;
        this.totalPayments = totalPayments;
        this.totalRevenue = totalRevenue;
        this.averageTransaction = averageTransaction;
        this.paymentTrends = paymentTrends;
    }

    public Long getTotalOrders() { return totalOrders; }
    public void setTotalOrders(Long totalOrders) { this.totalOrders = totalOrders; }

    public Long getVerifiedPaymentsCount() { return verifiedPaymentsCount; }
    public void setVerifiedPaymentsCount(Long verifiedPaymentsCount) { this.verifiedPaymentsCount = verifiedPaymentsCount; }

    public Double getPendingRevenue() { return pendingRevenue; }
    public void setPendingRevenue(Double pendingRevenue) { this.pendingRevenue = pendingRevenue; }

    public Integer getInStockPercentage() { return inStockPercentage; }
    public void setInStockPercentage(Integer inStockPercentage) { this.inStockPercentage = inStockPercentage; }

    public Integer getImageVerifiedPercentage() { return imageVerifiedPercentage; }
    public void setImageVerifiedPercentage(Integer imageVerifiedPercentage) { this.imageVerifiedPercentage = imageVerifiedPercentage; }

    public Long getLowStockCount() { return lowStockCount; }
    public void setLowStockCount(Long lowStockCount) { this.lowStockCount = lowStockCount; }

    public Long getNeedsImageCount() { return needsImageCount; }
    public void setNeedsImageCount(Long needsImageCount) { this.needsImageCount = needsImageCount; }

    public Map<String, Long> getCategoryBreakdown() { return categoryBreakdown; }
    public void setCategoryBreakdown(Map<String, Long> categoryBreakdown) { this.categoryBreakdown = categoryBreakdown; }

    // Getters and Setters
    public Long getTotalUsers() {
        return totalUsers;
    }

    public void setTotalUsers(Long totalUsers) {
        this.totalUsers = totalUsers;
    }

    public Long getTotalEvents() {
        return totalEvents;
    }

    public void setTotalEvents(Long totalEvents) {
        this.totalEvents = totalEvents;
    }

    public Long getTotalPayments() {
        return totalPayments;
    }

    public void setTotalPayments(Long totalPayments) {
        this.totalPayments = totalPayments;
    }

    public Double getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(Double totalRevenue) {
        this.totalRevenue = totalRevenue;
    }

    public Double getAverageTransaction() {
        return averageTransaction;
    }

    public void setAverageTransaction(Double averageTransaction) {
        this.averageTransaction = averageTransaction;
    }

    public List<PaymentTrendData> getPaymentTrends() {
        return paymentTrends;
    }

    public void setPaymentTrends(List<PaymentTrendData> paymentTrends) {
        this.paymentTrends = paymentTrends;
    }
}

