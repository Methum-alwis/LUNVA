package com.lunva.controller;

import com.lunva.dto.GarmentVariantDto;
import com.lunva.dto.ProductImageDto;
import com.lunva.entity.Product;
import com.lunva.entity.User;
import com.lunva.service.ProductService;
import com.lunva.service.GarmentVariantService;
import com.lunva.service.ProductImageService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@RestController
@RequestMapping("/api")
public class ProductImageController {

    @Autowired
    private ProductImageService productImageService;

    @Autowired
    private ProductService eventService;

    @Autowired
    private GarmentVariantService variantService;

    private boolean isAdmin(HttpSession session) {
        if (session == null) return false;
        Object obj = session.getAttribute("user");
        if (obj instanceof User u) {
            return "ROLE_ADMIN".equalsIgnoreCase(u.getRole()) || "ADMIN".equalsIgnoreCase(u.getRole());
        }
        return false;
    }

    /**
     * Public API: Returns verified ordered gallery images (front, back, detail, variant-linked) for a product.
     */
    @GetMapping("/products/{productId}/images")
    public ResponseEntity<?> getPublicProductImages(@PathVariable Long productId) {
        Optional<Product> opt = eventService.getEventById(productId);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Product product = opt.get();
        List<ProductImageDto> images = productImageService.getImagesForProduct(productId);
        List<GarmentVariantDto> variants = variantService.getVariantDtosForEvent(productId);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("productId", product.getId());
        resp.put("productName", product.getEventName());
        resp.put("category", product.getEventType());
        resp.put("imageStatus", product.getImageStatus());
        resp.put("needsImage", product.isNeedsImage());
        resp.put("displayImageUrl", product.getDisplayImageUrl());
        resp.put("images", images);
        resp.put("variants", variants);
        return ResponseEntity.ok(resp);
    }

    /**
     * Admin API: Full Product Image Validation Report (Missing, Duplicates, Broken URLs, Category Mismatches, Variant Gaps)
     */
    @GetMapping("/admin/product-images/validation-report")
    public ResponseEntity<?> getValidationReport(
            @RequestParam(required = false, defaultValue = "false") boolean checkLive,
            HttpSession session) {
        if (!isAdmin(session)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Admin privileges required."));
        }
        return ResponseEntity.ok(productImageService.generateValidationReport(checkLive));
    }

    /**
     * Admin API: Inspect a single product's complete image gallery & colour variants
     */
    @GetMapping("/admin/product-images/{productId}")
    public ResponseEntity<?> getAdminProductImages(@PathVariable Long productId, HttpSession session) {
        if (!isAdmin(session)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Admin privileges required."));
        }
        Optional<Product> opt = eventService.getEventById(productId);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Product e = opt.get();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("product", Map.of(
                "id", e.getId(),
                "name", e.getEventName(),
                "category", e.getEventType() != null ? e.getEventType() : "",
                "price", e.getPrice() != null ? e.getPrice() : 0.0,
                "imageUrl", e.getImageUrl() != null ? e.getImageUrl() : "",
                "displayImageUrl", e.getDisplayImageUrl(),
                "imageStatus", e.getImageStatus(),
                "needsImage", e.isNeedsImage(),
                "imageAuditNote", e.getImageAuditNote() != null ? e.getImageAuditNote() : ""
        ));
        payload.put("images", productImageService.getImagesForProduct(productId));
        payload.put("variants", variantService.getVariantDtosForEvent(productId));
        return ResponseEntity.ok(payload);
    }

    /**
     * Admin API: Upload a new local product image (stored under ./uploads/products/product-{id}/)
     */
    @PostMapping("/admin/product-images/{productId}/upload")
    public ResponseEntity<?> uploadProductImage(
            @PathVariable Long productId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Long variantId,
            @RequestParam(required = false, defaultValue = "FRONT") String viewType,
            @RequestParam(required = false) String altText,
            @RequestParam(required = false, defaultValue = "false") boolean isPrimary,
            HttpSession session) {
        if (!isAdmin(session)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Admin privileges required."));
        }
        try {
            ProductImageDto saved = productImageService.uploadProductImage(productId, file, variantId, viewType, altText, isPrimary);
            return ResponseEntity.ok(Map.of("success", true, "image", saved));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("success", false, "error", "Failed to upload product image: " + ex.getMessage()));
        }
    }

    /**
     * Admin API: Add verified image URL to product gallery (enforces cross-product duplicate guard)
     */
    @PostMapping("/admin/product-images/{productId}")
    public ResponseEntity<?> addProductImageUrl(
            @PathVariable Long productId,
            @RequestBody Map<String, Object> body,
            HttpSession session) {
        if (!isAdmin(session)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Admin privileges required."));
        }
        try {
            String imageUrl = body.get("imageUrl") != null ? String.valueOf(body.get("imageUrl")).trim() : "";
            Long variantId = parseLong(body.get("variantId"));
            String viewType = body.get("viewType") != null ? String.valueOf(body.get("viewType")) : "FRONT";
            String altText = body.get("altText") != null ? String.valueOf(body.get("altText")) : null;
            Boolean isPrimary = Boolean.TRUE.equals(body.get("isPrimary")) || "true".equalsIgnoreCase(String.valueOf(body.get("isPrimary")));

            ProductImageDto saved = productImageService.addProductImage(productId, variantId, viewType, imageUrl, altText, isPrimary);
            return ResponseEntity.ok(Map.of("success", true, "image", saved));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", ex.getMessage()));
        }
    }

    /**
     * Admin API: Replace / edit an existing product image (URL, viewType, variant, primary flag)
     */
    @PutMapping("/admin/product-images/{imageId}")
    public ResponseEntity<?> updateProductImage(
            @PathVariable Long imageId,
            @RequestBody Map<String, Object> body,
            HttpSession session) {
        if (!isAdmin(session)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Admin privileges required."));
        }
        try {
            String imageUrl = body.get("imageUrl") != null ? String.valueOf(body.get("imageUrl")).trim() : null;
            boolean clearVariant = body.containsKey("variantId") && (body.get("variantId") == null || String.valueOf(body.get("variantId")).isBlank());
            Long variantId = parseLong(body.get("variantId"));
            String viewType = body.get("viewType") != null ? String.valueOf(body.get("viewType")) : null;
            String altText = body.get("altText") != null ? String.valueOf(body.get("altText")) : null;
            Boolean isPrimary = body.containsKey("isPrimary")
                    ? (Boolean.TRUE.equals(body.get("isPrimary")) || "true".equalsIgnoreCase(String.valueOf(body.get("isPrimary"))))
                    : null;

            ProductImageDto updated = productImageService.updateProductImage(imageId, imageUrl, variantId, clearVariant, viewType, altText, isPrimary);
            return ResponseEntity.ok(Map.of("success", true, "image", updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", ex.getMessage()));
        }
    }

    /**
     * Admin API: Reorder images in a product gallery
     */
    @PostMapping("/admin/product-images/{productId}/reorder")
    public ResponseEntity<?> reorderImages(
            @PathVariable Long productId,
            @RequestBody Map<String, Object> body,
            HttpSession session) {
        if (!isAdmin(session)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Admin privileges required."));
        }
        List<Long> ids = new ArrayList<>();
        Object raw = body.get("imageIds");
        if (raw instanceof List<?> list) {
            for (Object o : list) {
                Long id = parseLong(o);
                if (id != null) ids.add(id);
            }
        }
        List<ProductImageDto> reordered = productImageService.reorderProductImages(productId, ids);
        return ResponseEntity.ok(Map.of("success", true, "images", reordered));
    }

    /**
     * Admin API: Explicitly mark a product as needing verified photography
     */
    @PatchMapping("/admin/product-images/{productId}/mark-needs-image")
    public ResponseEntity<?> markNeedsImage(
            @PathVariable Long productId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpSession session) {
        if (!isAdmin(session)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Admin privileges required."));
        }
        try {
            String note = (body != null && body.get("auditNote") != null) ? String.valueOf(body.get("auditNote")) : null;
            Product updated = productImageService.markProductNeedsImage(productId, note);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "productId", updated.getId(),
                    "imageStatus", updated.getImageStatus(),
                    "needsImage", updated.isNeedsImage()
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", ex.getMessage()));
        }
    }

    /**
     * Admin API: Delete a single gallery image
     */
    @DeleteMapping("/admin/product-images/{imageId}")
    public ResponseEntity<?> deleteImage(@PathVariable Long imageId, HttpSession session) {
        if (!isAdmin(session)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Admin privileges required."));
        }
        try {
            productImageService.deleteProductImage(imageId);
            return ResponseEntity.ok(Map.of("success", true));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", ex.getMessage()));
        }
    }

    private Long parseLong(Object val) {
        if (val == null) return null;
        String s = String.valueOf(val).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
