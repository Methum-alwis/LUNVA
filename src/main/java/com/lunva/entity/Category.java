package com.lunva.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "categories")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String slug;

    @Column
    private String description;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(name = "display_order")
    private Integer displayOrder;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "parent_name")
    private String parentName;

    @Column(name = "gender", length = 20)
    private String gender; // WOMEN | MEN | UNISEX

    public Category() {}

    public Category(String name, String slug, String description, String imageUrl, Integer displayOrder, Boolean isActive, String parentName) {
        this.name = name;
        this.slug = slug;
        this.description = description;
        this.imageUrl = imageUrl;
        this.displayOrder = displayOrder;
        this.isActive = isActive;
        this.parentName = parentName;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public Integer getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(Integer displayOrder) {
        this.displayOrder = displayOrder;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public String getParentName() {
        return parentName;
    }

    public void setParentName(String parentName) {
        this.parentName = parentName;
    }

    public String getGender() {
        if (gender != null && !gender.isBlank()) return gender.trim().toUpperCase();
        String n = name != null ? name.toLowerCase() : "";
        String p = parentName != null ? parentName.toLowerCase() : "";
        String s = slug != null ? slug.toLowerCase() : "";
        if (n.contains("mens") || n.equals("men") || p.contains("mens") || s.startsWith("mens-")) return "MEN";
        if (n.contains("basic") || n.contains("accessor") || p.contains("basic") || p.contains("accessor")) return "UNISEX";
        return "WOMEN";
    }

    public void setGender(String gender) {
        this.gender = (gender != null && !gender.isBlank()) ? gender.trim().toUpperCase() : null;
    }
}
