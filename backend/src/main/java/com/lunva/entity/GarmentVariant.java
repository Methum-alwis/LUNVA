package com.lunva.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

@Entity
@Table(name = "garment_variants")
public class GarmentVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "event_id", nullable = false)
    @JsonIgnore
    private Product event;

    @Column(nullable = false, length = 100)
    private String colorName; // e.g. "Emerald Green", "Noir Black", "Champagne Gold"

    @Column(nullable = false, length = 30)
    private String colorHex; // e.g. "#1B4D3E", "#111111", "#C8A879"

    @Column(length = 1000)
    private String frontImageUrl;

    @Column(length = 1000)
    private String backImageUrl;

    @Column(length = 1000)
    private String sideImageUrl;

    @Column
    private Double price;

    @Column
    private Integer stockUnits = 10;

    @Column(length = 100)
    private String threeSilhouette; // "maxi_pleated", "wrap_midi", "evening_gown", "belted_trench"

    @Column(length = 30)
    private String threeColorHex;

    @Column
    private Boolean isDefault = false;

    @Column
    private Boolean isAvailable = true;

    public GarmentVariant() {}

    public GarmentVariant(Product event, String colorName, String colorHex,
                          String frontImageUrl, String backImageUrl, String sideImageUrl,
                          Double price, Integer stockUnits,
                          String threeSilhouette, String threeColorHex,
                          Boolean isDefault, Boolean isAvailable) {
        this.event = event;
        this.colorName = colorName;
        this.colorHex = colorHex;
        this.frontImageUrl = frontImageUrl;
        this.backImageUrl = backImageUrl;
        this.sideImageUrl = sideImageUrl;
        this.price = price;
        this.stockUnits = stockUnits;
        this.threeSilhouette = threeSilhouette;
        this.threeColorHex = threeColorHex;
        this.isDefault = isDefault != null ? isDefault : false;
        this.isAvailable = isAvailable != null ? isAvailable : true;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Product getEvent() {
        return event;
    }

    public void setEvent(Product event) {
        this.event = event;
    }

    public String getColorName() {
        return colorName;
    }

    public void setColorName(String colorName) {
        this.colorName = colorName;
    }

    public String getColorHex() {
        return colorHex;
    }

    public void setColorHex(String colorHex) {
        this.colorHex = colorHex;
    }

    public String getFrontImageUrl() {
        return frontImageUrl;
    }

    public void setFrontImageUrl(String frontImageUrl) {
        this.frontImageUrl = frontImageUrl;
    }

    public String getBackImageUrl() {
        return backImageUrl;
    }

    public void setBackImageUrl(String backImageUrl) {
        this.backImageUrl = backImageUrl;
    }

    public String getSideImageUrl() {
        return sideImageUrl;
    }

    public void setSideImageUrl(String sideImageUrl) {
        this.sideImageUrl = sideImageUrl;
    }

    public Double getPrice() {
        return price;
    }

    public void setPrice(Double price) {
        this.price = price;
    }

    public Integer getStockUnits() {
        return stockUnits;
    }

    public void setStockUnits(Integer stockUnits) {
        this.stockUnits = stockUnits;
    }

    public String getThreeSilhouette() {
        return threeSilhouette;
    }

    public void setThreeSilhouette(String threeSilhouette) {
        this.threeSilhouette = threeSilhouette;
    }

    public String getThreeColorHex() {
        return threeColorHex;
    }

    public void setThreeColorHex(String threeColorHex) {
        this.threeColorHex = threeColorHex;
    }

    public Boolean getIsDefault() {
        return isDefault != null && isDefault;
    }

    public void setIsDefault(Boolean aDefault) {
        isDefault = aDefault;
    }

    public Boolean getIsAvailable() {
        return isAvailable == null || isAvailable;
    }

    public void setIsAvailable(Boolean available) {
        isAvailable = available;
    }

    public boolean hasMatchingImages() {
        return frontImageUrl != null && !frontImageUrl.trim().isEmpty();
    }

    public boolean hasThreeAsset() {
        return threeSilhouette != null && !threeSilhouette.trim().isEmpty();
    }
}
