package com.lunva.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "store_banners")
public class StoreBanner {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slot_key", nullable = false, unique = true, length = 60)
    private String slotKey; // HERO_PRIMARY | CAMPAIGN_MID | EDITORIAL_FEATURE

    @Column(name = "eyebrow", length = 150)
    private String eyebrow;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "subtitle", length = 500)
    private String subtitle;

    @Column(name = "cta_label", length = 80)
    private String ctaLabel;

    @Column(name = "cta_url", length = 255)
    private String ctaUrl;

    @Column(name = "image_url", length = 1000)
    private String imageUrl;

    @Column(name = "collection_category", length = 100)
    private String collectionCategory;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "display_order")
    private Integer displayOrder = 1;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public StoreBanner() {
        this.updatedAt = LocalDateTime.now();
    }

    public StoreBanner(String slotKey, String eyebrow, String title, String subtitle,
                       String ctaLabel, String ctaUrl, String imageUrl, String collectionCategory,
                       Boolean isActive, Integer displayOrder) {
        this();
        this.slotKey = slotKey;
        this.eyebrow = eyebrow;
        this.title = title;
        this.subtitle = subtitle;
        this.ctaLabel = ctaLabel;
        this.ctaUrl = ctaUrl;
        this.imageUrl = imageUrl;
        this.collectionCategory = collectionCategory;
        this.isActive = isActive != null ? isActive : true;
        this.displayOrder = displayOrder != null ? displayOrder : 1;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSlotKey() { return slotKey; }
    public void setSlotKey(String slotKey) { this.slotKey = slotKey; }

    public String getEyebrow() { return eyebrow; }
    public void setEyebrow(String eyebrow) { this.eyebrow = eyebrow; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }

    public String getCtaLabel() { return ctaLabel; }
    public void setCtaLabel(String ctaLabel) { this.ctaLabel = ctaLabel; }

    public String getCtaUrl() { return ctaUrl; }
    public void setCtaUrl(String ctaUrl) { this.ctaUrl = ctaUrl; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getCollectionCategory() { return collectionCategory; }
    public void setCollectionCategory(String collectionCategory) { this.collectionCategory = collectionCategory; }

    public Boolean getIsActive() { return isActive == null || isActive; }
    public void setIsActive(Boolean active) { isActive = active; }

    public Integer getDisplayOrder() { return displayOrder != null ? displayOrder : 1; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
