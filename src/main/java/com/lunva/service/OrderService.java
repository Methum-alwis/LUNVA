package com.lunva.service;

import com.lunva.entity.Order;
import com.lunva.entity.Product;
import com.lunva.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class OrderService {
    
    @Autowired
    private OrderRepository bookingRepository;
    
    @Autowired
    private ProductService eventService;

    @Autowired(required = false)
    private InventoryAuditService inventoryAuditService;
    
    public List<Order> getAllBookings() {
        return bookingRepository.findAll();
    }
    
    public Optional<Order> getBookingById(Long id) {
        return bookingRepository.findById(id);
    }
    
    public List<Order> getBookingsByEvent(Product event) {
        return bookingRepository.findByEvent(event);
    }
    
    @Transactional
    public Order createBooking(String bookingName, Integer numberOfSeats, Long eventId) {
        Optional<Product> eventOpt = eventService.getEventById(eventId);
        if (eventOpt.isEmpty()) {
            throw new IllegalArgumentException("Product not found");
        }
        
        Product event = eventOpt.get();
        
        // Check if seats are available
        if (!eventService.canBookSeats(eventId, numberOfSeats)) {
            throw new IllegalArgumentException("Not enough seats available");
        }
        
        // Create booking
        Order booking = new Order(bookingName, numberOfSeats, event);
        Order savedBooking = bookingRepository.save(booking);
        
        // Update event's booked seats
        eventService.updateBookedSeats(eventId, numberOfSeats);
        
        return savedBooking;
    }
    
    public Order updateBooking(Long bookingId, String bookingName, Integer numberOfSeats) {
        Optional<Order> bookingOpt = bookingRepository.findById(bookingId);
        if (bookingOpt.isEmpty()) {
            throw new IllegalArgumentException("Order not found");
        }
        
        Order booking = bookingOpt.get();
        Product event = booking.getEvent();
        
        // Calculate seat difference
        Integer seatDifference = numberOfSeats - booking.getNumberOfSeats();
        
        // Check if new seat count is valid
        if (seatDifference > 0 && !eventService.canBookSeats(event.getId(), seatDifference)) {
            throw new IllegalArgumentException("Not enough seats available for the update");
        }
        
        // Update booking
        booking.setBookingName(bookingName);
        booking.setNumberOfSeats(numberOfSeats);
        
        // Update event's booked seats
        if (seatDifference != 0) {
            eventService.updateBookedSeats(event.getId(), seatDifference);
        }
        
        return bookingRepository.save(booking);
    }
    
    public void cancelBooking(Long bookingId) {
        Optional<Order> bookingOpt = bookingRepository.findById(bookingId);
        if (bookingOpt.isPresent()) {
            Order booking = bookingOpt.get();
            String status = booking.getStatus() != null ? booking.getStatus().toUpperCase() : "";
            if ("CANCELLED".equals(status)) {
                return; // already cancelled: never release the same stock twice
            }
            if ("PAID".equals(status) || "DELIVERED".equals(status) || "REFUNDED".equals(status)) {
                throw new IllegalArgumentException("Paid or delivered orders cannot be cancelled online. Please contact the LUNVA concierge.");
            }
            Product event = booking.getEvent();
            
            // Release reserved stock cleanly and record audit log
            if (inventoryAuditService != null) {
                inventoryAuditService.restoreStock(
                        event, null, booking.getNumberOfSeats() != null ? booking.getNumberOfSeats() : 1,
                        "ONLINE_CANCEL", booking.getOrderChannel(),
                        booking.getTrackingNumber() != null ? booking.getTrackingNumber() : ("ORD-" + booking.getId()),
                        booking.getCustomerEmail() != null ? booking.getCustomerEmail() : "Customer",
                        "Online order cancelled — stock released"
                );
            } else {
                eventService.updateBookedSeats(event.getId(), -booking.getNumberOfSeats());
            }
            
            // Update booking status
            booking.setStatus("CANCELLED");
            bookingRepository.save(booking);
        }
    }
    
    public List<Order> searchBookingsByName(String name) {
        return bookingRepository.findByBookingNameContainingIgnoreCase(name);
    }

    public List<Order> getAllBookingsWithEvent() {
        return bookingRepository.findAllWithEvent();
    }

    public List<Order> getBookingsByCustomerEmail(String email) {
        if (email == null || email.trim().isEmpty()) return List.of();
        return bookingRepository.findByCustomerEmailWithEvent(email.trim());
    }

    @Transactional
    public Order updateDeliveryStatus(Long bookingId, String status, String trackingNumber) {
        Optional<Order> opt = bookingRepository.findById(bookingId);
        if (opt.isPresent()) {
            Order b = opt.get();
            if (status != null && !status.trim().isEmpty()) {
                b.setDeliveryStatus(status);
            }
            if (trackingNumber != null && !trackingNumber.trim().isEmpty()) {
                b.setTrackingNumber(trackingNumber);
            }
            return bookingRepository.save(b);
        }
        throw new IllegalArgumentException("Order/Order not found");
    }

    @Transactional
    public Order saveBooking(Order booking) {
        return bookingRepository.save(booking);
    }
}

