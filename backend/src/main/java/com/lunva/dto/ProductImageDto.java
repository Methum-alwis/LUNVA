package com.lunva.dto;

import com.lunva.entity.ProductImage;

public class ProductImageDto {

    private Long id;
    private Long productId;
    private Long variantId;
    private String colorName;
    private String colorHex;
    private String viewType;
    private String imageUrl;
    private String altText;
    private Integer displayOrder;
    private Boolean isPrimary;
    private Boolean verified;

    public ProductImageDto() {}

    public static ProductImageDto fromEntity(ProductImage entity) {
        if (entity == null) return null;
        ProductImageDto dto = new ProductImageDto();
        dto.setId(entity.getId());
        if (entity.getEvent() != null) {
            dto.setProductId(entity.getEvent().getId());
        }
        if (entity.getVariant() != null) {
            dto.setVariantId(entity.getVariant().getId());
            dto.setColorName(entity.getVariant().getColorName());
            dto.setColorHex(entity.getVariant().getColorHex());
        }
        dto.setViewType(entity.getViewType());
        dto.setImageUrl(entity.getImageUrl());
        dto.setAltText(entity.getAltText());
        dto.setDisplayOrder(entity.getDisplayOrder());
        dto.setIsPrimary(entity.getIsPrimary());
        dto.setVerified(entity.getVerified());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public Long getVariantId() { return variantId; }
    public void setVariantId(Long variantId) { this.variantId = variantId; }

    public String getColorName() { return colorName; }
    public void setColorName(String colorName) { this.colorName = colorName; }

    public String getColorHex() { return colorHex; }
    public void setColorHex(String colorHex) { this.colorHex = colorHex; }

    public String getViewType() { return viewType; }
    public void setViewType(String viewType) { this.viewType = viewType; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getAltText() { return altText; }
    public void setAltText(String altText) { this.altText = altText; }

    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }

    public Boolean getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Boolean primary) { isPrimary = primary; }

    public Boolean getVerified() { return verified; }
    public void setVerified(Boolean verified) { this.verified = verified; }
}
