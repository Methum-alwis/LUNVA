package com.lunva.service;

import com.lunva.dto.GarmentVariantDto;
import com.lunva.dto.ProductImageDto;
import com.lunva.entity.Product;
import com.lunva.entity.GarmentVariant;
import com.lunva.entity.ProductImage;
import com.lunva.repository.ProductRepository;
import com.lunva.repository.GarmentVariantRepository;
import com.lunva.repository.ProductImageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Transactional
public class ProductImageService {

    public static final String PENDING_PLACEHOLDER = "/images/lunva-image-required.svg";
    private static final Set<String> ALLOWED_IMAGE_EXT = Set.of(".jpg", ".jpeg", ".png", ".webp");
    private static final Set<String> ALLOWED_VIEWS = Set.of("FRONT", "BACK", "DETAIL", "SIDE", "LIFESTYLE");

    @Autowired
    private ProductImageRepository productImageRepository;

    @Autowired
    private ProductRepository eventRepository;

    @Autowired
    private GarmentVariantRepository variantRepository;

    public static boolean isPlaceholderUrl(String url) {
        if (url == null || url.isBlank()) return true;
        String lower = url.trim().toLowerCase();
        return lower.endsWith("lunva-image-required.svg") || lower.endsWith("dinee-image-pending.svg");
    }

    public static String computeSha256Hex(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder(64);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            return null;
        }
    }

    public String computeLocalFileSha256(String urlStr) {
        if (urlStr == null || urlStr.isBlank() || isPlaceholderUrl(urlStr)) return null;
        try {
            if (urlStr.startsWith("/uploads/")) {
                Path p = Paths.get(urlStr.substring(1)).toAbsolutePath().normalize();
                if (Files.exists(p) && Files.isRegularFile(p)) {
                    return computeSha256Hex(Files.readAllBytes(p));
                }
            } else if (urlStr.startsWith("/images/")) {
                Path p = Paths.get("src", "main", "resources", "static", urlStr.substring(1)).toAbsolutePath().normalize();
                if (Files.exists(p) && Files.isRegularFile(p)) {
                    return computeSha256Hex(Files.readAllBytes(p));
                }
                try (InputStream in = getClass().getResourceAsStream("/static" + urlStr)) {
                    if (in != null) return computeSha256Hex(in.readAllBytes());
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    public String computeRemoteUrlSha256(String urlStr) {
        if (urlStr == null || (!urlStr.startsWith("http://") && !urlStr.startsWith("https://"))) return null;
        HttpURLConnection conn = null;
        try {
            URL url = URI.create(urlStr).toURL();
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(6500);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "LUNVA-ImageAuditor/2.0");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 400) return null;
            try (InputStream in = conn.getInputStream()) {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] buf = new byte[8192];
                int n;
                int total = 0;
                while ((n = in.read(buf)) > 0 && total < 12 * 1024 * 1024) {
                    md.update(buf, 0, n);
                    total += n;
                }
                if (total == 0) return null;
                byte[] digest = md.digest();
                StringBuilder sb = new StringBuilder(64);
                for (byte b : digest) sb.append(String.format("%02x", b));
                return sb.toString();
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /**
     * Enforces cross-product content-hash (SHA-256) uniqueness so identical image bytes
     * cannot be uploaded or assigned to two different products even under different filenames or URLs.
     */
    @Transactional(readOnly = true)
    public void assertNoCrossProductHashDuplicate(Long productId, String fileHash) {
        if (fileHash == null || fileHash.isBlank()) return;
        long safeProductId = productId != null ? productId : -1L;
        List<ProductImage> dupes = productImageRepository.findCrossProductHashDuplicates(fileHash, safeProductId);
        if (!dupes.isEmpty()) {
            Product owner = dupes.get(0).getEvent();
            throw new IllegalArgumentException(
                    "Duplicate image file detected (matching SHA-256 hash): identical photograph is already assigned to Product #"
                            + owner.getId() + " (" + owner.getEventName()
                            + "). Each distinct product requires a unique photograph.");
        }
    }

    /**
     * Normalizes an image URL by stripping resize/crop query params & fragments
     * so duplicate detection catches the same photo across different resolutions.
     */
    public static String normalizeImageUrl(String rawUrl) {
        if (rawUrl == null) return "";
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) return "";
        int q = trimmed.indexOf('?');
        if (q >= 0) trimmed = trimmed.substring(0, q);
        int h = trimmed.indexOf('#');
        if (h >= 0) trimmed = trimmed.substring(0, h);
        if (trimmed.endsWith("/") && trimmed.length() > 1) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        try {
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                URI uri = URI.create(trimmed);
                String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase() : "https";
                String host = uri.getHost() != null ? uri.getHost().toLowerCase() : "";
                String path = uri.getPath() != null ? uri.getPath() : "";
                return scheme + "://" + host + path;
            }
        } catch (Exception ignored) {}
        return trimmed;
    }

    public static String sanitizeViewType(String raw) {
        if (raw == null || raw.isBlank()) return "FRONT";
        String upper = raw.trim().toUpperCase();
        return ALLOWED_VIEWS.contains(upper) ? upper : "FRONT";
    }

    /**
     * Enforces Requirement 12: Prevents assigning the same image to unrelated products,
     * while allowing multiple views/variants within the same product.
     */
    @Transactional(readOnly = true)
    public void assertNoCrossProductDuplicate(Long productId, String rawImageUrl) {
        if (rawImageUrl == null || rawImageUrl.trim().isEmpty()) return;
        String norm = normalizeImageUrl(rawImageUrl);
        if (norm.isEmpty() || isPlaceholderUrl(norm)) return;

        long safeProductId = productId != null ? productId : -1L;

        // 1. Check product_images table
        List<ProductImage> dupes = productImageRepository.findCrossProductDuplicates(norm, safeProductId);
        if (!dupes.isEmpty()) {
            Product owner = dupes.get(0).getEvent();
            throw new IllegalArgumentException(
                    "Duplicate image blocked: this photograph is already assigned to Product #"
                            + owner.getId() + " (" + owner.getEventName()
                            + "). Each distinct product must have its own unique image.");
        }

        // 2. Check events table directly
        for (Product other : eventRepository.findAll()) {
            if (other.getId() == null || other.getId().equals(safeProductId)) continue;
            if (norm.equals(normalizeImageUrl(other.getImageUrl()))) {
                throw new IllegalArgumentException(
                        "Duplicate image blocked: this photograph is already the primary image for Product #"
                                + other.getId() + " (" + other.getEventName() + ").");
            }
        }

        // 3. Check garment_variants table across other products
        for (GarmentVariant gv : variantRepository.findAll()) {
            if (gv.getEvent() == null || gv.getEvent().getId() == null || gv.getEvent().getId().equals(safeProductId)) {
                continue;
            }
            if (norm.equals(normalizeImageUrl(gv.getFrontImageUrl()))
                    || norm.equals(normalizeImageUrl(gv.getBackImageUrl()))
                    || norm.equals(normalizeImageUrl(gv.getSideImageUrl()))) {
                throw new IllegalArgumentException(
                        "Duplicate image blocked: this photograph is already used on a colour variant of Product #"
                                + gv.getEvent().getId() + " (" + gv.getEvent().getEventName() + ").");
            }
        }
    }

    @Transactional(readOnly = true)
    public List<ProductImageDto> getImagesForProduct(Long productId) {
        return productImageRepository.findByEventIdOrdered(productId).stream()
                .map(ProductImageDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Map<Long, List<ProductImageDto>> getAllImagesGroupedByProductId() {
        Map<Long, List<ProductImageDto>> grouped = new HashMap<>();
        for (ProductImage pi : productImageRepository.findAllWithRelationsOrdered()) {
            if (pi.getEvent() != null && pi.getEvent().getId() != null) {
                grouped.computeIfAbsent(pi.getEvent().getId(), k -> new ArrayList<>())
                        .add(ProductImageDto.fromEntity(pi));
            }
        }
        return grouped;
    }

    /**
     * Multipart upload storing verified product photography under ./uploads/products/product-{productId}/
     */
    public ProductImageDto uploadProductImage(Long productId, MultipartFile file,
                                              Long variantId, String viewType,
                                              String altText, boolean isPrimary) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select an image file to upload.");
        }
        Product product = eventRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + productId));

        String original = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        int dot = original.lastIndexOf('.');
        String ext = dot >= 0 ? original.substring(dot) : "";
        if (!ALLOWED_IMAGE_EXT.contains(ext)) {
            throw new IllegalArgumentException("Unsupported image format. Allowed: JPG, JPEG, PNG, WEBP.");
        }

        String safeView = sanitizeViewType(viewType);
        byte[] fileBytes = file.getBytes();
        String fileHash = computeSha256Hex(fileBytes);
        assertNoCrossProductHashDuplicate(productId, fileHash);

        Path dir = Paths.get("uploads", "products", "product-" + product.getId()).toAbsolutePath().normalize();
        Files.createDirectories(dir);

        String variantPart = variantId != null ? ("v" + variantId + "-") : "";
        String filename = "p" + product.getId() + "-" + variantPart + safeView.toLowerCase()
                + "-" + UUID.randomUUID().toString().substring(0, 10) + ext;
        Path target = dir.resolve(filename).normalize();
        if (!target.startsWith(dir)) {
            throw new IllegalArgumentException("Invalid upload path.");
        }

        Files.write(target, fileBytes);
        String publicUrl = "/uploads/products/product-" + product.getId() + "/" + filename;

        return addProductImageWithHash(productId, variantId, safeView, publicUrl, altText, isPrimary, fileHash);
    }

    /**
     * Adds an image URL to a product (and optional variant), enforcing cross-product URL and SHA-256 uniqueness.
     */
    public ProductImageDto addProductImage(Long productId, Long variantId, String viewType,
                                           String imageUrl, String altText, Boolean isPrimary) {
        String localHash = computeLocalFileSha256(imageUrl);
        return addProductImageWithHash(productId, variantId, viewType, imageUrl, altText, isPrimary, localHash);
    }

    private ProductImageDto addProductImageWithHash(Long productId, Long variantId, String viewType,
                                                    String imageUrl, String altText, Boolean isPrimary,
                                                    String fileHash) {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("Image URL is required.");
        }
        String trimmedUrl = imageUrl.trim();
        if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("/")) {
            throw new IllegalArgumentException("Image URL must be an absolute http(s) URL or a local /uploads/ path.");
        }

        Product product = eventRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + productId));

        assertNoCrossProductDuplicate(productId, trimmedUrl);
        if (fileHash != null && !fileHash.isBlank()) {
            assertNoCrossProductHashDuplicate(productId, fileHash);
        }

        GarmentVariant variant = null;
        if (variantId != null) {
            variant = variantRepository.findById(variantId)
                    .filter(v -> v.getEvent() != null && productId.equals(v.getEvent().getId()))
                    .orElseThrow(() -> new IllegalArgumentException("Variant #" + variantId + " does not belong to product #" + productId));
        }

        List<ProductImage> existing = productImageRepository.findByEventIdOrdered(productId);
        boolean makePrimary = Boolean.TRUE.equals(isPrimary) || existing.isEmpty();
        if (makePrimary) {
            for (ProductImage pi : existing) {
                if (Boolean.TRUE.equals(pi.getIsPrimary())) {
                    pi.setIsPrimary(false);
                    productImageRepository.save(pi);
                }
            }
        }

        String safeView = sanitizeViewType(viewType);
        String finalAlt = (altText != null && !altText.isBlank())
                ? altText.trim()
                : product.getEventName() + (variant != null ? " — " + variant.getColorName() : "") + " (" + safeView + ")";

        ProductImage pi = new ProductImage(
                product,
                variant,
                safeView,
                trimmedUrl,
                normalizeImageUrl(trimmedUrl),
                finalAlt,
                existing.size(),
                makePrimary,
                true
        );
        pi.setFileHash(fileHash);
        ProductImage saved = productImageRepository.save(pi);
        syncProductAndVariantsFromGallery(productId);
        return ProductImageDto.fromEntity(saved);
    }

    /**
     * Replaces URL, viewType, variant assignment, altText, or primary state of an existing ProductImage.
     */
    public ProductImageDto updateProductImage(Long imageId, String newImageUrl, Long variantId,
                                              Boolean clearVariant, String viewType,
                                              String altText, Boolean isPrimary) {
        ProductImage pi = productImageRepository.findById(imageId)
                .orElseThrow(() -> new IllegalArgumentException("Product image not found with ID: " + imageId));
        Long productId = pi.getEvent().getId();

        if (newImageUrl != null && !newImageUrl.trim().isEmpty()) {
            String trimmed = newImageUrl.trim();
            assertNoCrossProductDuplicate(productId, trimmed);
            String hash = computeLocalFileSha256(trimmed);
            if (hash != null) assertNoCrossProductHashDuplicate(productId, hash);
            pi.setImageUrl(trimmed);
            pi.setNormalizedUrl(normalizeImageUrl(trimmed));
            pi.setFileHash(hash);
        }

        if (Boolean.TRUE.equals(clearVariant)) {
            pi.setVariant(null);
        } else if (variantId != null) {
            GarmentVariant v = variantRepository.findById(variantId)
                    .filter(var -> var.getEvent() != null && productId.equals(var.getEvent().getId()))
                    .orElseThrow(() -> new IllegalArgumentException("Variant #" + variantId + " does not belong to product #" + productId));
            pi.setVariant(v);
        }

        if (viewType != null && !viewType.isBlank()) {
            pi.setViewType(sanitizeViewType(viewType));
        }
        if (altText != null) {
            pi.setAltText(altText.trim());
        }
        if (Boolean.TRUE.equals(isPrimary)) {
            for (ProductImage other : productImageRepository.findByEventIdOrdered(productId)) {
                if (!other.getId().equals(imageId) && Boolean.TRUE.equals(other.getIsPrimary())) {
                    other.setIsPrimary(false);
                    productImageRepository.save(other);
                }
            }
            pi.setIsPrimary(true);
        }

        ProductImage saved = productImageRepository.save(pi);
        syncProductAndVariantsFromGallery(productId);
        return ProductImageDto.fromEntity(saved);
    }

    /**
     * Reorders gallery images for a product and keeps primary/variant fields synced.
     */
    public List<ProductImageDto> reorderProductImages(Long productId, List<Long> orderedIds) {
        List<ProductImage> current = productImageRepository.findByEventIdOrdered(productId);
        Map<Long, ProductImage> byId = current.stream().collect(Collectors.toMap(ProductImage::getId, p -> p));

        int order = 0;
        Set<Long> handled = new HashSet<>();
        if (orderedIds != null) {
            for (Long id : orderedIds) {
                ProductImage pi = byId.get(id);
                if (pi != null) {
                    pi.setDisplayOrder(order);
                    pi.setIsPrimary(order == 0);
                    productImageRepository.save(pi);
                    handled.add(id);
                    order++;
                }
            }
        }
        for (ProductImage remaining : current) {
            if (!handled.contains(remaining.getId())) {
                remaining.setDisplayOrder(order);
                remaining.setIsPrimary(order == 0);
                productImageRepository.save(remaining);
                order++;
            }
        }

        syncProductAndVariantsFromGallery(productId);
        return getImagesForProduct(productId);
    }

    /**
     * Deletes a single ProductImage and updates Product/Variant references cleanly.
     */
    public void deleteProductImage(Long imageId) {
        ProductImage pi = productImageRepository.findById(imageId)
                .orElseThrow(() -> new IllegalArgumentException("Product image not found with ID: " + imageId));
        Long productId = pi.getEvent().getId();
        productImageRepository.delete(pi);
        productImageRepository.flush();
        syncProductAndVariantsFromGallery(productId);
    }

    /**
     * Explicitly marks a product as Image Required and forces it unpublished (DRAFT)
     * until verified photography matching the product name, category, and colour is uploaded.
     */
    public Product markProductNeedsImage(Long productId, String auditNote) {
        Product product = eventRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + productId));

        productImageRepository.deleteByEventId(productId);
        productImageRepository.flush();

        product.setImageUrl(null);
        product.setSecondaryImageUrl(null);
        product.setImageStatus("IMAGE_REQUIRED");
        product.setPublicationStatus("DRAFT");
        product.setImageAuditNote(
                (auditNote != null && !auditNote.isBlank())
                        ? auditNote.trim()
                        : "Image Required — unpublished until verified garment photography is uploaded."
        );

        List<GarmentVariant> variants = variantRepository.findByEventIdOrderByIdAsc(productId);
        for (GarmentVariant v : variants) {
            v.setFrontImageUrl(null);
            v.setBackImageUrl(null);
            v.setSideImageUrl(null);
            variantRepository.save(v);
        }

        return eventRepository.save(product);
    }

    /**
     * Keeps Product.imageUrl, Product.secondaryImageUrl, Product.imageStatus, and GarmentVariant
     * front/back/side URLs strictly synchronized with the product_images table.
     */
    public void syncProductAndVariantsFromGallery(Long productId) {
        Product product = eventRepository.findById(productId).orElse(null);
        if (product == null) return;

        List<ProductImage> gallery = productImageRepository.findByEventIdOrdered(productId);
        List<GarmentVariant> variants = variantRepository.findByEventIdOrderByIdAsc(productId);

        if (gallery.isEmpty()) {
            product.setImageUrl(null);
            product.setSecondaryImageUrl(null);
            product.setImageStatus("IMAGE_REQUIRED");
            product.setPublicationStatus("DRAFT");
            if (product.getImageAuditNote() == null || product.getImageAuditNote().isBlank()) {
                product.setImageAuditNote("Image Required — no verified product images uploaded yet.");
            }
            eventRepository.save(product);

            for (GarmentVariant v : variants) {
                v.setFrontImageUrl(null);
                v.setBackImageUrl(null);
                v.setSideImageUrl(null);
                variantRepository.save(v);
            }
            return;
        }

        // Ensure at least one primary exists
        ProductImage primary = gallery.stream()
                .filter(pi -> Boolean.TRUE.equals(pi.getIsPrimary()))
                .findFirst()
                .orElse(gallery.get(0));
        if (!Boolean.TRUE.equals(primary.getIsPrimary())) {
            primary.setIsPrimary(true);
            productImageRepository.save(primary);
        }

        // Pick a genuine secondary view of the SAME product (distinct URL)
        String primaryNorm = primary.getNormalizedUrl();
        String secondaryUrl = gallery.stream()
                .filter(pi -> !pi.getNormalizedUrl().equals(primaryNorm))
                .sorted(Comparator.comparingInt(pi -> viewPriorityForHover(pi.getViewType())))
                .map(ProductImage::getImageUrl)
                .findFirst()
                .orElse(null);

        product.setImageUrl(primary.getImageUrl());
        product.setSecondaryImageUrl(secondaryUrl);
        product.setImageStatus("VERIFIED");
        product.setImageAuditNote(null);
        eventRepository.save(product);

        // Sync each variant strictly with images linked to that variantId
        Map<Long, List<ProductImage>> byVariant = new HashMap<>();
        List<ProductImage> unlinked = new ArrayList<>();
        for (ProductImage pi : gallery) {
            if (pi.getVariant() != null && pi.getVariant().getId() != null) {
                byVariant.computeIfAbsent(pi.getVariant().getId(), k -> new ArrayList<>()).add(pi);
            } else {
                unlinked.add(pi);
            }
        }

        GarmentVariant defaultVar = variants.stream()
                .filter(v -> Boolean.TRUE.equals(v.getIsDefault()))
                .findFirst()
                .orElse(variants.isEmpty() ? null : variants.get(0));

        for (GarmentVariant v : variants) {
            List<ProductImage> vImgs = byVariant.getOrDefault(v.getId(), Collections.emptyList());
            if (vImgs.isEmpty() && defaultVar != null && v.getId().equals(defaultVar.getId()) && !unlinked.isEmpty()) {
                vImgs = unlinked;
            }
            if (vImgs.isEmpty()) {
                v.setFrontImageUrl(null);
                v.setBackImageUrl(null);
                v.setSideImageUrl(null);
            } else {
                final List<ProductImage> resolvedImgs = vImgs;
                String front = findViewUrl(resolvedImgs, "FRONT").orElse(resolvedImgs.get(0).getImageUrl());
                String back = findViewUrl(resolvedImgs, "BACK").orElse(null);
                String detail = findViewUrl(resolvedImgs, "DETAIL")
                        .or(() -> findViewUrl(resolvedImgs, "SIDE"))
                        .or(() -> findViewUrl(resolvedImgs, "LIFESTYLE"))
                        .orElse(null);
                v.setFrontImageUrl(front);
                v.setBackImageUrl(back);
                v.setSideImageUrl(detail);
            }
            variantRepository.save(v);
        }
    }

    private Optional<String> findViewUrl(List<ProductImage> imgs, String viewType) {
        return imgs.stream()
                .filter(pi -> viewType.equalsIgnoreCase(pi.getViewType()))
                .map(ProductImage::getImageUrl)
                .findFirst();
    }

    private int viewPriorityForHover(String viewType) {
        if ("BACK".equalsIgnoreCase(viewType)) return 0;
        if ("DETAIL".equalsIgnoreCase(viewType)) return 1;
        if ("SIDE".equalsIgnoreCase(viewType)) return 2;
        if ("LIFESTYLE".equalsIgnoreCase(viewType)) return 3;
        return 4;
    }

    /**
     * Requirement 13: Full Validation & Integrity Report covering missing images,
     * cross-product duplicates, broken URLs, category mismatches, and variant gaps.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> generateValidationReport(boolean checkLiveUrls) {
        List<Product> events = eventRepository.findAll();
        events.sort(Comparator.comparing(Product::getId, Comparator.nullsLast(Long::compareTo)));

        List<GarmentVariant> allVariants = variantRepository.findAll();
        Map<Long, List<GarmentVariant>> variantsByProduct = new HashMap<>();
        for (GarmentVariant v : allVariants) {
            if (v.getEvent() != null && v.getEvent().getId() != null) {
                variantsByProduct.computeIfAbsent(v.getEvent().getId(), k -> new ArrayList<>()).add(v);
            }
        }

        Map<Long, List<ProductImageDto>> imagesByProduct = getAllImagesGroupedByProductId();

        List<Map<String, Object>> missingImages = new ArrayList<>();
        List<Map<String, Object>> categoryMismatches = new ArrayList<>();
        List<Map<String, Object>> variantGaps = new ArrayList<>();
        List<Map<String, Object>> productRows = new ArrayList<>();

        // Track normalizedUrl -> distinct products using it
        Map<String, Map<Long, Map<String, Object>>> urlOwnership = new LinkedHashMap<>();
        // Track unique raw URLs for broken URL check
        Map<String, List<String>> rawUrlSources = new LinkedHashMap<>();

        int verifiedProducts = 0;

        for (Product e : events) {
            List<ProductImageDto> pImgs = imagesByProduct.getOrDefault(e.getId(), Collections.emptyList());
            List<GarmentVariant> pVars = variantsByProduct.getOrDefault(e.getId(), Collections.emptyList());

            boolean needsImg = e.isNeedsImage();
            if (!needsImg) {
                verifiedProducts++;
            } else {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("productId", e.getId());
                m.put("name", e.getEventName());
                m.put("category", e.getEventType());
                m.put("imageStatus", e.getImageStatus());
                m.put("auditNote", e.getImageAuditNote() != null ? e.getImageAuditNote() : "Needs verified garment photography");
                m.put("variantCount", pVars.size());
                missingImages.add(m);
            }

            // Record product primary image ownership
            if (e.getImageUrl() != null && !e.getImageUrl().isBlank()) {
                recordUrlOwnership(urlOwnership, rawUrlSources, e.getImageUrl(), e, "Primary Product Image");
            }
            for (ProductImageDto pi : pImgs) {
                if (pi.getImageUrl() != null && !pi.getImageUrl().isBlank()) {
                    recordUrlOwnership(urlOwnership, rawUrlSources, pi.getImageUrl(), e, "Gallery (" + pi.getViewType() + ")");
                }
            }

            int varsWithImages = 0;
            for (GarmentVariant v : pVars) {
                if (v.hasMatchingImages()) {
                    varsWithImages++;
                    recordUrlOwnership(urlOwnership, rawUrlSources, v.getFrontImageUrl(), e, "Variant: " + v.getColorName() + " (Front)");
                    if (v.getBackImageUrl() != null && !v.getBackImageUrl().isBlank()) {
                        recordUrlOwnership(urlOwnership, rawUrlSources, v.getBackImageUrl(), e, "Variant: " + v.getColorName() + " (Back)");
                    }
                    if (v.getSideImageUrl() != null && !v.getSideImageUrl().isBlank()) {
                        recordUrlOwnership(urlOwnership, rawUrlSources, v.getSideImageUrl(), e, "Variant: " + v.getColorName() + " (Detail)");
                    }
                } else if (!needsImg) {
                    Map<String, Object> vg = new LinkedHashMap<>();
                    vg.put("productId", e.getId());
                    vg.put("productName", e.getEventName());
                    vg.put("category", e.getEventType());
                    vg.put("variantId", v.getId());
                    vg.put("colorName", v.getColorName());
                    vg.put("colorHex", v.getColorHex());
                    variantGaps.add(vg);
                }
            }

            // Category semantic validation
            String mismatchReason = detectCategoryMismatch(e);
            if (mismatchReason != null) {
                Map<String, Object> cm = new LinkedHashMap<>();
                cm.put("productId", e.getId());
                cm.put("name", e.getEventName());
                cm.put("currentCategory", e.getEventType());
                cm.put("recommendation", mismatchReason);
                categoryMismatches.add(cm);
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", e.getId());
            row.put("name", e.getEventName());
            row.put("category", e.getEventType());
            row.put("price", e.getPrice());
            row.put("publicationStatus", e.getPublicationStatus());
            row.put("draft", e.isDraft());
            row.put("imageUrl", e.getImageUrl());
            row.put("displayImageUrl", e.getDisplayImageUrl());
            row.put("imageStatus", e.getImageStatus());
            row.put("needsImage", needsImg);
            row.put("imageAuditNote", e.getImageAuditNote());
            row.put("galleryCount", pImgs.size());
            row.put("variantCount", pVars.size());
            row.put("variantsWithImages", varsWithImages);
            row.put("categoryWarning", mismatchReason);
            row.put("images", pImgs);
            row.put("variants", pVars.stream().map(GarmentVariantDto::fromEntity).collect(Collectors.toList()));
            productRows.add(row);
        }

        // Duplicate cross-product detection (Normalized URL)
        List<Map<String, Object>> duplicateImages = new ArrayList<>();
        for (Map.Entry<String, Map<Long, Map<String, Object>>> entry : urlOwnership.entrySet()) {
            if (entry.getValue().size() > 1) {
                Map<String, Object> dup = new LinkedHashMap<>();
                dup.put("normalizedUrl", entry.getKey());
                dup.put("productCount", entry.getValue().size());
                dup.put("products", new ArrayList<>(entry.getValue().values()));
                duplicateImages.add(dup);
            }
        }

        // Duplicate cross-product detection (SHA-256 content hash across local files + live remote URLs)
        Map<String, Map<Long, Map<String, Object>>> hashOwnership = new LinkedHashMap<>();
        Map<String, String> hashCache = new HashMap<>();
        for (ProductImage pi : productImageRepository.findAllWithRelationsOrdered()) {
            if (pi.getEvent() == null || pi.getEvent().getId() == null) continue;
            String url = pi.getImageUrl();
            if (isPlaceholderUrl(url)) continue;
            String h = pi.getFileHash();
            if (h == null || h.isBlank()) {
                h = hashCache.computeIfAbsent(url, u -> {
                    String local = computeLocalFileSha256(u);
                    if (local != null) return local;
                    return checkLiveUrls ? computeRemoteUrlSha256(u) : null;
                });
            }
            if (h != null && !h.isBlank()) {
                Map<Long, Map<String, Object>> byProd = hashOwnership.computeIfAbsent(h, k -> new LinkedHashMap<>());
                byProd.computeIfAbsent(pi.getEvent().getId(), id -> {
                    Map<String, Object> info = new LinkedHashMap<>();
                    info.put("productId", pi.getEvent().getId());
                    info.put("name", pi.getEvent().getEventName());
                    info.put("category", pi.getEvent().getEventType());
                    info.put("imageUrl", url);
                    return info;
                });
            }
        }
        List<Map<String, Object>> duplicateFileHashes = new ArrayList<>();
        for (Map.Entry<String, Map<Long, Map<String, Object>>> entry : hashOwnership.entrySet()) {
            if (entry.getValue().size() > 1) {
                Map<String, Object> dup = new LinkedHashMap<>();
                dup.put("sha256", entry.getKey());
                dup.put("productCount", entry.getValue().size());
                dup.put("products", new ArrayList<>(entry.getValue().values()));
                duplicateFileHashes.add(dup);
            }
        }

        // Scan ./uploads/products/ for orphaned local files not referenced by any product/image
        List<String> unusedUploadedFiles = new ArrayList<>();
        Set<String> referencedLocalPaths = rawUrlSources.keySet().stream()
                .filter(u -> u.startsWith("/uploads/"))
                .map(ProductImageService::normalizeImageUrl)
                .collect(Collectors.toSet());
        Path uploadsDir = Paths.get("uploads", "products").toAbsolutePath().normalize();
        if (Files.exists(uploadsDir)) {
            try (Stream<Path> walk = Files.walk(uploadsDir)) {
                Path baseRoot = Paths.get("").toAbsolutePath().normalize();
                walk.filter(Files::isRegularFile).forEach(p -> {
                    String rel = "/" + baseRoot.relativize(p).toString().replace('\\', '/');
                    if (!referencedLocalPaths.contains(normalizeImageUrl(rel))) {
                        unusedUploadedFiles.add(rel);
                    }
                });
            } catch (Exception ignored) {}
        }

        // Broken URL audit (local files always verified; remote URLs checked when checkLiveUrls=true)
        // Reuse successful live SHA-256 GET fetches so we never double-hit external CDNs or trigger rate-limits.
        List<Map<String, Object>> brokenUrls = new ArrayList<>();
        Map<String, String> checkedCache = new HashMap<>();
        for (Map.Entry<String, List<String>> entry : rawUrlSources.entrySet()) {
            String url = entry.getKey();
            String err;
            if (checkLiveUrls && hashCache.get(url) != null) {
                err = null; // Already fetched with HTTP 2xx and SHA-256 hashed above
            } else {
                err = checkedCache.computeIfAbsent(url, u -> verifyImageUrlAccessible(u, checkLiveUrls));
            }
            if (err != null) {
                Map<String, Object> b = new LinkedHashMap<>();
                b.put("url", url);
                b.put("error", err);
                b.put("usedBy", entry.getValue());
                brokenUrls.add(b);
            }
        }

        int totalProducts = events.size();
        int healthScore = totalProducts == 0 ? 100 : Math.max(0, Math.min(100,
                (int) Math.round(((double) verifiedProducts / totalProducts) * 100.0)
                        - (duplicateImages.size() * 15)
                        - (duplicateFileHashes.size() * 15)
                        - (brokenUrls.size() * 10)
                        - (categoryMismatches.size() * 5)));

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalProducts", totalProducts);
        summary.put("verifiedProducts", verifiedProducts);
        summary.put("needsImageCount", missingImages.size());
        summary.put("imageRequiredCount", missingImages.size());
        summary.put("duplicateConflictCount", duplicateImages.size() + duplicateFileHashes.size());
        summary.put("duplicateUrlCount", duplicateImages.size());
        summary.put("duplicateHashCount", duplicateFileHashes.size());
        summary.put("brokenUrlCount", brokenUrls.size());
        summary.put("categoryMismatchCount", categoryMismatches.size());
        summary.put("totalVariants", allVariants.size());
        summary.put("variantsMissingImageCount", variantGaps.size());
        summary.put("unusedUploadedFileCount", unusedUploadedFiles.size());
        summary.put("liveUrlCheckPerformed", checkLiveUrls);
        summary.put("healthScore", healthScore);
        summary.put("generatedAt", LocalDateTime.now().toString());

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("summary", summary);
        report.put("missingImages", missingImages);
        report.put("duplicateImages", duplicateImages);
        report.put("duplicateFileHashes", duplicateFileHashes);
        report.put("unusedUploadedFiles", unusedUploadedFiles);
        report.put("brokenUrls", brokenUrls);
        report.put("categoryMismatches", categoryMismatches);
        report.put("variantGaps", variantGaps);
        report.put("products", productRows);
        return report;
    }

    private void recordUrlOwnership(Map<String, Map<Long, Map<String, Object>>> ownership,
                                    Map<String, List<String>> rawSources,
                                    String rawUrl, Product product, String slot) {
        String norm = normalizeImageUrl(rawUrl);
        if (norm.isEmpty() || isPlaceholderUrl(norm)) return;

        Map<Long, Map<String, Object>> productsForUrl = ownership.computeIfAbsent(norm, k -> new LinkedHashMap<>());
        productsForUrl.computeIfAbsent(product.getId(), id -> {
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("productId", product.getId());
            info.put("name", product.getEventName());
            info.put("category", product.getEventType());
            info.put("slot", slot);
            return info;
        });

        rawSources.computeIfAbsent(rawUrl.trim(), k -> new ArrayList<>())
                .add("#" + product.getId() + " " + product.getEventName() + " [" + slot + "]");
    }

    private static boolean hasWord(String text, String word) {
        return java.util.regex.Pattern.compile("\\b" + java.util.regex.Pattern.quote(word) + "\\b").matcher(text).find();
    }

    private String detectCategoryMismatch(Product e) {
        String name = e.getEventName() != null ? e.getEventName().toLowerCase() : "";
        String cat = e.getEventType() != null ? e.getEventType().trim().toLowerCase() : "";

        if (cat.isEmpty()) return "Category is missing; assign one of the 10 canonical LUNVA departments.";
        if (CategoryService.isDynamicCollection(cat)) {
            return "Product is assigned to dynamic collection '" + e.getEventType() + "'. Assign one of the 10 canonical main categories.";
        }
        if ((hasWord(name, "dress") || hasWord(name, "gown")) && !hasWord(name, "shirt") && !cat.equals("dresses")) {
            return "Product name indicates a Dress/Gown, but category is '" + e.getEventType() + "'. Recommended: Dresses.";
        }
        if (hasWord(name, "shorts") && !cat.equals("shorts")) {
            return "Product name indicates Shorts, but category is '" + e.getEventType() + "'. Recommended: Shorts.";
        }
        if (hasWord(name, "skirt") && !name.contains("co-ord") && !cat.equals("skirts")) {
            return "Product name indicates a Skirt, but category is '" + e.getEventType() + "'. Recommended: Skirts.";
        }
        if ((hasWord(name, "jeans") || (hasWord(name, "denim") && !hasWord(name, "shorts") && !hasWord(name, "skirt")))
                && !cat.equals("denim & jeans") && !cat.equals("denim")) {
            return "Product name indicates Denim/Jeans, but category is '" + e.getEventType() + "'. Recommended: Denim & Jeans.";
        }
        if ((hasWord(name, "trouser") || hasWord(name, "trousers") || hasWord(name, "pants"))
                && !name.contains("co-ord") && !cat.equals("trousers & pants") && !cat.equals("trousers") && !cat.equals("menswear")) {
            return "Product name indicates Trousers/Pants, but category is '" + e.getEventType() + "'. Recommended: Trousers & Pants.";
        }
        if ((hasWord(name, "tote") || hasWord(name, "bag") || hasWord(name, "belt") || hasWord(name, "scarf") || hasWord(name, "sunglasses"))
                && !cat.equals("accessories")) {
            return "Product name indicates an Accessory, but category is '" + e.getEventType() + "'. Recommended: Accessories.";
        }
        if (cat.equals("co-ord sets") && !name.contains("co-ord") && !hasWord(name, "set")) {
            return "Categorized as 'Co-ord Sets' without a two-piece set title. Verify whether this belongs in Tops & Blouses or Menswear.";
        }
        return null;
    }

    private String verifyImageUrlAccessible(String urlStr, boolean checkRemote) {
        if (urlStr == null || urlStr.isBlank()) return "Blank URL";
        if (urlStr.startsWith("/uploads/")) {
            Path p = Paths.get(urlStr.substring(1)).toAbsolutePath().normalize();
            return Files.exists(p) ? null : "Local uploaded file missing on disk: " + urlStr;
        }
        if (urlStr.startsWith("/images/")) {
            Path p = Paths.get("src", "main", "resources", "static", urlStr.substring(1)).toAbsolutePath().normalize();
            if (Files.exists(p)) return null;
            return getClass().getResource("/static" + urlStr) != null ? null : "Static image resource missing: " + urlStr;
        }
        if (!urlStr.startsWith("http://") && !urlStr.startsWith("https://")) {
            return "Malformed URL scheme: " + urlStr;
        }
        if (!checkRemote) return null;

        String lastError = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            HttpURLConnection conn = null;
            try {
                URL url = URI.create(urlStr).toURL();
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("HEAD");
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("User-Agent", "LUNVA-ImageAuditor/2.0");
                int code = conn.getResponseCode();
                if (code == 405 || code == 403 || code == 429) {
                    conn.disconnect();
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setRequestProperty("Range", "bytes=0-64");
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(6000);
                    conn.setRequestProperty("User-Agent", "LUNVA-ImageAuditor/2.0");
                    code = conn.getResponseCode();
                }
                if (code >= 200 && code < 400) return null;
                lastError = "HTTP " + code;
            } catch (Exception ex) {
                lastError = "Unreachable (" + ex.getClass().getSimpleName() + ")";
            } finally {
                if (conn != null) conn.disconnect();
            }
            try { Thread.sleep(250); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
        return lastError;
    }
}
