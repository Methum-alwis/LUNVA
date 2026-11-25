package com.lunva.service;

import com.lunva.entity.Product;
import com.lunva.entity.GarmentVariant;
import com.lunva.entity.StockAuditLog;
import com.lunva.repository.ProductRepository;
import com.lunva.repository.GarmentVariantRepository;
import com.lunva.repository.StockAuditLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Unified Inventory Synchronization & Audit Service connecting the Online Store,
 * Admin Dashboard, and Cashier POS to the same MySQL stock pool.
 */
@Service
public class InventoryAuditService {

    @Autowired
    private ProductRepository eventRepository;

    @Autowired
    private GarmentVariantRepository garmentVariantRepository;

    @Autowired
    private StockAuditLogRepository stockAuditLogRepository;

    /**
     * Atomically deducts stock for an Online or POS sale and records an immutable audit log entry.
     */
    @Transactional
    public void deductStock(Product event, GarmentVariant variant, int qty,
                            String changeType, String channel, String referenceCode,
                            String performedBy, String notes) {
        if (event == null || qty <= 0) {
            throw new IllegalArgumentException("Invalid product or quantity for stock deduction.");
        }
        int before = event.getAvailableSeats() != null ? event.getAvailableSeats() : 0;

        // Single atomic UPDATE prevents overselling under concurrent Online & POS checkouts
        int updated = eventRepository.reserveStock(event.getId(), qty);
        if (updated == 0) {
            throw new IllegalArgumentException(
                    "Insufficient stock for '" + event.getEventName() + "'. Only " + before + " left in inventory.");
        }

        if (variant != null && variant.getStockUnits() != null) {
            if (variant.getStockUnits() < qty) {
                throw new IllegalArgumentException(
                        "Insufficient variant stock for '" + event.getEventName() + "' (" + variant.getColorName()
                                + "). Only " + variant.getStockUnits() + " left.");
            }
            variant.setStockUnits(Math.max(0, variant.getStockUnits() - qty));
            garmentVariantRepository.save(variant);
        }

        int after = Math.max(0, before - qty);
        stockAuditLogRepository.save(new StockAuditLog(
                event.getId(),
                event.getEventName(),
                event.getSku(),
                variant != null ? variant.getId() : null,
                variant != null ? variant.getColorName() : null,
                changeType,
                -qty,
                before,
                after,
                referenceCode,
                channel,
                performedBy,
                notes
        ));
    }

    /**
     * Atomically restores stock for a POS refund or Online cancellation and logs the audit trail.
     */
    @Transactional
    public void restoreStock(Product event, GarmentVariant variant, int qty,
                             String changeType, String channel, String referenceCode,
                             String performedBy, String notes) {
        if (event == null || qty <= 0) return;
        int before = event.getAvailableSeats() != null ? event.getAvailableSeats() : 0;

        eventRepository.releaseStock(event.getId(), qty);
        if (variant != null && variant.getStockUnits() != null) {
            variant.setStockUnits(variant.getStockUnits() + qty);
            garmentVariantRepository.save(variant);
        }

        int cap = event.getMaxCapacity() != null ? event.getMaxCapacity() : (before + qty);
        int after = Math.min(cap, before + qty);
        stockAuditLogRepository.save(new StockAuditLog(
                event.getId(),
                event.getEventName(),
                event.getSku(),
                variant != null ? variant.getId() : null,
                variant != null ? variant.getColorName() : null,
                changeType,
                qty,
                before,
                after,
                referenceCode,
                channel,
                performedBy,
                notes
        ));
    }

    /**
     * Admin stock adjustment (adds or adjusts total maxCapacity cleanly while tracking audit history).
     */
    @Transactional
    public Product adjustStock(Long eventId, int addUnits, Long variantId, String performedBy, String notes) {
        Product event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: #" + eventId));
        int before = event.getAvailableSeats() != null ? event.getAvailableSeats() : 0;
        int currentCap = event.getMaxCapacity() != null ? event.getMaxCapacity() : 0;
        int booked = event.getBookedSeats() != null ? event.getBookedSeats() : 0;
        int newCap = Math.max(booked, currentCap + addUnits);
        event.setMaxCapacity(newCap);
        Product saved = eventRepository.save(event);

        GarmentVariant variant = null;
        if (variantId != null) {
            variant = garmentVariantRepository.findById(variantId).orElse(null);
            if (variant != null && variant.getEvent() != null && eventId.equals(variant.getEvent().getId())) {
                int vBefore = variant.getStockUnits() != null ? variant.getStockUnits() : 0;
                variant.setStockUnits(Math.max(0, vBefore + addUnits));
                garmentVariantRepository.save(variant);
            }
        }

        int after = saved.getAvailableSeats() != null ? saved.getAvailableSeats() : 0;
        stockAuditLogRepository.save(new StockAuditLog(
                saved.getId(),
                saved.getEventName(),
                saved.getSku(),
                variant != null ? variant.getId() : null,
                variant != null ? variant.getColorName() : null,
                addUnits >= 0 ? "ADMIN_RESTOCK" : "ADMIN_ADJUST",
                after - before,
                before,
                after,
                "ADJ-" + System.currentTimeMillis(),
                "ADMIN",
                performedBy,
                notes != null && !notes.isBlank() ? notes.trim() : "Admin inventory stock adjustment"
        ));
        return saved;
    }

    public List<StockAuditLog> getRecentAuditLogs() {
        return stockAuditLogRepository.findTop100ByOrderByCreatedAtDesc();
    }

    public List<StockAuditLog> getAuditLogsForProduct(Long eventId) {
        return stockAuditLogRepository.findByEventIdOrderByCreatedAtDesc(eventId);
    }
}
