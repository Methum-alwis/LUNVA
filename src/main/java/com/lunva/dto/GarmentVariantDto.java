package com.lunva.dto;

import com.lunva.entity.GarmentVariant;

public class GarmentVariantDto {

    private Long id;
    private Long eventId;
    private String eventName;
    private String colorName;
    private String colorHex;
    private String frontImageUrl;
    private String backImageUrl;
    private String sideImageUrl;
    private Double price;
    private Integer stockUnits;
    private String threeSilhouette;
    private String threeColorHex;
    private Boolean isDefault;
    private Boolean isAvailable;
    private boolean hasMatchingImages;
    private boolean hasThreeAsset;

    public GarmentVariantDto() {}

    public static GarmentVariantDto fromEntity(GarmentVariant v) {
        if (v == null) return null;
        GarmentVariantDto dto = new GarmentVariantDto();
        dto.setId(v.getId());
        if (v.getEvent() != null) {
            dto.setEventId(v.getEvent().getId());
            dto.setEventName(v.getEvent().getEventName());
        }
        dto.setColorName(v.getColorName());
        dto.setColorHex(v.getColorHex());
        dto.setFrontImageUrl(v.getFrontImageUrl());
        dto.setBackImageUrl(v.getBackImageUrl());
        dto.setSideImageUrl(v.getSideImageUrl());
        dto.setPrice(v.getPrice() != null ? v.getPrice() : (v.getEvent() != null ? v.getEvent().getPrice() : 0.0));
        dto.setStockUnits(v.getStockUnits() != null ? v.getStockUnits() : 0);
        dto.setThreeSilhouette(v.getThreeSilhouette());
        dto.setThreeColorHex(v.getThreeColorHex() != null ? v.getThreeColorHex() : v.getColorHex());
        dto.setIsDefault(v.getIsDefault());
        dto.setIsAvailable(v.getIsAvailable());
        dto.setHasMatchingImages(v.hasMatchingImages());
        dto.setHasThreeAsset(v.hasThreeAsset());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public String getEventName() {
        return eventName;
    }

    public void setEventName(String eventName) {
        this.eventName = eventName;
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

    public boolean isHasMatchingImages() {
        return hasMatchingImages;
    }

    public void setHasMatchingImages(boolean hasMatchingImages) {
        this.hasMatchingImages = hasMatchingImages;
    }

    public boolean isHasThreeAsset() {
        return hasThreeAsset;
    }

    public void setHasThreeAsset(boolean hasThreeAsset) {
        this.hasThreeAsset = hasThreeAsset;
    }
}
