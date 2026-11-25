package com.lunva.controller;

import com.lunva.dto.CheckoutItemDto;
import com.lunva.dto.CheckoutRequestDto;
import com.lunva.dto.CheckoutResponseDto;
import com.lunva.entity.*;
import com.lunva.repository.*;
import com.lunva.service.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api")
public class FashionApiController {

    private static final int MAX_QTY_PER_LINE = 10;
    private static final int MAX_LINES_PER_ORDER = 30;
    private static final String REF_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private CouponService couponService;

    @Autowired
    private ProductService eventService;

    @Autowired
    private OrderRepository bookingRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private GarmentVariantService variantService;

    @Autowired
    private PaymentGatewayVerifier gatewayVerifier;

    @Autowired
    private OrderAccessService orderAccess;

    @Autowired
    private DeliveryService deliveryService;

    @Autowired
    private GarmentVariantRepository garmentVariantRepository;

    @Autowired
    private NotificationLogRepository notificationLogRepository;

    @Autowired
    private InventoryAuditService inventoryAuditService;

    @Autowired
    private PayHereService payHereService;

    @Autowired
    private PaymentService paymentService;

    /** Bounded idempotency cache to prevent duplicate order submission on retries or double-clicks. */
    private static final Map<String, CheckoutResponseDto> RECENT_CHECKOUT_RESPONSES = Collections.synchronizedMap(
            new LinkedHashMap<>(128, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CheckoutResponseDto> eldest) {
                    return size() > 256;
                }
            }
    );

    private static String randomCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(REF_ALPHABET.charAt(SECURE_RANDOM.nextInt(REF_ALPHABET.length())));
        }
        return sb.toString();
    }

    /** Stock/validation failures thrown inside the transactional checkout become clean 400 JSON responses. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("success", false);
        body.put("message", ex.getMessage());
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * Get all active categories with subcategories
     */
    @GetMapping("/categories")
    public ResponseEntity<List<Category>> getCategories() {
        return ResponseEntity.ok(categoryService.getAllActiveCategories());
    }

    /**
     * Get all variants for a specific dress/garment
     */
    @GetMapping("/variants/dress/{eventId}")
    public ResponseEntity<List<com.lunva.dto.GarmentVariantDto>> getDressVariants(@PathVariable Long eventId) {
        return ResponseEntity.ok(variantService.getVariantDtosForEvent(eventId));
    }

    /**
     * Get specific variant details
     */
    @GetMapping("/variants/{variantId}")
    public ResponseEntity<com.lunva.dto.GarmentVariantDto> getVariantDetails(@PathVariable Long variantId) {
        return variantService.getVariantById(variantId)
                .map(v -> ResponseEntity.ok(com.lunva.dto.GarmentVariantDto.fromEntity(v)))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Admin create or update dress variant
     */
    @PostMapping("/variants/{eventId}")
    public ResponseEntity<?> createOrUpdateVariant(@PathVariable Long eventId,
                                                   @RequestBody com.lunva.dto.GarmentVariantDto dto,
                                                   HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null || !"ROLE_ADMIN".equals(user.getRole())) {
            Map<String, String> err = new HashMap<>();
            err.put("error", "Admin privileges required.");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(err);
        }
        GarmentVariant saved = variantService.createOrUpdateVariant(eventId, dto);
        return ResponseEntity.ok(com.lunva.dto.GarmentVariantDto.fromEntity(saved));
    }

    /**
     * Admin delete dress variant
     */
    @DeleteMapping("/variants/{variantId}")
    public ResponseEntity<?> deleteVariant(@PathVariable Long variantId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null || !"ROLE_ADMIN".equals(user.getRole())) {
            Map<String, String> err = new HashMap<>();
            err.put("error", "Admin privileges required.");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(err);
        }
        variantService.deleteVariant(variantId);
        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Variant deleted successfully.");
        return ResponseEntity.ok(res);
    }

    /**
     * Validate Coupon Code
     */
    @GetMapping("/coupons/validate")
    public ResponseEntity<Map<String, Object>> validateCoupon(
            @RequestParam String code,
            @RequestParam(required = false, defaultValue = "0") Double subtotal) {
        Map<String, Object> result = couponService.validateAndCalculate(code, subtotal);
        return ResponseEntity.ok(result);
    }

    /**
     * LUNVA 7.0 — Advanced Search API with product photos, colour swatches, stock, and category recommendations
     */
    @GetMapping("/search/advanced")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> advancedSearch(@RequestParam(required = false, defaultValue = "") String q) {
        String query = q != null ? q.trim().toLowerCase() : "";
        List<Product> all = eventService.getAllEvents().stream()
                .filter(e -> e.isPublished() && !e.isNeedsImage())
                .toList();
        Map<Long, List<com.lunva.dto.GarmentVariantDto>> variantsMap = variantService.getAllVariantsGroupedByEventId();
        Map<String, Long> categoryCounts = ProductController.computeCategoryCounts(all);

        List<Map<String, Object>> matchedProducts = new ArrayList<>();
        Set<String> matchedCategoriesSet = new LinkedHashSet<>();

        for (Product e : all) {
            String name = e.getEventName() != null ? e.getEventName().toLowerCase() : "";
            String type = e.getEventType() != null ? e.getEventType().toLowerCase() : "";
            String desc = e.getDescription() != null ? e.getDescription().toLowerCase() : "";
            List<com.lunva.dto.GarmentVariantDto> vs = variantsMap.getOrDefault(e.getId(), Collections.emptyList());
            String variantColors = vs.stream()
                    .map(v -> v.getColorName() != null ? v.getColorName().toLowerCase() : "")
                    .reduce("", (a, b) -> a + " " + b);

            int score = 0;
            if (query.isEmpty()) {
                score = e.isAvailable() ? 10 : 1;
            } else {
                if (name.startsWith(query)) score += 100;
                else if (name.contains(query)) score += 70;
                if (type.contains(query)) score += 50;
                if (variantColors.contains(query)) score += 45;
                if (desc.contains(query)) score += 25;
            }

            if (score > 0) {
                Map<String, Object> summary = createProductSummary(e);
                summary.put("score", score);
                summary.put("variants", vs.stream().filter(com.lunva.dto.GarmentVariantDto::isHasMatchingImages).limit(4).toList());
                matchedProducts.add(summary);
                if (e.getEventType() != null && !e.getEventType().isBlank()) {
                    matchedCategoriesSet.add(e.getEventType());
                }
            }
        }

        matchedProducts.sort((a, b) -> Integer.compare((Integer) b.get("score"), (Integer) a.get("score")));
        int totalMatches = matchedProducts.size();
        if (matchedProducts.size() > 8) {
            matchedProducts = new ArrayList<>(matchedProducts.subList(0, 8));
        }

        // Category recommendations matching query or top departments
        List<Map<String, Object>> categoryRecommendations = new ArrayList<>();
        for (Map.Entry<String, Long> entry : categoryCounts.entrySet()) {
            String catName = entry.getKey();
            if ("All".equalsIgnoreCase(catName) || entry.getValue() == null || entry.getValue() <= 0) continue;
            boolean relevant = query.isEmpty()
                    || catName.toLowerCase().contains(query)
                    || matchedCategoriesSet.stream().anyMatch(mc -> mc.equalsIgnoreCase(catName));
            if (relevant) {
                Map<String, Object> cm = new HashMap<>();
                cm.put("name", catName);
                cm.put("count", entry.getValue());
                cm.put("url", "/events?category=" + java.net.URLEncoder.encode(catName, java.nio.charset.StandardCharsets.UTF_8));
                categoryRecommendations.add(cm);
                if (categoryRecommendations.size() >= 6) break;
            }
        }

        Map<String, Object> response = new HashMap<>();
        response.put("query", q != null ? q.trim() : "");
        response.put("totalMatches", totalMatches);
        response.put("products", matchedProducts);
        response.put("categories", categoryRecommendations);
        response.put("popularTerms", List.of("Silk Dress", "Linen Trousers", "Co-ord Set", "Cashmere", "Selvedge Denim", "Calfskin Tote"));
        return ResponseEntity.ok(response);
    }

    /**
     * Real-time Cart Stock Validation & Complementary Matching Recommendations
     */
    @PostMapping("/cart/validate-and-suggest")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> validateCartAndSuggest(@RequestBody(required = false) Map<String, Object> body) {
        List<Map<String, Object>> incomingItems = new ArrayList<>();
        if (body != null && body.get("items") instanceof List<?> rawList) {
            for (Object obj : rawList) {
                if (obj instanceof Map<?, ?> m) {
                    Map<String, Object> copy = new HashMap<>();
                    m.forEach((k, v) -> copy.put(String.valueOf(k), v));
                    incomingItems.add(copy);
                }
            }
        }

        List<Product> allEvents = eventService.getAllEvents();
        Map<Long, Product> eventById = new HashMap<>();
        for (Product e : allEvents) {
            if (e.getId() != null) eventById.put(e.getId(), e);
        }
        Map<Long, List<com.lunva.dto.GarmentVariantDto>> variantsMap = variantService.getAllVariantsGroupedByEventId();

        List<Map<String, Object>> validatedItems = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Set<Long> inCartIds = new HashSet<>();
        Set<String> inCartTypes = new HashSet<>();
        double authoritativeSubtotal = 0.0;
        boolean allValid = true;

        for (Map<String, Object> item : incomingItems) {
            Long id = parseId(item.get("id"));
            int reqQty = 1;
            try {
                reqQty = Math.max(1, Integer.parseInt(String.valueOf(item.getOrDefault("quantity", 1))));
            } catch (Exception ignored) {}

            Product e = id != null ? eventById.get(id) : null;
            Map<String, Object> row = new HashMap<>(item);
            if (e == null) {
                allValid = false;
                row.put("valid", false);
                row.put("availableStock", 0);
                row.put("warning", "This garment is no longer cataloged.");
                warnings.add("An item in your bag is no longer available.");
            } else {
                inCartIds.add(e.getId());
                if (e.getEventType() != null) inCartTypes.add(e.getEventType().toLowerCase());
                int avail = e.getAvailableSeats() != null ? e.getAvailableSeats() : 0;
                double catalogPrice = e.getPrice() != null ? e.getPrice() : 0.0;

                // Resolve matching GarmentVariant (by variantId or selected color) for authoritative price, stock & photo
                String resolvedImg = e.getDisplayImageUrl();
                Long requestedVariantId = parseId(item.get("variantId"));
                String requestedColor = item.get("color") != null ? String.valueOf(item.get("color")).trim() : "";
                List<com.lunva.dto.GarmentVariantDto> pvs = variantsMap.getOrDefault(e.getId(), Collections.emptyList());
                com.lunva.dto.GarmentVariantDto matchedVariant = null;
                if (requestedVariantId != null) {
                    for (com.lunva.dto.GarmentVariantDto v : pvs) {
                        if (requestedVariantId.equals(v.getId())) {
                            matchedVariant = v;
                            break;
                        }
                    }
                }
                if (matchedVariant == null && !requestedColor.isEmpty()) {
                    for (com.lunva.dto.GarmentVariantDto v : pvs) {
                        if (v.getColorName() != null && v.getColorName().equalsIgnoreCase(requestedColor)) {
                            matchedVariant = v;
                            break;
                        }
                    }
                }
                if (matchedVariant != null) {
                    if (matchedVariant.getPrice() != null && matchedVariant.getPrice() > 0) {
                        catalogPrice = matchedVariant.getPrice();
                    }
                    if (matchedVariant.getStockUnits() != null) {
                        avail = Math.min(avail, Math.max(0, matchedVariant.getStockUnits()));
                    }
                    if (matchedVariant.isHasMatchingImages() && matchedVariant.getFrontImageUrl() != null) {
                        resolvedImg = matchedVariant.getFrontImageUrl();
                    }
                }

                int clampedQty = Math.min(reqQty, Math.min(MAX_QTY_PER_LINE, Math.max(0, avail)));

                row.put("name", e.getEventName());
                row.put("price", catalogPrice);
                row.put("catalogPrice", catalogPrice);
                row.put("variantId", matchedVariant != null ? matchedVariant.getId() : requestedVariantId);
                row.put("image", resolvedImg);
                row.put("needsImage", e.isNeedsImage());
                row.put("draft", e.isDraft());
                row.put("availableStock", e.isDraft() ? 0 : avail);
                row.put("maxQuantity", e.isDraft() ? 0 : Math.min(MAX_QTY_PER_LINE, avail));
                if (e.isDraft()) {
                    allValid = false;
                    row.put("valid", false);
                    row.put("warning", "Draft preview awaiting admin verification — not yet available for purchase.");
                    warnings.add("'" + e.getEventName() + "' is a draft preview and cannot be purchased yet.");
                } else if (avail <= 0) {
                    allValid = false;
                    row.put("valid", false);
                    row.put("warning", "Currently out of stock in atelier.");
                    warnings.add("'" + e.getEventName() + "' is currently out of stock.");
                } else if (reqQty > avail) {
                    allValid = false;
                    row.put("valid", false);
                    row.put("adjustedQuantity", clampedQty);
                    row.put("warning", "Only " + avail + " available in atelier.");
                    warnings.add("Only " + avail + " piece(s) left for '" + e.getEventName() + "'.");
                    authoritativeSubtotal += catalogPrice * clampedQty;
                } else {
                    row.put("valid", true);
                    authoritativeSubtotal += catalogPrice * reqQty;
                }
            }
            validatedItems.add(row);
        }

        // Complementary matching suggestions (strictly PUBLISHED verified photography)
        List<Map<String, Object>> suggestions = new ArrayList<>();
        for (Product candidate : allEvents) {
            if (candidate.getId() == null || inCartIds.contains(candidate.getId()) || !candidate.isPurchasable() || candidate.isNeedsImage()) continue;
            String cType = candidate.getEventType() != null ? candidate.getEventType().toLowerCase() : "";
            boolean complementary = !inCartTypes.contains(cType) || cType.contains("accessor");
            if (complementary) {
                Map<String, Object> s = createProductSummary(candidate);
                List<com.lunva.dto.GarmentVariantDto> vs = variantsMap.getOrDefault(candidate.getId(), Collections.emptyList()).stream()
                        .filter(com.lunva.dto.GarmentVariantDto::isHasMatchingImages)
                        .toList();
                s.put("defaultColor", !vs.isEmpty() ? vs.get(0).getColorName() : "Signature");
                suggestions.add(s);
                if (suggestions.size() >= 4) break;
            }
        }
        if (suggestions.size() < 4) {
            for (Product candidate : allEvents) {
                if (candidate.getId() == null || inCartIds.contains(candidate.getId()) || !candidate.isPurchasable() || candidate.isNeedsImage()) continue;
                boolean already = suggestions.stream().anyMatch(m -> candidate.getId().equals(m.get("id")));
                if (!already) {
                    Map<String, Object> s = createProductSummary(candidate);
                    List<com.lunva.dto.GarmentVariantDto> vs = variantsMap.getOrDefault(candidate.getId(), Collections.emptyList()).stream()
                            .filter(com.lunva.dto.GarmentVariantDto::isHasMatchingImages)
                            .toList();
                    s.put("defaultColor", !vs.isEmpty() ? vs.get(0).getColorName() : "Signature");
                    suggestions.add(s);
                    if (suggestions.size() >= 4) break;
                }
            }
        }

        DeliverySetting settings = deliveryService.getSettings();
        double freeThreshold = settings.getFreeDeliveryThreshold();

        Map<String, Object> resp = new HashMap<>();
        resp.put("valid", allValid);
        resp.put("items", validatedItems);
        resp.put("hydratedItems", validatedItems);
        resp.put("warnings", warnings);
        resp.put("subtotal", authoritativeSubtotal);
        resp.put("freeDeliveryThreshold", freeThreshold);
        resp.put("amountNeededForFreeDelivery", Math.max(0.0, freeThreshold - authoritativeSubtotal));
        resp.put("suggestedProducts", suggestions);
        return ResponseEntity.ok(resp);
    }

    /**
     * LUNVA 7.0 — Personalized Shopping API (Hydrates Recently Viewed, Wishlist & Relevant Recommendations from real inventory)
     */
    @GetMapping("/recommendations")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> getPersonalizedRecommendations(
            @RequestParam(required = false, defaultValue = "") String recentIds,
            @RequestParam(required = false, defaultValue = "") String wishlistIds,
            @RequestParam(required = false) Long excludeId) {

        List<Product> all = eventService.getAllEvents().stream()
                .filter(e -> e.isPublished() && !e.isNeedsImage())
                .toList();
        Map<Long, Product> byId = new HashMap<>();
        for (Product e : all) {
            if (e.getId() != null) byId.put(e.getId(), e);
        }
        Map<Long, List<com.lunva.dto.GarmentVariantDto>> variantsMap = variantService.getAllVariantsGroupedByEventId();

        List<Long> parsedRecent = parseIdList(recentIds);
        List<Long> parsedWishlist = parseIdList(wishlistIds);

        List<Map<String, Object>> recentlyViewed = new ArrayList<>();
        Set<String> preferredCategories = new LinkedHashSet<>();
        for (Long id : parsedRecent) {
            if (excludeId != null && excludeId.equals(id)) continue;
            Product e = byId.get(id);
            if (e != null) {
                recentlyViewed.add(enrichProductWithVariants(e, variantsMap));
                if (e.getEventType() != null) preferredCategories.add(e.getEventType().toLowerCase());
                if (recentlyViewed.size() >= 8) break;
            }
        }

        List<Map<String, Object>> wishlistItems = new ArrayList<>();
        for (Long id : parsedWishlist) {
            Product e = byId.get(id);
            if (e != null) {
                wishlistItems.add(enrichProductWithVariants(e, variantsMap));
                if (e.getEventType() != null) preferredCategories.add(e.getEventType().toLowerCase());
                if (wishlistItems.size() >= 8) break;
            }
        }

        Set<Long> excludeSet = new HashSet<>(parsedRecent);
        if (excludeId != null) excludeSet.add(excludeId);

        List<Map<String, Object>> recommended = new ArrayList<>();
        // First prioritize verified PUBLISHED pieces from user's viewed/wishlisted categories
        for (Product e : all) {
            if (!e.isPurchasable() || e.isNeedsImage() || excludeSet.contains(e.getId())) continue;
            String type = e.getEventType() != null ? e.getEventType().toLowerCase() : "";
            if (!preferredCategories.isEmpty() && preferredCategories.contains(type)) {
                recommended.add(enrichProductWithVariants(e, variantsMap));
                if (recommended.size() >= 8) break;
            }
        }
        // Fill remaining slots with top coveted in-stock verified published silhouettes
        if (recommended.size() < 8) {
            List<Product> popular = new ArrayList<>(all);
            popular.sort(Comparator.comparing(Product::getBookedSeats, Comparator.nullsFirst(Integer::compareTo)).reversed());
            for (Product e : popular) {
                if (!e.isPurchasable() || e.isNeedsImage() || excludeSet.contains(e.getId())) continue;
                boolean already = recommended.stream().anyMatch(m -> e.getId().equals(m.get("id")));
                if (!already) {
                    recommended.add(enrichProductWithVariants(e, variantsMap));
                    if (recommended.size() >= 8) break;
                }
            }
        }

        Map<String, Object> res = new HashMap<>();
        res.put("recentlyViewed", recentlyViewed);
        res.put("wishlistItems", wishlistItems);
        res.put("recommended", recommended);
        return ResponseEntity.ok(res);
    }

    private List<Long> parseIdList(String csv) {
        List<Long> ids = new ArrayList<>();
        if (csv == null || csv.isBlank()) return ids;
        for (String part : csv.split(",")) {
            Long id = parseId(part);
            if (id != null && !ids.contains(id)) ids.add(id);
        }
        return ids;
    }

    private Map<String, Object> enrichProductWithVariants(Product e, Map<Long, List<com.lunva.dto.GarmentVariantDto>> variantsMap) {
        Map<String, Object> m = createProductSummary(e);
        List<com.lunva.dto.GarmentVariantDto> vs = variantsMap.getOrDefault(e.getId(), Collections.emptyList()).stream()
                .filter(com.lunva.dto.GarmentVariantDto::isHasMatchingImages)
                .toList();
        m.put("variants", vs);
        m.put("description", e.getDescription());
        m.put("defaultColor", !vs.isEmpty() ? vs.get(0).getColorName() : "Signature");
        return m;
    }

    /**
     * LUNVA 7.0 — Customer's Own Recent Orders (Strict session/auth scoped, never leaks other clients' data)
     */
    @GetMapping("/orders/my-recent")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Map<String, Object>>> getMyRecentOrders(HttpSession session) {
        List<Map<String, Object>> list = new ArrayList<>();
        Set<String> seenTracking = new LinkedHashSet<>();
        List<Order> all = bookingRepository.findAllWithEvent();
        all.sort(Comparator.comparing(Order::getBookingDate, Comparator.nullsLast(LocalDateTime::compareTo)).reversed());

        for (Order b : all) {
            if (!orderAccess.canAccess(session, b)) continue;
            String ref = b.getTrackingNumber() != null ? b.getTrackingNumber() : ("LNV-" + b.getId());
            if (!seenTracking.add(ref)) continue;

            Map<String, Object> row = new HashMap<>();
            row.put("orderId", b.getId());
            row.put("trackingNumber", ref);
            row.put("deliveryStatus", b.getDeliveryStatus() != null ? b.getDeliveryStatus() : "Confirmed");
            row.put("orderDate", b.getBookingDate());
            row.put("totalAmount", b.getTotalAmount() != null ? b.getTotalAmount() : 0.0);
            row.put("garmentName", b.getEvent() != null ? b.getEvent().getEventName() : "LUNVA Atelier Piece");
            row.put("imageUrl", b.getEvent() != null ? b.getEvent().getDisplayImageUrl() : "/images/lunva-image-required.svg");
            list.add(row);
            if (list.size() >= 10) break;
        }
        return ResponseEntity.ok(list);
    }

    /**
     * Live search autocomplete suggestions
     */
    @GetMapping("/search/suggest")
    public ResponseEntity<List<Map<String, Object>>> searchSuggestions(@RequestParam(required = false, defaultValue = "") String q) {
        String query = q != null ? q.trim().toLowerCase() : "";
        List<Product> all = eventService.getAllEvents().stream()
                .filter(e -> e.isPublished() && !e.isNeedsImage())
                .toList();
        List<Map<String, Object>> suggestions = new ArrayList<>();

        if (query.isEmpty()) {
            for (int i = 0; i < Math.min(5, all.size()); i++) {
                suggestions.add(createProductSummary(all.get(i)));
            }
            return ResponseEntity.ok(suggestions);
        }

        for (Product e : all) {
            boolean matches = (e.getEventName() != null && e.getEventName().toLowerCase().contains(query))
                    || (e.getEventType() != null && e.getEventType().toLowerCase().contains(query))
                    || (e.getDescription() != null && e.getDescription().toLowerCase().contains(query));
            if (matches) {
                suggestions.add(createProductSummary(e));
                if (suggestions.size() >= 8) break;
            }
        }

        return ResponseEntity.ok(suggestions);
    }

    private Map<String, Object> createProductSummary(Product e) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", e.getId());
        map.put("name", e.getEventName());
        map.put("price", e.getPrice());
        map.put("category", e.getEventType());
        map.put("image", e.getDisplayImageUrl());
        map.put("needsImage", e.isNeedsImage());
        map.put("imageStatus", e.getImageStatus());
        map.put("publicationStatus", e.getPublicationStatus());
        map.put("draft", e.isDraft());
        map.put("availableSizes", e.getAvailableSizes());
        map.put("availableSeats", e.getAvailableSeats());
        map.put("isAvailable", e.isPurchasable());
        return map;
    }

    private static String trimOrDefault(String value, String fallback, int maxLen) {
        String v = (value == null || value.trim().isEmpty()) ? fallback : value.trim();
        return v != null && v.length() > maxLen ? v.substring(0, maxLen) : v;
    }

    private static CheckoutResponseDto fail(CheckoutResponseDto response, String message) {
        response.setSuccess(false);
        response.setMessage(message);
        return response;
    }

    /**
     * Process Full Luxury Order Checkout.
     * Security & integrity:
     *  - prices are always taken from the catalog, never from the browser
     *  - all totals are computed and payment verified BEFORE anything is written
     *  - stock is reserved atomically; the whole order rolls back if any line fails
     *  - card payments require a gateway-signed confirmation; raw card data is never stored
     *  - loyalty points are credited only once an administrator verifies payment
     */
    @PostMapping("/checkout/place-order")
    @Transactional
    public ResponseEntity<CheckoutResponseDto> placeOrder(@RequestBody CheckoutRequestDto request, HttpSession session) {
        CheckoutResponseDto response = new CheckoutResponseDto();

        // Idempotency guard: prevent duplicate orders/payments on double-click, retry, or server restart
        String idempotencyKey = request.getClientRequestId() != null ? request.getClientRequestId().trim() : "";
        if (!idempotencyKey.isEmpty()) {
            CheckoutResponseDto existing = RECENT_CHECKOUT_RESPONSES.get(idempotencyKey);
            if (existing != null) {
                return ResponseEntity.ok(existing);
            }
            Optional<Payment> dbExisting = paymentRepository.findFirstByIdempotencyKey(idempotencyKey);
            if (dbExisting.isPresent()) {
                Payment ep = dbExisting.get();
                Order eb = ep.getBooking();
                CheckoutResponseDto replay = new CheckoutResponseDto();
                replay.setSuccess(true);
                replay.setPaymentId(ep.getId());
                replay.setOrderReference(eb != null ? eb.getTrackingNumber() : ep.getTransactionId());
                replay.setTrackingNumber(eb != null ? eb.getTrackingNumber() : ep.getTransactionId());
                replay.setPrimaryBookingId(eb != null ? eb.getId() : null);
                replay.setGrandTotal(ep.getAmount());
                replay.setPaymentStatus(ep.getNormalizedStatus());
                replay.setPaymentMethod(ep.getPaymentMethod());
                replay.setDeliveryStatus(eb != null ? eb.getDeliveryStatus() : "Confirmed");
                replay.setMessage("Order already recorded safely (duplicate submission prevented).");
                return ResponseEntity.ok(replay);
            }
        }

        if (request.getItems() == null || request.getItems().isEmpty()) {
            return ResponseEntity.badRequest().body(fail(response, "Your shopping bag is empty."));
        }
        if (request.getItems().size() > MAX_LINES_PER_ORDER) {
            return ResponseEntity.badRequest().body(fail(response, "Too many items in a single order."));
        }
        if (request.getFullName() == null || request.getFullName().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(fail(response, "Full name is required."));
        }
        if (request.getEmail() == null || !request.getEmail().trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            return ResponseEntity.badRequest().body(fail(response, "A valid email address is required for order confirmation."));
        }
        if (request.getPhone() == null || request.getPhone().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(fail(response, "A contact phone number is required for delivery."));
        }
        if (request.getAddress() == null || request.getAddress().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(fail(response, "Shipping address is required."));
        }

        String pMethod = request.getPaymentMethod() != null && !request.getPaymentMethod().trim().isEmpty()
                ? request.getPaymentMethod().trim().toUpperCase()
                : "COD";
        if (!List.of("COD", "BANK_TRANSFER", "PAYHERE_CARD", "CARD", "GATEWAY").contains(pMethod)) {
            return ResponseEntity.badRequest().body(fail(response, "Unsupported payment method: " + pMethod));
        }

        DeliverySetting storeSettings = deliveryService.getSettings();
        if ("COD".equals(pMethod) && Boolean.FALSE.equals(storeSettings.getCodEnabled())) {
            return ResponseEntity.badRequest().body(fail(response, "Cash on Delivery is currently disabled by store administration."));
        }
        if ("BANK_TRANSFER".equals(pMethod) && Boolean.FALSE.equals(storeSettings.getBankTransferEnabled())) {
            return ResponseEntity.badRequest().body(fail(response, "Direct Bank Transfer is currently disabled by store administration."));
        }

        // Pass 1: validate every line (including colourway variant price & stock) before any writes
        List<Product> lineEvents = new ArrayList<>();
        List<GarmentVariant> lineVariants = new ArrayList<>();
        List<Integer> lineQty = new ArrayList<>();
        List<Double> lineUnitPrices = new ArrayList<>();
        double calculatedSubtotal = 0.0;
        for (CheckoutItemDto item : request.getItems()) {
            if (item.getId() == null) {
                return ResponseEntity.badRequest().body(fail(response, "Invalid item in bag."));
            }
            Optional<Product> eventOpt = eventService.getEventById(item.getId());
            if (eventOpt.isEmpty()) {
                return ResponseEntity.badRequest().body(fail(response, "Item with ID " + item.getId() + " is no longer cataloged."));
            }
            Product event = eventOpt.get();
            if (event.isDraft()) {
                return ResponseEntity.badRequest().body(fail(response,
                        "'" + event.getEventName() + "' is a draft catalog preview awaiting admin verification and cannot be purchased until published."));
            }
            int qty = item.getQuantity() != null && item.getQuantity() > 0 ? item.getQuantity() : 1;
            if (qty > MAX_QTY_PER_LINE) {
                return ResponseEntity.badRequest().body(fail(response, "Maximum " + MAX_QTY_PER_LINE + " pieces of '" + event.getEventName() + "' per order."));
            }
            if (!event.canBookSeats(qty)) {
                return ResponseEntity.badRequest().body(fail(response, "Insufficient stock for '" + event.getEventName() + "'. Only " + event.getAvailableSeats() + " left in atelier."));
            }

            // Resolve matching colourway variant (by explicit variantId or color name)
            GarmentVariant matchedVariant = null;
            if (item.getVariantId() != null) {
                matchedVariant = garmentVariantRepository.findById(item.getVariantId())
                        .filter(v -> v.getEvent() != null && event.getId().equals(v.getEvent().getId()))
                        .orElse(null);
            }
            if (matchedVariant == null && item.getColor() != null && !item.getColor().trim().isEmpty()) {
                matchedVariant = garmentVariantRepository
                        .findByEventIdAndColorNameIgnoreCase(event.getId(), item.getColor().trim())
                        .orElse(null);
            }
            if (matchedVariant != null && matchedVariant.getStockUnits() != null && matchedVariant.getStockUnits() < qty) {
                return ResponseEntity.badRequest().body(fail(response,
                        "Insufficient stock for '" + event.getEventName() + "' (" + matchedVariant.getColorName() + "). Only "
                                + matchedVariant.getStockUnits() + " left in this shade."));
            }

            double unitPrice = (matchedVariant != null && matchedVariant.getPrice() != null && matchedVariant.getPrice() > 0)
                    ? matchedVariant.getPrice()
                    : (event.getPrice() != null ? event.getPrice() : 0.0);

            calculatedSubtotal += unitPrice * qty;
            lineEvents.add(event);
            lineVariants.add(matchedVariant);
            lineQty.add(qty);
            lineUnitPrices.add(unitPrice);
        }

        double discount = 0.0;
        if (request.getCouponCode() != null && !request.getCouponCode().trim().isEmpty()) {
            Map<String, Object> couponResult = couponService.validateAndCalculate(request.getCouponCode(), calculatedSubtotal);
            if (Boolean.TRUE.equals(couponResult.get("valid")) && couponResult.get("discountAmount") instanceof Number n) {
                discount = n.doubleValue();
            }
        }
        double deliveryFee = deliveryService.calculateDeliveryFee(request.getProvince(), request.getDistrict(), calculatedSubtotal);
        String deliverySpeed = request.getDeliverySpeed() != null ? request.getDeliverySpeed().trim().toUpperCase() : "STANDARD";
        if ("EXPRESS".equals(deliverySpeed)) {
            deliveryFee += 450.0;
        }
        double finalGrandTotal = Math.round(Math.max(0, calculatedSubtotal - discount + deliveryFee) * 100.0) / 100.0;
        String estimatedDeliveryDate = "EXPRESS".equals(deliverySpeed)
                ? "Priority Express (Next Business Day)"
                : deliveryService.calculateEstimatedDeliveryDate(request.getProvince(), request.getDistrict());

        String orderStatus;
        String paymentStatus;
        String deliveryStatus;
        String storedPaymentRef;
        String provider;
        String externalReference = null;
        String gatewayPaymentId = null;
        String safeReceiptUrl = null;
        boolean requiresPayHereRedirect = false;

        if ("COD".equals(pMethod)) {
            paymentStatus = PaymentStatus.PENDING.name();
            orderStatus = "CONFIRMED";
            deliveryStatus = "Confirmed";
            provider = "INTERNAL";
            storedPaymentRef = "CASH_ON_DELIVERY";
        } else if ("BANK_TRANSFER".equals(pMethod)) {
            String bankRef = request.getPaymentReference() != null ? request.getPaymentReference().trim() : "";
            String uploadedUrl = request.getReceiptFileUrl() != null ? request.getReceiptFileUrl().trim() : "";
            if (!uploadedUrl.isEmpty() && uploadedUrl.startsWith("/api/payments/receipts/")) {
                safeReceiptUrl = uploadedUrl;
            } else if (!uploadedUrl.isEmpty() && uploadedUrl.startsWith("/uploads/receipts/")) {
                safeReceiptUrl = "/api/payments/receipts/" + uploadedUrl.substring("/uploads/receipts/".length());
            }
            if (bankRef.isEmpty() && safeReceiptUrl == null) {
                return ResponseEntity.badRequest().body(fail(response,
                        "Please enter your Bank Transfer / CEFT Reference Number or upload your deposit receipt slip."));
            }
            paymentStatus = PaymentStatus.PENDING_VERIFICATION.name();
            orderStatus = "CONFIRMED";
            deliveryStatus = "Pending";
            provider = "BANK";
            externalReference = !bankRef.isEmpty() ? trimOrDefault(bankRef, "RECEIPT_UPLOADED", 120) : "RECEIPT_UPLOADED";
            storedPaymentRef = "BANK_REF:" + externalReference;
        } else {
            // Online card payment: prefer official PayHere Checkout API when enabled & configured
            if (payHereService != null && payHereService.isEnabledAndConfigured()) {
                pMethod = "PAYHERE_CARD";
                paymentStatus = PaymentStatus.PENDING.name();
                orderStatus = "PENDING";
                deliveryStatus = "Pending";
                provider = "PAYHERE";
                storedPaymentRef = "PAYHERE_PENDING";
                requiresPayHereRedirect = true;
            } else if (gatewayVerifier.isConfigured()) {
                String gatewayTxn = gatewayVerifier.verify(request.getPaymentReference(), finalGrandTotal);
                if (gatewayTxn == null) {
                    return ResponseEntity.badRequest().body(fail(response,
                            "Card payment could not be verified: the gateway confirmation signature is missing or invalid."));
                }
                pMethod = "CARD";
                paymentStatus = PaymentStatus.PAID.name();
                orderStatus = "CONFIRMED";
                deliveryStatus = "Confirmed";
                provider = "GATEWAY";
                gatewayPaymentId = gatewayTxn;
                storedPaymentRef = "GATEWAY_TXN:" + gatewayTxn;
            } else {
                return ResponseEntity.badRequest().body(fail(response,
                        "Online card payment (PayHere) is currently awaiting merchant credentials on this server. "
                                + "LUNVA never simulates card payments or stores raw card numbers/CVVs. Please choose Cash on Delivery or Direct Bank Transfer."));
            }
        }

        String trackingRef = "LNV-" + randomCode(10);
        String customerEmail = request.getEmail().trim().toLowerCase();

        // Pass 2: persist order lines and reserve product + variant stock atomically
        List<Long> bookingIds = new ArrayList<>();
        Order primaryBooking = null;
        List<CheckoutItemDto> items = request.getItems();
        for (int i = 0; i < items.size(); i++) {
            CheckoutItemDto item = items.get(i);
            Product event = lineEvents.get(i);
            GarmentVariant variant = lineVariants.get(i);
            int qty = lineQty.get(i);
            double unitPrice = lineUnitPrices.get(i);

            inventoryAuditService.deductStock(
                    event, variant, qty,
                    "ONLINE_SALE", "ONLINE", trackingRef,
                    customerEmail,
                    "Online storefront checkout — " + trimOrDefault(item.getSize(), "M", 20) + " / "
                            + trimOrDefault(variant != null ? variant.getColorName() : item.getColor(), "Signature", 40)
            );

            Order booking = new Order();
            booking.setBookingName(trimOrDefault(request.getFullName(), "LUNVA Client", 120));
            booking.setNumberOfSeats(qty);
            booking.setEvent(event);
            booking.setBookingDate(LocalDateTime.now());
            booking.setStatus(orderStatus);
            booking.setPaymentStatus(paymentStatus);
            booking.setOrderChannel("ONLINE");
            booking.setCustomerEmail(customerEmail);
            booking.setCustomerPhone(trimOrDefault(request.getPhone(), "", 40));
            booking.setShippingAddress(trimOrDefault(request.getAddress(), "", 500));
            booking.setCity(trimOrDefault(request.getCity(), "Colombo", 80));
            booking.setDistrict(trimOrDefault(request.getDistrict(), "Colombo", 80));
            booking.setProvince(trimOrDefault(request.getProvince(), "Western Province", 80));
            booking.setPostalCode(trimOrDefault(request.getPostalCode(), "", 20));
            booking.setSelectedSize(trimOrDefault(item.getSize(), "M", 20));
            booking.setSelectedColor(trimOrDefault(variant != null ? variant.getColorName() : item.getColor(), "Signature", 40));
            booking.setDeliveryStatus(deliveryStatus);
            booking.setEstimatedDeliveryDate(estimatedDeliveryDate);
            booking.setTrackingNumber(trackingRef);
            booking.setPaymentMethod(pMethod);
            booking.setCouponCode(request.getCouponCode());
            booking.setTotalAmount(unitPrice * qty);

            Order saved = bookingRepository.save(booking);
            bookingIds.add(saved.getId());
            if (primaryBooking == null) {
                primaryBooking = saved;
            }
        }

        primaryBooking.setDiscountAmount(discount);
        primaryBooking.setDeliveryFee(deliveryFee);
        primaryBooking.setTotalAmount(finalGrandTotal);
        bookingRepository.save(primaryBooking);

        // Record Payment Entity (NEVER stores raw card numbers, expiry dates, or CVVs)
        LocalDateTime now = LocalDateTime.now();
        Payment payment = new Payment();
        payment.setAmount(finalGrandTotal);
        payment.setBooking(primaryBooking);
        payment.setPaymentDate(now);
        payment.setUpdatedAt(now);
        payment.setPaymentStatus(paymentStatus);
        payment.setPaymentMethod(pMethod);
        payment.setPaymentChannel("ONLINE");
        payment.setProvider(provider);
        payment.setCurrency("LKR");
        payment.setTransactionId("TXN-" + System.currentTimeMillis() + "-" + randomCode(6));
        payment.setGatewayPaymentId(gatewayPaymentId);
        payment.setExternalReference(externalReference);
        payment.setReceiptFileUrl(safeReceiptUrl);
        payment.setIdempotencyKey(!idempotencyKey.isEmpty() ? idempotencyKey : ("ONLINE-" + trackingRef));
        payment.setPaymentReference(storedPaymentRef);
        payment.setCardHolderName(trimOrDefault(request.getFullName(), "LUNVA CLIENT", 120).toUpperCase());
        if (PaymentStatus.PAID.name().equals(paymentStatus)) {
            payment.setVerifiedBy("GATEWAY_HMAC");
            payment.setVerifiedAt(now);
        }
        Payment savedPayment = paymentRepository.save(payment);

        // Append immutable audit log entry in payment_transactions
        paymentService.recordTransaction(
                savedPayment, primaryBooking, trackingRef, "ONLINE", pMethod, provider,
                requiresPayHereRedirect ? "PAYHERE_CHECKOUT_INITIATED" : "ORDER_PAYMENT_CREATED",
                null, paymentStatus, finalGrandTotal,
                gatewayPaymentId, externalReference, safeReceiptUrl,
                null, PaymentStatus.PAID.name().equals(paymentStatus) ? Boolean.TRUE : null,
                savedPayment.getIdempotencyKey() + ":CREATE",
                customerEmail, null,
                requiresPayHereRedirect
                        ? "PayHere " + (payHereService.isSandbox() ? "Sandbox" : "Live") + " checkout hash generated on backend."
                        : ("Online checkout created via " + pMethod + " (" + paymentStatus + ").")
        );

        // This browser session may view/settle the orders it just created (guest checkout)
        orderAccess.grant(session, bookingIds);

        // Record initial status milestone in OrderStatusHistory
        String milestoneNote = switch (pMethod) {
            case "PAYHERE_CARD" -> "Order reserved. Awaiting PayHere server-side payment confirmation.";
            case "BANK_TRANSFER" -> "Bank transfer details submitted (" + externalReference + "). Pending LUNVA account verification.";
            default -> "Order confirmed via Cash on Delivery. Payment pending collection at delivery.";
        };
        deliveryService.recordStatusChange(
                primaryBooking,
                deliveryStatus,
                "LUNVA Colombo Store",
                milestoneNote,
                "Customer Checkout"
        );

        String msg = switch (pMethod) {
            case "PAYHERE_CARD" -> "Redirecting you to PayHere Secure Checkout for order " + trackingRef + ".";
            case "BANK_TRANSFER" -> "Order " + trackingRef + " recorded. Payment status is PENDING VERIFICATION until an administrator confirms your bank deposit.";
            default -> "Order " + trackingRef + " confirmed for Cash on Delivery. Payment status remains PENDING until collected.";
        };

        response.setSuccess(true);
        response.setMessage(msg);
        response.setOrderReference(trackingRef);
        response.setPrimaryBookingId(primaryBooking.getId());
        response.setPaymentId(savedPayment.getId());
        response.setBookingIds(bookingIds);
        response.setSubtotal(calculatedSubtotal);
        response.setDiscountAmount(discount);
        response.setDeliveryFee(deliveryFee);
        response.setGrandTotal(finalGrandTotal);
        response.setPaymentMethod(pMethod);
        response.setPaymentStatus(paymentStatus);
        response.setDeliveryStatus(deliveryStatus);
        response.setTrackingNumber(trackingRef);

        if (requiresPayHereRedirect && payHereService != null) {
            String firstItemName = !lineEvents.isEmpty() ? lineEvents.get(0).getEventName() : "LUNVA Garment";
            String itemsSummary = lineEvents.size() > 1
                    ? (firstItemName + " +" + (lineEvents.size() - 1) + " more")
                    : firstItemName;
            Map<String, String> phPayload = payHereService.buildCheckoutFormPayload(
                    primaryBooking, trackingRef, finalGrandTotal, itemsSummary);
            response.setRequiresRedirect(true);
            response.setPayhereCheckoutUrl(payHereService.getCheckoutEndpoint());
            response.setPayhereSandbox(payHereService.isSandbox());
            response.setPayhereParams(phPayload);
        }

        if (!idempotencyKey.isEmpty()) {
            RECENT_CHECKOUT_RESPONSES.put(idempotencyKey, response);
        }

        return ResponseEntity.ok(response);
    }

    private static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return null;
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        String visible = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
        return visible + "***" + email.substring(at);
    }

    /**
     * Order Tracking endpoint.
     * Lookup is by the unguessable tracking reference; numeric order IDs are only accepted for the order's owner
     * (prevents enumerating /api/orders/track/1, /2, /3 ... to harvest customer data).
     */
    @GetMapping("/orders/track/{trackingRef}")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> trackOrder(
            @PathVariable String trackingRef,
            @RequestParam(required = false) String email,
            HttpSession session) {
        String ref = trackingRef != null ? trackingRef.trim() : "";
        String suppliedEmail = email != null ? email.trim() : "";
        Order found = null;
        for (Order b : bookingRepository.findAllWithEvent()) {
            if (b.getTrackingNumber() != null && ref.equalsIgnoreCase(b.getTrackingNumber())) {
                found = b;
                break;
            }
            boolean emailVerified = !suppliedEmail.isEmpty() && b.getCustomerEmail() != null
                    && b.getCustomerEmail().equalsIgnoreCase(suppliedEmail);
            if (ref.equals(String.valueOf(b.getId())) && (orderAccess.canAccess(session, b) || emailVerified)) {
                found = b;
                break;
            }
        }

        if (found == null) {
            Map<String, Object> err = new HashMap<>();
            err.put("found", false);
            err.put("message", "No order found with reference: " + ref);
            return ResponseEntity.status(404).body(err);
        }

        boolean emailMatchesOwner = !suppliedEmail.isEmpty() && found.getCustomerEmail() != null
                && found.getCustomerEmail().equalsIgnoreCase(suppliedEmail);
        boolean owner = orderAccess.canAccess(session, found) || emailMatchesOwner;
        Map<String, Object> res = new HashMap<>();
        res.put("found", true);
        res.put("orderId", found.getId());
        res.put("trackingNumber", found.getTrackingNumber() != null ? found.getTrackingNumber() : "LNV-" + found.getId());
        res.put("customerName", found.getBookingName());
        res.put("email", owner ? found.getCustomerEmail() : maskEmail(found.getCustomerEmail()));
        res.put("orderDate", found.getBookingDate());
        res.put("deliveryStatus", found.getDeliveryStatus() != null ? found.getDeliveryStatus() : "In Atelier");
        res.put("paymentMethod", found.getPaymentMethod());
        Optional<Payment> payOpt = paymentRepository.findByBooking(found);
        res.put("paymentStatus", payOpt.map(Payment::getNormalizedStatus)
                .orElse(found.getPaymentStatus() != null ? PaymentStatus.normalize(found.getPaymentStatus()).name() : "PENDING"));
        res.put("totalAmount", found.getTotalAmount());
        res.put("destination", (found.getCity() != null ? found.getCity() : "") + ", " + (found.getDistrict() != null ? found.getDistrict() : "Sri Lanka"));
        res.put("garmentName", found.getEvent() != null ? found.getEvent().getEventName() : "Luxury Garment");
        res.put("selectedSize", found.getSelectedSize());
        res.put("selectedColor", found.getSelectedColor());
        res.put("quantity", found.getNumberOfSeats());
        res.put("province", found.getProvince() != null ? found.getProvince() : "Western Province");
        res.put("city", found.getCity() != null ? found.getCity() : "Colombo");
        res.put("district", found.getDistrict() != null ? found.getDistrict() : "Colombo");
        res.put("postalCode", found.getPostalCode() != null ? found.getPostalCode() : "");
        res.put("shippingAddress", owner ? found.getShippingAddress() : maskAddress(found.getShippingAddress()));
        res.put("phone", owner ? found.getCustomerPhone() : maskPhone(found.getCustomerPhone()));
        res.put("courierName", found.getCourierName() != null ? found.getCourierName() : "LUNVA Priority Courier");
        res.put("courierTrackingUrl", found.getCourierTrackingUrl());
        res.put("estimatedDeliveryDate", found.getEstimatedDeliveryDate() != null ? found.getEstimatedDeliveryDate() : "1-2 Business Days");
        res.put("deliveryNotes", found.getDeliveryNotes());
        res.put("returnStatus", found.getReturnStatus() != null ? found.getReturnStatus() : "NONE");
        res.put("deliveryFee", found.getDeliveryFee() != null ? found.getDeliveryFee() : 0.0);
        res.put("discountAmount", found.getDiscountAmount() != null ? found.getDiscountAmount() : 0.0);

        // Audit timeline history
        res.put("history", deliveryService.getOrderHistory(found.getId()));
        if (owner) {
            res.put("notifications", deliveryService.getOrderNotifications(found.getId()));
        }

        // Multi-item order lines
        List<Map<String, Object>> itemsList = new ArrayList<>();
        if (found.getTrackingNumber() != null) {
            for (Order sibling : bookingRepository.findAllWithEvent()) {
                if (found.getTrackingNumber().equalsIgnoreCase(sibling.getTrackingNumber())) {
                    Map<String, Object> it = new HashMap<>();
                    it.put("id", sibling.getId());
                    it.put("garmentName", sibling.getEvent() != null ? sibling.getEvent().getEventName() : "Haute Garment");
                    it.put("size", sibling.getSelectedSize());
                    it.put("color", sibling.getSelectedColor());
                    it.put("quantity", sibling.getNumberOfSeats());
                    it.put("price", sibling.getEvent() != null ? sibling.getEvent().getPrice() : 0.0);
                    it.put("imageUrl", sibling.getEvent() != null ? sibling.getEvent().getDisplayImageUrl() : "/images/lunva-image-required.svg");
                    itemsList.add(it);
                }
            }
        }
        res.put("items", itemsList);

        return ResponseEntity.ok(res);
    }

    private String maskAddress(String addr) {
        if (addr == null || addr.length() <= 8) return "••••••••";
        return addr.substring(0, 4) + "••••••••" + addr.substring(addr.length() - 4);
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() <= 4) return "••••••••";
        return phone.substring(0, 3) + "••••" + phone.substring(phone.length() - 2);
    }

    /**
     * Sri Lankan delivery fee & timeline calculation API
     */
    @RequestMapping(value = "/delivery/calculate", method = {RequestMethod.GET, RequestMethod.POST})
    public ResponseEntity<Map<String, Object>> calculateDelivery(
            @RequestParam(required = false) String province,
            @RequestParam(required = false) String district,
            @RequestParam(defaultValue = "0") double subtotal,
            @RequestBody(required = false) Map<String, Object> body) {
        String p = (province != null && !province.trim().isEmpty()) ? province : (body != null && body.get("province") != null ? String.valueOf(body.get("province")) : "Western Province");
        String d = (district != null && !district.trim().isEmpty()) ? district : (body != null && body.get("district") != null ? String.valueOf(body.get("district")) : "Colombo");
        double s = subtotal > 0 ? subtotal : (body != null && body.get("subtotal") != null ? Double.parseDouble(String.valueOf(body.get("subtotal"))) : 0.0);

        DeliverySetting settings = deliveryService.getSettings();
        double fee = deliveryService.calculateDeliveryFee(p, d, s);
        String estDate = deliveryService.calculateEstimatedDeliveryDate(p, d);
        boolean isFree = fee == 0.0;

        Map<String, Object> resp = new HashMap<>();
        resp.put("fee", fee);
        resp.put("isFree", isFree);
        resp.put("freeThreshold", settings.getFreeDeliveryThreshold());
        resp.put("amountNeededForFree", Math.max(0, settings.getFreeDeliveryThreshold() - s));
        resp.put("estimatedDeliveryDate", estDate);
        resp.put("colomboDays", settings.getColomboDeliveryDays());
        resp.put("outstationDays", settings.getOutstationDeliveryDays());
        resp.put("codEnabled", settings.getCodEnabled());
        resp.put("bankTransferEnabled", settings.getBankTransferEnabled());
        resp.put("cardGatewayConfigured", gatewayVerifier != null && gatewayVerifier.isConfigured());
        resp.put("bankName", settings.getBankName());
        resp.put("bankAccountName", settings.getBankAccountName());
        resp.put("bankAccountNumber", settings.getBankAccountNumber());
        resp.put("bankBranch", settings.getBankBranch());
        resp.put("supportedCouriers", settings.getSupportedCouriers());
        return ResponseEntity.ok(resp);
    }

    /**
     * Client Return or Exchange Request Submission
     */
    @PostMapping("/orders/{bookingId}/return-exchange")
    public ResponseEntity<Map<String, Object>> submitReturnExchange(
            @PathVariable Long bookingId,
            @RequestBody Map<String, String> body,
            HttpSession session) {
        Optional<Order> opt = bookingRepository.findById(bookingId);
        if (opt.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "Order not found"));
        }
        Order b = opt.get();
        if (!orderAccess.canAccess(session, b)) {
            return ResponseEntity.status(403).body(Map.of("success", false, "message", "Unauthorized to request return for this order"));
        }

        String type = body.getOrDefault("type", "RETURN");
        String reason = body.getOrDefault("reason", "Size adjustment");
        String preferredItem = body.getOrDefault("preferredItem", "");
        String comments = body.getOrDefault("comments", "");

        ReturnExchangeRequest req = deliveryService.submitReturnExchange(
                b.getId(),
                b.getTrackingNumber() != null ? b.getTrackingNumber() : "LNV-" + b.getId(),
                b.getCustomerEmail(),
                type,
                reason,
                preferredItem,
                comments
        );

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", type + " request logged. Our concierge will review within 24 hours.");
        res.put("requestId", req.getId());
        return ResponseEntity.ok(res);
    }

    /**
     * Admin Order Logistics Update (Status, Courier, Waybill, Genuine Tracking Link, Notes)
     */
    @PostMapping("/admin/orders/{bookingId}/update-delivery")
    public ResponseEntity<Map<String, Object>> adminUpdateDelivery(
            @PathVariable Long bookingId,
            @RequestBody Map<String, String> body) {
        Optional<Order> opt = bookingRepository.findById(bookingId);
        if (opt.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", "Order not found"));
        }
        Order b = opt.get();

        String newStatus = body.get("deliveryStatus");
        String courier = body.get("courierName");
        String trackingNum = body.get("trackingNumber");
        String customUrl = body.get("courierTrackingUrl");
        String notes = body.get("notes");
        String location = body.getOrDefault("location", "LUNVA Colombo Logistics Hub");

        if (courier != null && !courier.trim().isEmpty()) {
            b.setCourierName(courier.trim());
        }
        if (trackingNum != null && !trackingNum.trim().isEmpty()) {
            b.setTrackingNumber(trackingNum.trim());
        }
        
        // Resolve or override courier tracking URL
        if (customUrl != null && !customUrl.trim().isEmpty()) {
            b.setCourierTrackingUrl(customUrl.trim());
        } else if (b.getCourierName() != null && b.getTrackingNumber() != null) {
            String resolved = deliveryService.resolveCourierTrackingUrl(b.getCourierName(), b.getTrackingNumber());
            if (resolved != null) {
                b.setCourierTrackingUrl(resolved);
            }
        }

        if (notes != null) {
            b.setDeliveryNotes(notes);
        }

        bookingRepository.save(b);

        if (newStatus != null && !newStatus.trim().isEmpty()) {
            deliveryService.recordStatusChange(b, newStatus.trim(), location, notes, "Admin Concierge");
        }

        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Order delivery status updated successfully");
        res.put("courierTrackingUrl", b.getCourierTrackingUrl());
        return ResponseEntity.ok(res);
    }

    /**
     * Admin Delivery Settings API
     */
    @GetMapping("/admin/delivery/settings")
    public ResponseEntity<DeliverySetting> getAdminDeliverySettings() {
        return ResponseEntity.ok(deliveryService.getSettings());
    }

    @PostMapping("/admin/delivery/settings")
    public ResponseEntity<DeliverySetting> updateAdminDeliverySettings(@RequestBody DeliverySetting settings) {
        return ResponseEntity.ok(deliveryService.updateSettings(settings));
    }

    /**
     * Admin Returns & Exchanges API
     */
    @GetMapping("/admin/returns")
    public ResponseEntity<List<ReturnExchangeRequest>> getAdminReturns() {
        return ResponseEntity.ok(deliveryService.getAllReturnRequests());
    }

    @PostMapping("/admin/returns/{requestId}/status")
    public ResponseEntity<ReturnExchangeRequest> updateAdminReturnStatus(
            @PathVariable Long requestId,
            @RequestBody Map<String, String> body) {
        String status = body.getOrDefault("status", "APPROVED");
        String notes = body.getOrDefault("adminNotes", "");
        return ResponseEntity.ok(deliveryService.updateReturnStatus(requestId, status, notes));
    }

    private static Long parseId(Object raw) {
        if (raw == null) return null;
        try {
            String s = raw.toString().trim();
            return s.isEmpty() || "null".equals(s) ? null : Long.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Real persisted Newsletter Subscription (stored in NotificationLog table, never a fake client-side stub)
     */
    @PostMapping("/newsletter/subscribe")
    public ResponseEntity<Map<String, Object>> subscribeNewsletter(@RequestBody Map<String, String> body) {
        String email = body != null && body.get("email") != null ? body.get("email").trim().toLowerCase() : "";
        Map<String, Object> res = new HashMap<>();
        if (email.isEmpty() || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            res.put("success", false);
            res.put("message", "Please provide a valid email address.");
            return ResponseEntity.badRequest().body(res);
        }

        String ref = "NWS-" + randomCode(8);
        NotificationLog log = new NotificationLog(
                0L,
                email,
                "NEWSLETTER",
                ref,
                "Subscribed to LUNVA Private Salon newsletter & seasonal capsule invitations.",
                "SUBSCRIBED"
        );
        notificationLogRepository.save(log);

        res.put("success", true);
        res.put("referenceId", ref);
        res.put("message", "Thank you. " + email + " is now registered for LUNVA Private Salon invitations (" + ref + ").");
        return ResponseEntity.ok(res);
    }

    /**
     * Real persisted Atelier Concierge Inquiry (stored in NotificationLog table with verifiable reference ticket)
     */
    @PostMapping("/concierge/inquiry")
    public ResponseEntity<Map<String, Object>> submitConciergeInquiry(@RequestBody Map<String, String> body) {
        String fullName = body != null ? trimOrDefault(body.get("fullName"), "", 120) : "";
        String email = body != null && body.get("email") != null ? body.get("email").trim().toLowerCase() : "";
        String phone = body != null ? trimOrDefault(body.get("phone"), "N/A", 40) : "N/A";
        String category = body != null ? trimOrDefault(body.get("category"), "All", 60) : "All";
        String message = body != null ? trimOrDefault(body.get("message"), "", 800) : "";

        Map<String, Object> res = new HashMap<>();
        if (fullName.isEmpty() || email.isEmpty() || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$") || message.isEmpty()) {
            res.put("success", false);
            res.put("message", "Please provide your full name, a valid email address, and your inquiry message.");
            return ResponseEntity.badRequest().body(res);
        }

        String ticketRef = "INQ-" + randomCode(8);
        NotificationLog log = new NotificationLog(
                0L,
                email,
                "CONCIERGE_INQUIRY",
                ticketRef,
                "[" + category + "] From " + fullName + " (" + phone + "): " + message,
                "LOGGED"
        );
        notificationLogRepository.save(log);

        res.put("success", true);
        res.put("referenceId", ticketRef);
        res.put("message", "Thank you, " + fullName + ". Your concierge inquiry has been recorded with our Colombo 07 team.");
        return ResponseEntity.ok(res);
    }
}
