package com.lunva.service;

import com.lunva.entity.Product;
import com.lunva.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class ProductService {
    
    @Autowired
    private ProductRepository eventRepository;

    @Autowired
    private com.lunva.repository.OrderRepository bookingRepository;

    @Autowired
    private com.lunva.repository.PaymentRepository paymentRepository;

    @Autowired
    private ProductImageService productImageService;

    @Autowired
    private com.lunva.repository.ProductImageRepository productImageRepository;

    @Autowired
    private com.lunva.repository.GarmentVariantRepository garmentVariantRepository;
    
    public List<Product> getAllEvents() {
        return eventRepository.findAll();
    }
    
    public List<Product> getUpcomingEvents() {
        return eventRepository.findUpcomingEvents(LocalDate.now());
    }
    
    public Optional<Product> getEventById(Long id) {
        return eventRepository.findById(id);
    }

    /** Prevents duplicate product names across the catalog (case-insensitive). */
    public void assertUniqueProductName(Long productId, String rawName) {
        if (rawName == null || rawName.trim().isEmpty()) {
            throw new IllegalArgumentException("Product name is required.");
        }
        String trimmed = rawName.trim();
        Optional<Product> existing = eventRepository.findFirstByEventNameIgnoreCase(trimmed);
        if (existing.isPresent() && (productId == null || !existing.get().getId().equals(productId))) {
            throw new IllegalArgumentException(
                    "Duplicate product blocked: '" + trimmed + "' already exists as Product #" + existing.get().getId()
                            + ". Every LUNVA piece must have a unique name.");
        }
    }

    private String resolveCanonicalCategory(String rawCategory) {
        String normalized = CategoryService.normalizeCategoryName(rawCategory);
        if (normalized == null || !CategoryService.isCanonicalCategory(normalized)) {
            throw new IllegalArgumentException(
                    "Invalid category '" + rawCategory + "'. Assign one of the 10 canonical departments: "
                            + String.join(", ", CategoryService.CANONICAL_CATEGORIES) + ".");
        }
        return normalized;
    }
    
    public Product saveEvent(Product event) {
        assertUniqueProductName(event.getId(), event.getEventName());
        event.setEventName(event.getEventName().trim());
        event.setName(event.getEventName());
        event.setEventType(resolveCanonicalCategory(event.getEventType()));

        if (event.getAvailableSizes() == null || event.getAvailableSizes().isBlank()) {
            event.setAvailableSizes("XS,S,M,L,XL");
        }
        if (event.getPublicationStatus() == null || event.getPublicationStatus().isBlank()) {
            event.setPublicationStatus("PUBLISHED");
        }

        String img = event.getImageUrl() != null ? event.getImageUrl().trim() : "";
        if (img.isEmpty() || ProductImageService.isPlaceholderUrl(img)) {
            event.setImageUrl(null);
            event.setImageStatus("IMAGE_REQUIRED");
            event.setPublicationStatus("DRAFT");
            if (event.getImageAuditNote() == null || event.getImageAuditNote().isBlank()) {
                event.setImageAuditNote("Image Required — product kept unpublished until verified garment photography is uploaded.");
            }
        } else {
            productImageService.assertNoCrossProductDuplicate(event.getId(), img);
            event.setImageUrl(img);
            event.setImageStatus("VERIFIED");
        }
        Product saved = eventRepository.save(event);
        if (saved.getImageUrl() != null && !saved.getImageUrl().isBlank()
                && productImageRepository.findByEventIdOrdered(saved.getId()).isEmpty()) {
            productImageService.addProductImage(saved.getId(), null, "FRONT", saved.getImageUrl(), saved.getEventName() + " — Front View", true);
        }
        return saved;
    }

    @Transactional
    public Product updateEvent(Long id, Product updatedEvent) {
        Optional<Product> eventOpt = eventRepository.findById(id);
        if (eventOpt.isPresent()) {
            Product existing = eventOpt.get();
            if (updatedEvent.getEventName() != null && !updatedEvent.getEventName().trim().isEmpty()) {
                assertUniqueProductName(id, updatedEvent.getEventName());
                existing.setEventName(updatedEvent.getEventName().trim());
                existing.setName(updatedEvent.getEventName().trim());
            }
            if (updatedEvent.getEventType() != null && !updatedEvent.getEventType().trim().isEmpty()) {
                existing.setEventType(resolveCanonicalCategory(updatedEvent.getEventType()));
            }
            if (updatedEvent.getPrice() != null) existing.setPrice(updatedEvent.getPrice());
            if (updatedEvent.getMaxCapacity() != null) existing.setMaxCapacity(updatedEvent.getMaxCapacity());
            if (updatedEvent.getAvailableSizes() != null && !updatedEvent.getAvailableSizes().isBlank()) {
                existing.setAvailableSizes(updatedEvent.getAvailableSizes().trim());
            }
            if (updatedEvent.getAvailableColors() != null) {
                existing.setAvailableColors(updatedEvent.getAvailableColors().trim());
            }
            if (updatedEvent.getPublicationStatus() != null && !updatedEvent.getPublicationStatus().isBlank()) {
                String requestedStatus = updatedEvent.getPublicationStatus().trim().toUpperCase();
                if ("PUBLISHED".equals(requestedStatus) || "DRAFT".equals(requestedStatus)) {
                    existing.setPublicationStatus(requestedStatus);
                }
            }
            if (updatedEvent.getImageUrl() != null) {
                String trimmed = updatedEvent.getImageUrl().trim();
                if (trimmed.isEmpty() || ProductImageService.isPlaceholderUrl(trimmed)) {
                    existing.setImageUrl(null);
                    existing.setSecondaryImageUrl(null);
                    existing.setImageStatus("IMAGE_REQUIRED");
                    existing.setPublicationStatus("DRAFT");
                    if (existing.getImageAuditNote() == null || existing.getImageAuditNote().isBlank()) {
                        existing.setImageAuditNote("Image Required — unpublished until verified garment photography is uploaded.");
                    }
                } else {
                    productImageService.assertNoCrossProductDuplicate(id, trimmed);
                    String prevNorm = ProductImageService.normalizeImageUrl(existing.getImageUrl());
                    String newNorm = ProductImageService.normalizeImageUrl(trimmed);
                    existing.setImageUrl(trimmed);
                    existing.setImageStatus("VERIFIED");
                    if (existing.isPublished()) {
                        existing.setImageAuditNote(null);
                    }
                    if (!newNorm.equals(prevNorm)) {
                        eventRepository.save(existing);
                        productImageService.addProductImage(id, null, "FRONT", trimmed, existing.getEventName() + " — Front View", true);
                    }
                }
            }
            if (existing.isNeedsImage()) {
                existing.setPublicationStatus("DRAFT");
            }
            if (updatedEvent.getDescription() != null) existing.setDescription(updatedEvent.getDescription());
            if (updatedEvent.getLocation() != null) existing.setLocation(updatedEvent.getLocation());
            if (updatedEvent.getSku() != null && !updatedEvent.getSku().equals("LNV-NEW")) existing.setSku(updatedEvent.getSku());
            if (updatedEvent.getBarcode() != null) existing.setBarcode(updatedEvent.getBarcode());
            if (updatedEvent.getGender() != null) existing.setGender(updatedEvent.getGender());
            if (updatedEvent.getLowStockThreshold() != null) existing.setLowStockThreshold(updatedEvent.getLowStockThreshold());
            if (updatedEvent.getFeatured() != null) existing.setFeatured(updatedEvent.getFeatured());
            return eventRepository.save(existing);
        }
        throw new IllegalArgumentException("Garment not found with ID: " + id);
    }

    /**
     * Verifies photography, LKR pricing, stock, and canonical department before publishing a Draft product as real purchasable stock.
     */
    @Transactional
    public Product publishProduct(Long id) {
        Product product = eventRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Garment not found with ID: " + id));
        if (product.isNeedsImage()) {
            throw new IllegalArgumentException("Cannot publish '" + product.getEventName() + "': marked Image Required — upload a verified garment photograph first.");
        }
        if (product.getPrice() == null || product.getPrice() <= 0) {
            throw new IllegalArgumentException("Cannot publish '" + product.getEventName() + "': set a valid positive LKR selling price first.");
        }
        if (product.getMaxCapacity() == null || product.getMaxCapacity() <= 0) {
            throw new IllegalArgumentException("Cannot publish '" + product.getEventName() + "': set available physical stock units first.");
        }
        product.setEventType(resolveCanonicalCategory(product.getEventType()));
        product.setPublicationStatus("PUBLISHED");
        product.setImageStatus("VERIFIED");
        product.setImageAuditNote(null);
        return eventRepository.save(product);
    }

    @Transactional
    public Product moveToDraft(Long id) {
        Product product = eventRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Garment not found with ID: " + id));
        product.setPublicationStatus("DRAFT");
        product.setImageAuditNote("Moved to Draft by Admin — hidden from live checkout until verified and republished.");
        return eventRepository.save(product);
    }

    @Transactional
    public Product toggleFeatured(Long id) {
        Product product = eventRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Garment not found with ID: " + id));
        product.setFeatured(!product.isFeatured());
        return eventRepository.save(product);
    }
    
    @Transactional
    public void deleteEvent(Long id) {
        Optional<Product> eventOpt = eventRepository.findById(id);
        if (eventOpt.isPresent()) {
            Product event = eventOpt.get();
            productImageRepository.deleteByEventId(id);
            List<com.lunva.entity.GarmentVariant> variants = garmentVariantRepository.findByEventIdOrderByIdAsc(id);
            if (!variants.isEmpty()) {
                garmentVariantRepository.deleteAll(variants);
            }
            List<com.lunva.entity.Order> bookings = bookingRepository.findByEvent(event);
            for (com.lunva.entity.Order booking : bookings) {
                paymentRepository.findByBooking(booking).ifPresent(paymentRepository::delete);
                bookingRepository.delete(booking);
            }
            eventRepository.delete(event);
        }
    }
    
    public List<Product> searchEventsByName(String name) {
        return eventRepository.findByNameContainingIgnoreCase(name);
    }
    
    public List<Product> searchEventsByLocation(String location) {
        return eventRepository.findByLocationContainingIgnoreCase(location);
    }
    
    @Transactional
    public void updateBookedSeats(Long eventId, Integer seatsToAdd) {
        if (!eventRepository.existsById(eventId)) {
            throw new IllegalArgumentException("Garment not found");
        }
        int qty = seatsToAdd != null ? seatsToAdd : 0;
        if (qty > 0) {
            // Single atomic UPDATE ... WHERE stock is sufficient (prevents overselling under concurrent checkouts)
            if (eventRepository.reserveStock(eventId, qty) == 0) {
                throw new IllegalArgumentException("Insufficient stock: this piece has just sold out in the requested quantity.");
            }
        } else if (qty < 0) {
            eventRepository.releaseStock(eventId, -qty);
        }
    }
    
    public boolean canBookSeats(Long eventId, Integer seatsToBook) {
        Optional<Product> eventOpt = eventRepository.findById(eventId);
        if (eventOpt.isPresent()) {
            Product event = eventOpt.get();
            return event.isPublished() && event.canBookSeats(seatsToBook);
        }
        return false;
    }
}
