package com.lunva.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "stock_audit_logs")
public class StockAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "event_name", nullable = false, length = 200)
    private String eventName;

    @Column(name = "sku", length = 60)
    private String sku;

    @Column(name = "variant_id")
    private Long variantId;

    @Column(name = "variant_color", length = 100)
    private String variantColor;

    @Column(name = "change_type", nullable = false, length = 40)
    private String changeType; // ONLINE_SALE | POS_SALE | POS_REFUND | ONLINE_CANCEL | ADMIN_RESTOCK | ADMIN_ADJUST

    @Column(name = "quantity_delta", nullable = false)
    private Integer quantityDelta;

    @Column(name = "stock_before")
    private Integer stockBefore;

    @Column(name = "stock_after")
    private Integer stockAfter;

    @Column(name = "reference_code", length = 100)
    private String referenceCode;

    @Column(name = "channel", nullable = false, length = 20)
    private String channel; // ONLINE | POS | ADMIN

    @Column(name = "performed_by", length = 120)
    private String performedBy;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public StockAuditLog() {
        this.createdAt = LocalDateTime.now();
    }

    public StockAuditLog(Long eventId, String eventName, String sku, Long variantId, String variantColor,
                         String changeType, Integer quantityDelta, Integer stockBefore, Integer stockAfter,
                         String referenceCode, String channel, String performedBy, String notes) {
        this();
        this.eventId = eventId;
        this.eventName = eventName;
        this.sku = sku;
        this.variantId = variantId;
        this.variantColor = variantColor;
        this.changeType = changeType;
        this.quantityDelta = quantityDelta;
        this.stockBefore = stockBefore;
        this.stockAfter = stockAfter;
        this.referenceCode = referenceCode;
        this.channel = channel;
        this.performedBy = performedBy;
        this.notes = notes;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }

    public String getEventName() { return eventName; }
    public void setEventName(String eventName) { this.eventName = eventName; }

    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }

    public Long getVariantId() { return variantId; }
    public void setVariantId(Long variantId) { this.variantId = variantId; }

    public String getVariantColor() { return variantColor; }
    public void setVariantColor(String variantColor) { this.variantColor = variantColor; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public Integer getQuantityDelta() { return quantityDelta; }
    public void setQuantityDelta(Integer quantityDelta) { this.quantityDelta = quantityDelta; }

    public Integer getStockBefore() { return stockBefore; }
    public void setStockBefore(Integer stockBefore) { this.stockBefore = stockBefore; }

    public Integer getStockAfter() { return stockAfter; }
    public void setStockAfter(Integer stockAfter) { this.stockAfter = stockAfter; }

    public String getReferenceCode() { return referenceCode; }
    public void setReferenceCode(String referenceCode) { this.referenceCode = referenceCode; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }

    public String getPerformedBy() { return performedBy; }
    public void setPerformedBy(String performedBy) { this.performedBy = performedBy; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
