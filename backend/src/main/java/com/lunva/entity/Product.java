package com.lunva.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity(name = "Product")
@Table(name = "events")
public class Product {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String eventName;
    
    @Column(nullable = false)
    private String name;
    
    @Column(nullable = false)
    private String venue;
    
    @Column(nullable = false)
    private String location;
    
    @Column(nullable = false)
    private LocalDateTime eventDate;
    
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;
    
    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;
    
    @Column(columnDefinition = "TEXT")
    private String description;
    
    @Column(nullable = false)
    private Double price;
    
    @Column
    private String imageUrl;

    @Column(name = "secondary_image_url")
    private String secondaryImageUrl;

    @Column(name = "image_status", length = 30)
    private String imageStatus = "VERIFIED"; // VERIFIED | IMAGE_REQUIRED | NEEDS_IMAGE | BROKEN

    @Column(name = "image_audit_note", length = 500)
    private String imageAuditNote;

    @Column(name = "publication_status", length = 30)
    private String publicationStatus = "PUBLISHED"; // PUBLISHED | DRAFT

    @Column(name = "available_sizes", length = 120)
    private String availableSizes = "XS,S,M,L,XL";

    @Column(name = "available_colors", length = 250)
    private String availableColors;

    @Column(name = "sku", length = 60)
    private String sku;

    @Column(name = "barcode", length = 80)
    private String barcode;

    @Column(name = "gender", length = 20)
    private String gender; // WOMEN | MEN | UNISEX

    @Column(name = "low_stock_threshold")
    private Integer lowStockThreshold = 5;

    @Column(name = "is_featured")
    private Boolean featured = false;
    
    @Column
    private Integer maxCapacity;
    
    @Column
    private Integer currentBookings = 0;
    
    @Column
    private String eventType;
    
    @Column
    private String organizer;
    
    @Column
    private String contactInfo;
    
    @Column(nullable = false)
    private Integer bookedSeats = 0;
    
    // Constructors
    public Product() {}
    
    public Product(String eventName, String name, String venue, String location, LocalDateTime eventDate, LocalDate startDate, LocalDate endDate, String description, 
                Double price, String imageUrl, Integer maxCapacity, String eventType, 
                String organizer, String contactInfo, Integer bookedSeats) {
        this.eventName = eventName;
        this.name = name;
        this.venue = venue;
        this.location = location;
        this.eventDate = eventDate;
        this.startDate = startDate;
        this.endDate = endDate;
        this.description = description;
        this.price = price;
        this.imageUrl = imageUrl;
        this.maxCapacity = maxCapacity;
        this.eventType = eventType;
        this.organizer = organizer;
        this.contactInfo = contactInfo;
        this.bookedSeats = bookedSeats;
    }
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getEventName() {
        return eventName;
    }
    
    public void setEventName(String eventName) {
        this.eventName = eventName;
    }
    
    public String getName() {
        return name;
    }
    
    public void setName(String name) {
        this.name = name;
    }
    
    public String getVenue() {
        return venue;
    }
    
    public void setVenue(String venue) {
        this.venue = venue;
    }
    
    public String getLocation() {
        return location;
    }
    
    public void setLocation(String location) {
        this.location = location;
    }
    
    public LocalDateTime getEventDate() {
        return eventDate;
    }
    
    public void setEventDate(LocalDateTime eventDate) {
        this.eventDate = eventDate;
    }
    
    public LocalDate getStartDate() {
        return startDate;
    }
    
    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }
    
    public LocalDate getEndDate() {
        return endDate;
    }
    
    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }
    
    public String getDescription() {
        return description;
    }
    
    public void setDescription(String description) {
        this.description = description;
    }
    
    public Double getPrice() {
        return price;
    }
    
    public void setPrice(Double price) {
        this.price = price;
    }
    
    public String getImageUrl() {
        return imageUrl;
    }
    
    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getSecondaryImageUrl() {
        return secondaryImageUrl;
    }

    public void setSecondaryImageUrl(String secondaryImageUrl) {
        this.secondaryImageUrl = secondaryImageUrl;
    }

    public String getImageStatus() {
        if (imageStatus != null && !imageStatus.isBlank()) {
            return imageStatus;
        }
        return (imageUrl == null || imageUrl.trim().isEmpty()) ? "IMAGE_REQUIRED" : "VERIFIED";
    }

    public void setImageStatus(String imageStatus) {
        this.imageStatus = imageStatus;
    }

    public String getImageAuditNote() {
        return imageAuditNote;
    }

    public void setImageAuditNote(String imageAuditNote) {
        this.imageAuditNote = imageAuditNote;
    }

    public String getPublicationStatus() {
        if (publicationStatus != null && !publicationStatus.isBlank()) {
            return publicationStatus.trim().toUpperCase();
        }
        return "PUBLISHED";
    }

    public void setPublicationStatus(String publicationStatus) {
        if (publicationStatus != null && !publicationStatus.isBlank()) {
            this.publicationStatus = publicationStatus.trim().toUpperCase();
        } else {
            this.publicationStatus = "PUBLISHED";
        }
    }

    public String getAvailableSizes() {
        return (availableSizes != null && !availableSizes.isBlank()) ? availableSizes.trim() : "XS,S,M,L,XL";
    }

    public void setAvailableSizes(String availableSizes) {
        this.availableSizes = (availableSizes != null && !availableSizes.isBlank()) ? availableSizes.trim() : "XS,S,M,L,XL";
    }

    public String getAvailableColors() {
        return availableColors;
    }

    public void setAvailableColors(String availableColors) {
        this.availableColors = availableColors;
    }

    public String getSku() {
        if (sku != null && !sku.isBlank()) return sku.trim();
        return id != null ? String.format("LNV-%04d", id) : "LNV-NEW";
    }

    public void setSku(String sku) {
        this.sku = (sku != null && !sku.isBlank()) ? sku.trim().toUpperCase() : null;
    }

    public String getBarcode() {
        if (barcode != null && !barcode.isBlank()) return barcode.trim();
        return id != null ? String.format("890100%06d", id) : null;
    }

    public void setBarcode(String barcode) {
        this.barcode = (barcode != null && !barcode.isBlank()) ? barcode.trim() : null;
    }

    public String getGender() {
        if (gender != null && !gender.isBlank()) return gender.trim().toUpperCase();
        String cat = eventType != null ? eventType.trim().toLowerCase() : "";
        if (cat.contains("mens") || cat.equals("men")) return "MEN";
        if (cat.contains("basic") || cat.contains("accessor")) return "UNISEX";
        return "WOMEN";
    }

    public void setGender(String gender) {
        if (gender != null && !gender.isBlank()) {
            this.gender = gender.trim().toUpperCase();
        }
    }

    public Integer getLowStockThreshold() {
        return lowStockThreshold != null ? lowStockThreshold : 5;
    }

    public void setLowStockThreshold(Integer lowStockThreshold) {
        this.lowStockThreshold = (lowStockThreshold != null && lowStockThreshold >= 0) ? lowStockThreshold : 5;
    }

    @Transient
    public boolean isLowStock() {
        int avail = getAvailableSeats() != null ? getAvailableSeats() : 0;
        return avail > 0 && avail <= getLowStockThreshold();
    }

    @Transient
    public boolean isDraft() {
        return "DRAFT".equalsIgnoreCase(getPublicationStatus());
    }

    @Transient
    public boolean isPublished() {
        return !isDraft();
    }

    @Transient
    public boolean isPurchasable() {
        return isPublished() && !isNeedsImage() && isAvailable();
    }

    @Transient
    public java.util.List<String> getSizeList() {
        String raw = getAvailableSizes();
        java.util.List<String> list = new java.util.ArrayList<>();
        for (String token : raw.split(",")) {
            String t = token.trim();
            if (!t.isEmpty() && !list.contains(t)) {
                list.add(t);
            }
        }
        return list.isEmpty() ? java.util.List.of("XS", "S", "M", "L", "XL") : list;
    }

    @Transient
    public boolean isNeedsImage() {
        return "IMAGE_REQUIRED".equalsIgnoreCase(imageStatus)
                || "NEEDS_IMAGE".equalsIgnoreCase(imageStatus)
                || "BROKEN".equalsIgnoreCase(imageStatus)
                || imageUrl == null
                || imageUrl.trim().isEmpty()
                || imageUrl.contains("dinee-image-pending.svg")
                || imageUrl.contains("lunva-image-required.svg");
    }

    @Transient
    public String getDisplayImageUrl() {
        if (isNeedsImage()) {
            return "/images/lunva-image-required.svg";
        }
        return imageUrl.trim();
    }
    
    public Integer getMaxCapacity() {
        return maxCapacity;
    }
    
    public void setMaxCapacity(Integer maxCapacity) {
        this.maxCapacity = maxCapacity;
    }
    
    public Integer getCurrentBookings() {
        return currentBookings;
    }
    
    public void setCurrentBookings(Integer currentBookings) {
        this.currentBookings = currentBookings;
    }
    
    public String getEventType() {
        return eventType;
    }
    
    public void setEventType(String eventType) {
        this.eventType = eventType;
    }
    
    public String getOrganizer() {
        return organizer;
    }
    
    public void setOrganizer(String organizer) {
        this.organizer = organizer;
    }
    
    public String getContactInfo() {
        return contactInfo;
    }
    
    public void setContactInfo(String contactInfo) {
        this.contactInfo = contactInfo;
    }
    
    public Integer getBookedSeats() {
        return bookedSeats;
    }
    
    public void setBookedSeats(Integer bookedSeats) {
        this.bookedSeats = bookedSeats;
    }
    
    public boolean isAvailable() {
        return maxCapacity == null || getAvailableSeats() > 0;
    }
    
    public Integer getAvailableSpots() {
        return getAvailableSeats();
    }
    
    // Helper methods
    public Integer getAvailableSeats() {
        int cap = maxCapacity != null ? maxCapacity : 0;
        int booked = bookedSeats != null ? bookedSeats : 0;
        int available = cap - booked;
        return available > 0 ? available : 0;
    }
    
    public boolean isFullyBooked() {
        if (maxCapacity == null) return false;
        int booked = bookedSeats != null ? bookedSeats : 0;
        return booked >= maxCapacity;
    }
    
    public boolean canBookSeats(Integer seatsToBook) {
        if (seatsToBook == null || seatsToBook <= 0) return false;
        if (maxCapacity == null) return true;
        int booked = bookedSeats != null ? bookedSeats : 0;
        return (booked + seatsToBook) <= maxCapacity;
    }

    public Boolean getFeatured() {
        return Boolean.TRUE.equals(featured);
    }

    public boolean isFeatured() {
        return Boolean.TRUE.equals(featured);
    }

    public void setFeatured(Boolean featured) {
        this.featured = Boolean.TRUE.equals(featured);
    }

    // Fashion e-commerce domain aliases (mapped cleanly to preserved columns)
    @Transient
    public String getProductName() { return getEventName(); }

    @Transient
    public String getCategory() { return getEventType(); }

    @Transient
    public Integer getAvailableStock() { return getAvailableSeats(); }
}
