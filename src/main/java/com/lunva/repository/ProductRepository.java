package com.lunva.repository;

import com.lunva.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    
    List<Product> findByEventDateAfterOrderByEventDateAsc(LocalDateTime currentDate);
    
    List<Product> findByEventTypeOrderByEventDateAsc(String eventType);

    List<Product> findByEventTypeContainingIgnoreCaseOrderByEventDateAsc(String eventType);
    
    List<Product> findByVenueOrderByEventDateAsc(String venue);
    
    @Query("SELECT e FROM Product e WHERE e.eventDate >= :currentDate AND e.currentBookings < e.maxCapacity ORDER BY e.eventDate ASC")
    List<Product> findAvailableEvents(@Param("currentDate") LocalDateTime currentDate);
    
    @Query("SELECT e FROM Product e WHERE e.eventName LIKE CONCAT('%', :searchTerm, '%') OR e.description LIKE CONCAT('%', :searchTerm, '%') ORDER BY e.eventDate ASC")
    List<Product> searchEvents(@Param("searchTerm") String searchTerm);
    
    @Query("SELECT e FROM Product e WHERE e.startDate >= :currentDate ORDER BY e.startDate ASC")
    List<Product> findUpcomingEvents(@Param("currentDate") LocalDate currentDate);
    
    List<Product> findByNameContainingIgnoreCase(String name);

    java.util.Optional<Product> findFirstByEventNameIgnoreCase(String eventName);

    java.util.Optional<Product> findFirstBySkuIgnoreCase(String sku);

    java.util.Optional<Product> findFirstByBarcodeIgnoreCase(String barcode);

    List<Product> findByLocationContainingIgnoreCase(String location);
    
    @Query("SELECT COUNT(e) FROM Product e")
    Long countAllEvents();

    /**
     * Atomically reserves stock in a single UPDATE so two concurrent checkouts can never oversell a garment.
     * Returns 1 when the reservation succeeded, 0 when there was not enough stock.
     */
    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Product e SET e.bookedSeats = COALESCE(e.bookedSeats, 0) + :qty " +
           "WHERE e.id = :id AND (e.maxCapacity IS NULL OR COALESCE(e.bookedSeats, 0) + :qty <= e.maxCapacity)")
    int reserveStock(@Param("id") Long id, @Param("qty") int qty);

    /** Atomically releases previously reserved stock (never drops below zero). */
    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Product e SET e.bookedSeats = CASE WHEN COALESCE(e.bookedSeats, 0) - :qty < 0 THEN 0 " +
           "ELSE COALESCE(e.bookedSeats, 0) - :qty END WHERE e.id = :id")
    int releaseStock(@Param("id") Long id, @Param("qty") int qty);
}
