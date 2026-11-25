package com.lunva.repository;

import com.lunva.entity.StockAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StockAuditLogRepository extends JpaRepository<StockAuditLog, Long> {
    List<StockAuditLog> findTop100ByOrderByCreatedAtDesc();
    List<StockAuditLog> findByEventIdOrderByCreatedAtDesc(Long eventId);
    List<StockAuditLog> findByReferenceCodeOrderByCreatedAtDesc(String referenceCode);
}
