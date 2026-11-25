package com.lunva.repository;

import com.lunva.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    
    @Query("SELECT p FROM Payment p WHERE p.paymentStatus IN ('SUCCESS', 'VERIFIED_PAID', 'PAID') ORDER BY p.paymentDate DESC")
    List<Payment> findSuccessfulPayments();

    @Query("SELECT p FROM Payment p WHERE p.paymentStatus IN ('PENDING', 'PENDING_VERIFICATION', 'PENDING_COD', 'PENDING_BANK_VERIFICATION') ORDER BY p.paymentDate DESC")
    List<Payment> findPendingPayments();

    @Query("SELECT p FROM Payment p WHERE p.paymentStatus IN ('FAILED', 'REJECTED', 'CANCELLED', 'REFUNDED') ORDER BY p.paymentDate DESC")
    List<Payment> findFailedPayments();
    
    @Query("SELECT p FROM Payment p JOIN FETCH p.booking b JOIN FETCH b.event WHERE p.id = :paymentId")
    Payment findByIdWithBookingAndEvent(@Param("paymentId") Long paymentId);

    @Query("SELECT p FROM Payment p LEFT JOIN FETCH p.booking b LEFT JOIN FETCH b.event ORDER BY p.id DESC")
    List<Payment> findAllWithBookingAndEvent();
    
    java.util.Optional<Payment> findByBooking(com.lunva.entity.Order booking);

    java.util.Optional<Payment> findFirstByIdempotencyKey(String idempotencyKey);

    java.util.Optional<Payment> findFirstByGatewayPaymentId(String gatewayPaymentId);

    java.util.Optional<Payment> findFirstByReceiptFileUrlEndingWith(String filename);

    boolean existsByExternalReferenceIgnoreCaseAndProviderIgnoreCase(String externalReference, String provider);

    @Query("SELECT p FROM Payment p LEFT JOIN FETCH p.booking b LEFT JOIN FETCH b.event WHERE LOWER(b.trackingNumber) = LOWER(:orderRef) ORDER BY p.id DESC")
    List<Payment> findByOrderReferenceWithBooking(@Param("orderRef") String orderRef);
    
    List<Payment> findByTransactionId(String transactionId);
    
    @Query("SELECT COUNT(p) FROM Payment p")
    Long countAllPayments();
    
    /**
     * Get total verified settled revenue (PAID, VERIFIED_PAID, or legacy SUCCESS)
     */
    @Query("SELECT SUM(p.amount) FROM Payment p WHERE p.paymentStatus IN ('SUCCESS', 'VERIFIED_PAID', 'PAID')")
    Double getTotalRevenue();

    /**
     * Get pending receivables awaiting COD doorstep collection, PayHere callback, or bank slip verification
     */
    @Query("SELECT SUM(p.amount) FROM Payment p WHERE p.paymentStatus IN ('PENDING', 'PENDING_VERIFICATION', 'PENDING_COD', 'PENDING_BANK_VERIFICATION')")
    Double getPendingReceivables();
    
    /**
     * Get average transaction amount from verified settled payments
     */
    @Query("SELECT AVG(p.amount) FROM Payment p WHERE p.paymentStatus IN ('SUCCESS', 'VERIFIED_PAID', 'PAID')")
    Double getAverageTransaction();
    
    /**
     * Get active (settled + pending) payments from a specific date for commercial sales trajectory
     */
    @Query("SELECT p FROM Payment p WHERE p.paymentStatus IN ('SUCCESS', 'VERIFIED_PAID', 'PAID', 'PENDING', 'PENDING_VERIFICATION', 'PENDING_COD', 'PENDING_BANK_VERIFICATION') AND p.paymentDate >= :fromDate ORDER BY p.paymentDate ASC")
    List<Payment> getSuccessfulPaymentsFromDate(@Param("fromDate") LocalDateTime fromDate);

    @Query("SELECT p FROM Payment p WHERE p.paymentStatus IN ('SUCCESS', 'VERIFIED_PAID', 'PAID', 'PENDING', 'PENDING_VERIFICATION', 'PENDING_COD', 'PENDING_BANK_VERIFICATION') ORDER BY p.paymentDate ASC")
    List<Payment> findAllCommercialPayments();
}
