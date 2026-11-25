package com.lunva.repository;

import com.lunva.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    List<PaymentTransaction> findByPaymentIdOrderByCreatedAtDescIdDesc(Long paymentId);

    List<PaymentTransaction> findByOrderReferenceIgnoreCaseOrderByCreatedAtDescIdDesc(String orderReference);

    List<PaymentTransaction> findByBookingIdOrderByCreatedAtDescIdDesc(Long bookingId);

    Optional<PaymentTransaction> findFirstByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    boolean existsByGatewayTransactionIdAndPaymentStatus(String gatewayTransactionId, String paymentStatus);

    boolean existsByExternalReferenceIgnoreCaseAndProviderIgnoreCase(String externalReference, String provider);

    List<PaymentTransaction> findTop100ByOrderByCreatedAtDescIdDesc();
}
