package com.lunva.repository;

import com.lunva.entity.Order;
import com.lunva.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    
    List<Order> findByEvent(Product event);
    
    @Query("SELECT SUM(b.numberOfSeats) FROM CustomerOrder b WHERE b.event = :event AND b.status = 'CONFIRMED'")
    Integer getTotalBookedSeatsForEvent(@Param("event") Product event);
    
    List<Order> findByBookingNameContainingIgnoreCase(String bookingName);
    
    // Orders awaiting settlement: confirmed, no payment record yet, and not part of a multi-item checkout
    // (checkout orders carry a tracking number and are settled through their primary order's payment).
    @Query("SELECT b FROM CustomerOrder b JOIN FETCH b.event WHERE b.status = 'CONFIRMED' AND b.trackingNumber IS NULL " +
           "AND NOT EXISTS (SELECT p.id FROM Payment p WHERE p.booking = b) ORDER BY b.id DESC")
    List<Order> findPendingPayments();
    
    @Query("SELECT b FROM CustomerOrder b JOIN FETCH b.event WHERE b.id = :bookingId")
    Order findByIdWithEvent(@Param("bookingId") Long bookingId);

    @Query("SELECT b FROM CustomerOrder b LEFT JOIN FETCH b.event ORDER BY b.id DESC")
    List<Order> findAllWithEvent();

    @Query("SELECT b FROM CustomerOrder b LEFT JOIN FETCH b.event WHERE LOWER(b.customerEmail) = LOWER(:email) ORDER BY b.bookingDate DESC")
    List<Order> findByCustomerEmailWithEvent(@Param("email") String email);

    @Query("SELECT b FROM CustomerOrder b LEFT JOIN FETCH b.event WHERE b.shiftId = :shiftId ORDER BY b.bookingDate DESC, b.id DESC")
    List<Order> findByShiftIdWithEvent(@Param("shiftId") Long shiftId);

    @Query("SELECT b FROM CustomerOrder b LEFT JOIN FETCH b.event WHERE b.cashierId = :cashierId ORDER BY b.bookingDate DESC, b.id DESC")
    List<Order> findByCashierIdWithEvent(@Param("cashierId") Long cashierId);

    @Query("SELECT b FROM CustomerOrder b LEFT JOIN FETCH b.event WHERE UPPER(b.trackingNumber) = UPPER(:trackingNumber) ORDER BY b.id ASC")
    List<Order> findByTrackingNumberWithEvent(@Param("trackingNumber") String trackingNumber);
}
