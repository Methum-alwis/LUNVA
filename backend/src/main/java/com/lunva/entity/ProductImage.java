package com.lunva.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "product_images",
    indexes = {
        @Index(name = "idx_product_images_event", columnList = "product_id"),
        @Index(name = "idx_product_images_variant", columnList = "variant_id"),
        @Index(name = "idx_product_images_norm_url", columnList = "normalized_url"),
        @Index(name = "idx_product_images_file_hash", columnList = "file_hash")
    }
)
public class ProductImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    @JsonIgnore
    private Product event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variant_id")
    @JsonIgnore
    private GarmentVariant variant;

    @Column(name = "view_type", nullable = false, length = 30)
    private String viewType = "FRONT"; // FRONT, BACK, DETAIL, SIDE, LIFESTYLE

    @Column(name = "image_url", nullable = false, length = 1000)
    private String imageUrl;

    @Column(name = "normalized_url", nullable = false, length = 500)
    private String normalizedUrl;

    @Column(name = "file_hash", length = 64)
    private String fileHash;

    @Column(name = "alt_text", length = 255)
    private String altText;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder = 0;

    @Column(name = "is_primary", nullable = false)
    private Boolean isPrimary = false;

    @Column(name = "verified", nullable = false)
    private Boolean verified = true;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    public ProductImage() {}

    public ProductImage(Product event, GarmentVariant variant, String viewType,
                        String imageUrl, String normalizedUrl, String altText,
                        Integer displayOrder, Boolean isPrimary, Boolean verified) {
        this.event = event;
        this.variant = variant;
        this.viewType = viewType != null ? viewType.toUpperCase() : "FRONT";
        this.imageUrl = imageUrl;
        this.normalizedUrl = normalizedUrl;
        this.altText = altText;
        this.displayOrder = displayOrder != null ? displayOrder : 0;
        this.isPrimary = Boolean.TRUE.equals(isPrimary);
        this.verified = verified == null || verified;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Product getEvent() { return event; }
    public void setEvent(Product event) { this.event = event; }

    public GarmentVariant getVariant() { return variant; }
    public void setVariant(GarmentVariant variant) { this.variant = variant; }

    public String getViewType() { return viewType; }
    public void setViewType(String viewType) { this.viewType = viewType != null ? viewType.toUpperCase() : "FRONT"; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getNormalizedUrl() { return normalizedUrl; }
    public void setNormalizedUrl(String normalizedUrl) { this.normalizedUrl = normalizedUrl; }

    public String getFileHash() { return fileHash; }
    public void setFileHash(String fileHash) { this.fileHash = fileHash; }

    public String getAltText() { return altText; }
    public void setAltText(String altText) { this.altText = altText; }

    public Integer getDisplayOrder() { return displayOrder != null ? displayOrder : 0; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder != null ? displayOrder : 0; }

    public Boolean getIsPrimary() { return Boolean.TRUE.equals(isPrimary); }
    public void setIsPrimary(Boolean primary) { isPrimary = Boolean.TRUE.equals(primary); }

    public Boolean getVerified() { return verified == null || verified; }
    public void setVerified(Boolean verified) { this.verified = verified == null || verified; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
