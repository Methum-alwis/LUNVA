package com.lunva.repository;

import com.lunva.entity.ReturnExchangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReturnExchangeRequestRepository extends JpaRepository<ReturnExchangeRequest, Long> {
    List<ReturnExchangeRequest> findByBookingIdOrderByCreatedAtDesc(Long bookingId);
    List<ReturnExchangeRequest> findByTrackingNumber(String trackingNumber);
    List<ReturnExchangeRequest> findAllByOrderByCreatedAtDesc();
}
