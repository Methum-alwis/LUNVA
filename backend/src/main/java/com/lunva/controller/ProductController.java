package com.lunva.controller;

import com.lunva.entity.Category;
import com.lunva.entity.Product;
import com.lunva.entity.User;
import com.lunva.repository.ProductRepository;
import com.lunva.service.CategoryService;
import com.lunva.service.ProductService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@Controller
public class ProductController {
    
    @Autowired
    private ProductRepository eventRepository;
    
    @Autowired
    private ProductService eventService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private com.lunva.service.GarmentVariantService variantService;

    @Autowired
    private com.lunva.service.ProductImageService productImageService;

    @Autowired
    private com.lunva.service.PaymentGatewayVerifier paymentGatewayVerifier;

    @Autowired(required = false)
    private com.lunva.service.PayHereService payHereService;

    @Autowired(required = false)
    private com.lunva.service.DeliveryService deliveryService;

    @Autowired(required = false)
    private com.lunva.service.SavedPaymentMethodService savedCardService;
    
    @GetMapping({"/events", "/products", "/collections"})
    public String getAllEvents(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) String searchTerm,
            @RequestParam(required = false) Double minPrice,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(required = false) String color,
            @RequestParam(required = false) String size,
            @RequestParam(required = false) String fabric,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false, defaultValue = "false") Boolean inStockOnly,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "12") Integer pageSize,
            HttpSession session,
            Model model) {

        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);

        // Storefront strictly shows only PUBLISHED products with verified photography (unverified/draft items stay unpublished)
        List<Product> allEvents = eventRepository.findAll().stream()
                .filter(e -> e.isPublished() && !e.isNeedsImage())
                .collect(Collectors.toList());
        Map<Long, List<com.lunva.dto.GarmentVariantDto>> variantsByEventId = variantService.getAllVariantsGroupedByEventId();
        Map<Long, String> hoverImageByEventId = buildHoverImageMap(allEvents, variantsByEventId);
        Map<String, Long> categoryCounts = computeCategoryCounts(allEvents);

        List<Product> filtered = new ArrayList<>(allEvents);

        // Optional MEN / WOMEN / UNISEX division filter (UNISEX essentials & accessories appear in both MEN & WOMEN)
        String activeGender = (gender != null && !gender.trim().isEmpty() && !"ALL".equalsIgnoreCase(gender.trim()))
                ? gender.trim().toUpperCase()
                : "ALL";
        if (!"ALL".equals(activeGender)) {
            final String gf = activeGender;
            if ("MEN".equals(gf) || "WOMEN".equals(gf)) {
                filtered = filtered.stream()
                        .filter(e -> gf.equalsIgnoreCase(e.getGender()) || "UNISEX".equalsIgnoreCase(e.getGender()))
                        .collect(Collectors.toList());
            } else {
                filtered = filtered.stream()
                        .filter(e -> gf.equalsIgnoreCase(e.getGender()))
                        .collect(Collectors.toList());
            }
        }

        // Normalize category filter across the 10 canonical departments + 3 dynamic collections (legacy aliases supported)
        String rawCat = category != null && !category.trim().isEmpty() ? category.trim() : eventType;
        String normalizedCategory = (rawCat != null && !rawCat.trim().isEmpty())
                ? CategoryService.normalizeCategoryName(rawCat)
                : "All";
        if (normalizedCategory == null || normalizedCategory.isBlank()) {
            normalizedCategory = "All";
        }

        if (!"All".equalsIgnoreCase(normalizedCategory)) {
            final String catFilter = normalizedCategory;
            filtered = filtered.stream()
                .filter(e -> matchesCategory(e, catFilter))
                .collect(Collectors.toList());
        }

        // Search term filter
        if (searchTerm != null && !searchTerm.trim().isEmpty()) {
            final String term = searchTerm.trim().toLowerCase();
            filtered = filtered.stream()
                .filter(e -> (e.getEventName() != null && e.getEventName().toLowerCase().contains(term))
                          || (e.getDescription() != null && e.getDescription().toLowerCase().contains(term))
                          || (e.getEventType() != null && e.getEventType().toLowerCase().contains(term))
                          || (e.getAvailableColors() != null && e.getAvailableColors().toLowerCase().contains(term)))
                .collect(Collectors.toList());
        }

        // Price range
        if (minPrice != null) {
            filtered = filtered.stream().filter(e -> e.getPrice() != null && e.getPrice() >= minPrice).collect(Collectors.toList());
        }
        if (maxPrice != null) {
            filtered = filtered.stream().filter(e -> e.getPrice() != null && e.getPrice() <= maxPrice).collect(Collectors.toList());
        }

        // Color filter (checks garment text, availableColors AND database GarmentVariant colourways)
        if (color != null && !color.trim().isEmpty() && !"all".equalsIgnoreCase(color)) {
            final String cLower = color.trim().toLowerCase();
            filtered = filtered.stream()
                .filter(e -> matchesColor(e, cLower, variantsByEventId.get(e.getId())))
                .collect(Collectors.toList());
        }

        // Size filter (checks explicit availableSizes + description fallback)
        if (size != null && !size.trim().isEmpty() && !"all".equalsIgnoreCase(size)) {
            final String sUpper = size.trim().toUpperCase();
            filtered = filtered.stream()
                .filter(e -> matchesSize(e, sUpper))
                .collect(Collectors.toList());
        }

        // Fabric/Material filter
        if (fabric != null && !fabric.trim().isEmpty() && !"all".equalsIgnoreCase(fabric)) {
            final String fLower = fabric.trim().toLowerCase();
            filtered = filtered.stream()
                .filter(e -> (e.getDescription() != null && e.getDescription().toLowerCase().contains(fLower))
                          || (e.getEventName() != null && e.getEventName().toLowerCase().contains(fLower)))
                .collect(Collectors.toList());
        }

        // Ready-to-Buy / Verified In-Stock filter (excludes Draft Previews & sold-out items)
        if (Boolean.TRUE.equals(inStockOnly)) {
            filtered = filtered.stream().filter(Product::isPurchasable).collect(Collectors.toList());
        }

        // Sorting
        if ("price_asc".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(Product::getPrice, Comparator.nullsLast(Double::compareTo)));
        } else if ("price_desc".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(Product::getPrice, Comparator.nullsFirst(Double::compareTo)).reversed());
        } else if ("newest".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(Product::getId, Comparator.nullsLast(Long::compareTo)).reversed());
        } else if ("popular".equalsIgnoreCase(sort) || "best_selling".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(Product::isDraft)
                    .thenComparing(Product::getBookedSeats, Comparator.nullsFirst(Integer::compareTo).reversed())
                    .thenComparing(Product::getPrice, Comparator.nullsLast(Double::compareTo).reversed()));
        } else {
            // Default curated view puts Published Verified pieces first, followed by clearly marked Draft Previews
            filtered.sort(Comparator.comparing(Product::isDraft)
                    .thenComparing(Product::isNeedsImage)
                    .thenComparing(Product::getId, Comparator.nullsLast(Long::compareTo).reversed()));
        }

        long verifiedFilteredCount = filtered.stream().filter(Product::isPublished).count();
        long draftFilteredCount = filtered.stream().filter(Product::isDraft).count();

        List<Category> categories = categoryService.getCanonicalMainCategories();

        // Server-side pagination preserving all filters and sorting
        int totalFiltered = filtered.size();
        int safePageSize = (pageSize != null && pageSize >= 4 && pageSize <= 48) ? pageSize : 12;
        int totalPages = Math.max(1, (int) Math.ceil((double) totalFiltered / safePageSize));
        int currentPage = (page != null && page >= 1) ? Math.min(page, totalPages) : 1;
        int fromIndex = (currentPage - 1) * safePageSize;
        int toIndex = Math.min(fromIndex + safePageSize, totalFiltered);
        List<Product> pagedEvents = (fromIndex < totalFiltered)
                ? filtered.subList(fromIndex, toIndex)
                : Collections.emptyList();

        List<Integer> pageNumbers = new ArrayList<>();
        for (int p = 1; p <= totalPages; p++) {
            pageNumbers.add(p);
        }

        model.addAttribute("events", pagedEvents);
        model.addAttribute("totalCount", totalFiltered);
        model.addAttribute("verifiedCount", verifiedFilteredCount);
        model.addAttribute("draftCount", draftFilteredCount);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("pageSize", safePageSize);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("pageNumbers", pageNumbers);
        model.addAttribute("pageStart", totalFiltered == 0 ? 0 : fromIndex + 1);
        model.addAttribute("pageEnd", toIndex);
        model.addAttribute("allCount", allEvents.size());
        model.addAttribute("categories", categories);
        model.addAttribute("canonicalCategories", CategoryService.CANONICAL_CATEGORIES);
        model.addAttribute("activeCategory", normalizedCategory);
        model.addAttribute("activeGender", activeGender);
        model.addAttribute("collectionMeta", resolveCollectionMeta(normalizedCategory));
        model.addAttribute("categoryCounts", categoryCounts);
        model.addAttribute("variantsByEventId", variantsByEventId);
        model.addAttribute("hoverImageByEventId", hoverImageByEventId);
        model.addAttribute("searchTerm", searchTerm != null ? searchTerm : "");
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("color", color);
        model.addAttribute("size", size);
        model.addAttribute("fabric", fabric);
        model.addAttribute("sort", sort != null ? sort : "featured");
        model.addAttribute("inStockOnly", inStockOnly);

        return "event_list";
    }
    
    @GetMapping({"/events/{id}", "/products/{id}"})
    public String getEventById(@PathVariable Long id, HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);

        Optional<Product> eventOpt = eventRepository.findById(id);
        if (eventOpt.isPresent()) {
            Product event = eventOpt.get();
            boolean isAdmin = user != null && ("ROLE_ADMIN".equalsIgnoreCase(user.getRole()) || "ADMIN".equalsIgnoreCase(user.getRole()));
            if ((event.isDraft() || event.isNeedsImage()) && !isAdmin) {
                return "redirect:/events";
            }
            model.addAttribute("event", event);

            List<com.lunva.dto.ProductImageDto> productImages = productImageService.getImagesForProduct(event.getId());
            model.addAttribute("productImages", productImages);
            List<com.lunva.dto.GarmentVariantDto> variants = variantService.getVariantDtosForEvent(event.getId());
            model.addAttribute("variants", variants);

            List<Product> allEvents = eventRepository.findAll().stream()
                    .filter(e -> e.isPublished() && !e.isNeedsImage())
                    .collect(Collectors.toList());
            Map<Long, List<com.lunva.dto.GarmentVariantDto>> variantsByEventId = variantService.getAllVariantsGroupedByEventId();

            // Related pieces from same canonical department (verified published pieces prioritized first)
            List<Product> related = allEvents.stream()
                .filter(e -> !e.getId().equals(event.getId()))
                .filter(e -> event.getEventType() == null || matchesCategory(e, event.getEventType()))
                .sorted(Comparator.comparing(Product::isDraft).thenComparing(Product::getId, Comparator.nullsLast(Long::compareTo).reversed()))
                .limit(4)
                .collect(Collectors.toList());

            if (related.size() < 4) {
                List<Product> additional = allEvents.stream()
                    .filter(e -> !e.getId().equals(event.getId()) && !related.contains(e) && e.isPublished())
                    .limit(4 - related.size())
                    .collect(Collectors.toList());
                related.addAll(additional);
            }

            // Complete the Look: complementary PUBLISHED pieces from distinct departments
            String currentType = CategoryService.normalizeCategoryName(event.getEventType());
            List<Product> completeTheLook = new ArrayList<>();
            Set<String> pickedTypes = new HashSet<>();
            if (currentType != null) pickedTypes.add(currentType.toLowerCase());

            for (Product candidate : allEvents) {
                if (completeTheLook.size() >= 3) break;
                if (candidate.getId().equals(event.getId()) || !candidate.isPurchasable()) continue;
                String candType = CategoryService.normalizeCategoryName(candidate.getEventType());
                String key = candType != null ? candType.toLowerCase() : "";
                if (!pickedTypes.contains(key)) {
                    completeTheLook.add(candidate);
                    pickedTypes.add(key);
                }
            }
            if (completeTheLook.size() < 3) {
                for (Product candidate : allEvents) {
                    if (completeTheLook.size() >= 3) break;
                    if (!candidate.getId().equals(event.getId()) && !completeTheLook.contains(candidate) && candidate.isPurchasable()) {
                        completeTheLook.add(candidate);
                    }
                }
            }

            double completeLookTotal = (event.getPrice() != null ? event.getPrice() : 0.0)
                    + completeTheLook.stream().mapToDouble(c -> c.getPrice() != null ? c.getPrice() : 0.0).sum();

            model.addAttribute("relatedPieces", related);
            model.addAttribute("completeTheLookPieces", completeTheLook);
            model.addAttribute("completeLookTotal", completeLookTotal);
            model.addAttribute("variantsByEventId", variantsByEventId);
            model.addAttribute("hoverImageByEventId", buildHoverImageMap(allEvents, variantsByEventId));
            model.addAttribute("categoryCounts", computeCategoryCounts(allEvents));
            model.addAttribute("allCount", allEvents.size());
            return "event_details";
        } else {
            return "redirect:/events";
        }
    }
    
    @GetMapping("/events/search")
    public String searchEvents(@RequestParam(required = false, defaultValue = "") String searchTerm,
                               HttpSession session, Model model) {
        return getAllEvents(null, null, null, searchTerm, null, null, null, null, null, null, false, 1, 12, session, model);
    }
    
    @GetMapping("/events/type/{eventType}")
    public String getEventsByType(@PathVariable String eventType, HttpSession session, Model model) {
        return getAllEvents(eventType, eventType, null, null, null, null, null, null, null, null, false, 1, 12, session, model);
    }
    
    @GetMapping("/cart")
    public String cartPage(HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);
        List<Product> allEvents = eventService.getAllEvents();
        model.addAttribute("categoryCounts", computeCategoryCounts(allEvents));
        return "cart";
    }

    @GetMapping({"/book", "/checkout"})
    public String bookEvents(HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);
        boolean payhereReady = payHereService != null && payHereService.isEnabledAndConfigured();
        boolean legacyGatewayReady = paymentGatewayVerifier != null && paymentGatewayVerifier.isConfigured();
        model.addAttribute("payhereConfigured", payhereReady);
        model.addAttribute("payhereSandbox", payHereService == null || payHereService.isSandbox());
        model.addAttribute("payhereMode", payHereService != null ? payHereService.getActiveMode() : "SANDBOX");
        model.addAttribute("payhereTokenizationAvailable", payHereService != null && payHereService.isTokenizationAvailable());
        model.addAttribute("payhereChargingEnabled", payHereService != null && payHereService.isSavedCardChargingEnabled());
        model.addAttribute("cardGatewayConfigured", payhereReady || legacyGatewayReady);
        model.addAttribute("savedCards", (user != null && user.getId() != null && savedCardService != null)
                ? savedCardService.getActiveCardsForUser(user.getId()) : Collections.emptyList());
        if (deliveryService != null) {
            model.addAttribute("deliverySettings", deliveryService.getSettings());
        }

        List<Product> events = eventService.getAllEvents().stream()
                .filter(Product::isPublished)
                .collect(Collectors.toList());
        model.addAttribute("events", events);
        return "book";
    }

    @GetMapping("/search")
    public String searchBookEvents(@RequestParam(required = false) String name, 
                                   @RequestParam(required = false) String location, 
                                   HttpSession session,
                                   Model model) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);

        List<Product> events;
        if (name != null && !name.trim().isEmpty()) {
            events = eventService.searchEventsByName(name);
        } else if (location != null && !location.trim().isEmpty()) {
            events = eventService.searchEventsByLocation(location);
        } else {
            events = eventService.getAllEvents();
        }
        
        model.addAttribute("events", events);
        model.addAttribute("searchName", name);
        model.addAttribute("searchLocation", location);
        return "book";
    }

    /**
     * Strict, accurate matching across the 10 canonical departments and 3 dynamic collections.
     * Supports legacy URL query aliases (Tops -> Tops & Blouses, Trousers -> Trousers & Pants, Denim -> Denim & Jeans).
     */
    public static boolean matchesCategory(Product e, String rawCategory) {
        if (rawCategory == null || rawCategory.trim().isEmpty() || "all".equalsIgnoreCase(rawCategory.trim())) {
            return true;
        }
        String normQuery = CategoryService.normalizeCategoryName(rawCategory);
        if (normQuery == null || "All".equalsIgnoreCase(normQuery)) {
            return true;
        }
        String normType = CategoryService.normalizeCategoryName(e.getEventType());
        String lowerQuery = normQuery.toLowerCase();

        // 1. Dynamic Collections (always strictly verified PUBLISHED stock)
        if ("best sellers".equals(lowerQuery)) {
            if (e.isDraft()) return false;
            return (e.getBookedSeats() != null && e.getBookedSeats() >= 14)
                    || (e.getPrice() != null && e.getPrice() >= 34000.0);
        }
        if ("sale".equals(lowerQuery)) {
            if (e.isDraft()) return false;
            return e.getPrice() != null && e.getPrice() <= 22500.0;
        }
        if ("new arrivals".equals(lowerQuery)) {
            if (e.isDraft()) return false;
            String name = e.getEventName() != null ? e.getEventName().toLowerCase() : "";
            return name.contains("trench coat") || name.contains("blazer")
                    || (e.getId() != null && e.getId() >= 15);
        }

        // 2. Canonical 10 Main Clothing Departments — strict match on normalized eventType
        if (normType != null && CategoryService.isCanonicalCategory(normType)) {
            return normType.equalsIgnoreCase(normQuery);
        }

        // 3. Fallback for any unmigrated custom eventType
        String rawType = e.getEventType() != null ? e.getEventType().trim().toLowerCase() : "";
        return rawType.equals(rawCategory.trim().toLowerCase());
    }

    public static Map<String, Long> computeCategoryCounts(List<Product> allEvents) {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("All", (long) allEvents.size());
        for (String cat : CategoryService.CANONICAL_CATEGORIES) {
            long c = allEvents.stream().filter(e -> matchesCategory(e, cat)).count();
            counts.put(cat, c);
        }
        for (String dyn : CategoryService.DYNAMIC_COLLECTIONS) {
            long c = allEvents.stream().filter(e -> matchesCategory(e, dyn)).count();
            counts.put(dyn, c);
        }
        // Backward-compatible keys for any template referencing legacy short labels
        counts.putIfAbsent("Tops", counts.getOrDefault("Tops & Blouses", 0L));
        counts.putIfAbsent("Trousers", counts.getOrDefault("Trousers & Pants", 0L));
        counts.putIfAbsent("Denim", counts.getOrDefault("Denim & Jeans", 0L));
        return counts;
    }

    public static Map<Long, String> buildHoverImageMap(List<Product> allEvents,
                                                       Map<Long, List<com.lunva.dto.GarmentVariantDto>> variantsByEventId) {
        Map<Long, String> map = new HashMap<>();
        for (Product e : allEvents) {
            if (e.getId() == null || e.isNeedsImage()) continue;
            String primaryNorm = com.lunva.service.ProductImageService.normalizeImageUrl(e.getImageUrl());
            if (primaryNorm.isEmpty()) continue;

            String candidate = null;
            if (e.getSecondaryImageUrl() != null && !e.getSecondaryImageUrl().isBlank()) {
                String secNorm = com.lunva.service.ProductImageService.normalizeImageUrl(e.getSecondaryImageUrl());
                if (!secNorm.equals(primaryNorm)) {
                    candidate = e.getSecondaryImageUrl().trim();
                }
            }
            if (candidate == null) {
                List<com.lunva.dto.GarmentVariantDto> vs = variantsByEventId.get(e.getId());
                if (vs != null && !vs.isEmpty()) {
                    com.lunva.dto.GarmentVariantDto def = vs.stream()
                            .filter(v -> Boolean.TRUE.equals(v.getIsDefault()))
                            .findFirst()
                            .orElse(vs.get(0));
                    if (def.getBackImageUrl() != null && !def.getBackImageUrl().isBlank()
                            && !com.lunva.service.ProductImageService.normalizeImageUrl(def.getBackImageUrl()).equals(primaryNorm)) {
                        candidate = def.getBackImageUrl();
                    } else if (def.getSideImageUrl() != null && !def.getSideImageUrl().isBlank()
                            && !com.lunva.service.ProductImageService.normalizeImageUrl(def.getSideImageUrl()).equals(primaryNorm)) {
                        candidate = def.getSideImageUrl();
                    } else {
                        for (com.lunva.dto.GarmentVariantDto alt : vs) {
                            if (alt.getFrontImageUrl() != null && !alt.getFrontImageUrl().isBlank()
                                    && !com.lunva.service.ProductImageService.normalizeImageUrl(alt.getFrontImageUrl()).equals(primaryNorm)) {
                                candidate = alt.getFrontImageUrl();
                                break;
                            }
                        }
                    }
                }
            }
            if (candidate != null) {
                map.put(e.getId(), candidate);
            }
        }
        return map;
    }

    private Map<String, String> resolveCollectionMeta(String category) {
        String key = category != null ? category.trim().toLowerCase() : "all";
        Map<String, String> meta = new HashMap<>();
        switch (key) {
            case "dresses", "dress" -> {
                meta.put("eyebrow", "Department 01 • Haute Silhouettes");
                meta.put("title", "Dresses");
                meta.put("subtitle", "Fluid Mulberry silk maxis, sculpted linen wrap midis, and architectural evening gowns cut for effortless movement.");
                meta.put("banner", "/images/hero/slide-1.jpg");
            }
            case "tops & blouses", "tops", "top", "blouses" -> {
                meta.put("eyebrow", "Department 02 • Silk, Knits & Tailored Layering");
                meta.put("title", "Tops & Blouses");
                meta.put("subtitle", "Pleated silk georgette blouses, alabaster sculpted tops, fine cashmere knits, and structured atelier tailoring.");
                meta.put("banner", "/images/hero/slide-3.jpg");
            }
            case "trousers & pants", "trousers", "trouser", "pants" -> {
                meta.put("eyebrow", "Department 03 • Precision Tailoring");
                meta.put("title", "Trousers & Pants");
                meta.put("subtitle", "High-waisted tropical wool, straight-fit tailored trousers, and breathable resort linen pants engineered for an elongated drape.");
                meta.put("banner", "https://images.unsplash.com/photo-1687825515654-23620796760c?auto=format&fit=crop&w=1400&q=85");
            }
            case "denim & jeans", "denim", "jeans" -> {
                meta.put("eyebrow", "Department 04 • Indigo & Selvedge");
                meta.put("title", "Denim & Jeans");
                meta.put("subtitle", "Shuttle-loomed Japanese raw selvedge indigo and relaxed everyday denim jeans that mould to the wearer over time.");
                meta.put("banner", "https://images.unsplash.com/photo-1714143136372-ddaf8b606da7?auto=format&fit=crop&w=1400&q=85");
            }
            case "co-ord sets", "co-ord", "co-ords" -> {
                meta.put("eyebrow", "Department 05 • Twin Ensembles");
                meta.put("title", "Co-ord Sets");
                meta.put("subtitle", "Harmonised two-piece resort silk sets and tailored linen ensembles designed to dress in one gesture.");
                meta.put("banner", "https://images.unsplash.com/photo-1584273143981-41c073dfe8f8?auto=format&fit=crop&w=1400&q=85");
            }
            case "skirts", "skirt" -> {
                meta.put("eyebrow", "Department 06 • Fluid Drape");
                meta.put("title", "Skirts");
                meta.put("subtitle", "Sunray-pleated champagne silk midis, broderie anglaise cottons, and architectural A-line skirts.");
                meta.put("banner", "https://images.unsplash.com/photo-1786641982527-f14ae5685e6e?auto=format&fit=crop&w=1400&q=85");
            }
            case "shorts", "short" -> {
                meta.put("eyebrow", "Department 07 • Resort Atelier");
                meta.put("title", "Shorts");
                meta.put("subtitle", "High-waist tailored resort linen shorts and Japanese selvedge denim shorts for coastal sophistication.");
                meta.put("banner", "https://images.unsplash.com/photo-1789110519985-b1bce47eb35d?auto=format&fit=crop&w=1400&q=85");
            }
            case "menswear", "men", "shirts" -> {
                meta.put("eyebrow", "Department 08 • Sartorial Homme");
                meta.put("title", "Menswear");
                meta.put("subtitle", "Merino wool suit jackets, unstructured chore coats, and breathable resort linen and crisp poplin oxford shirts.");
                meta.put("banner", "/images/hero/slide-2.jpg");
            }
            case "basics", "essentials" -> {
                meta.put("eyebrow", "Department 09 • Core Foundations");
                meta.put("title", "Basics");
                meta.put("subtitle", "Elevated 240 GSM organic Supima and mercerized cotton essentials forming the cornerstone of a modern wardrobe.");
                meta.put("banner", "/images/hero/slide-4.jpg");
            }
            case "accessories", "accessory" -> {
                meta.put("eyebrow", "Department 10 • Leather & Objects");
                meta.put("title", "Accessories");
                meta.put("subtitle", "Full-grain Italian calfskin bags, sculpted daily totes, artisan belts, acetate eyewear, and silk scarves.");
                meta.put("banner", "https://images.unsplash.com/photo-1760624294469-550753ec203a?auto=format&fit=crop&w=1400&q=85");
            }
            case "best sellers", "bestsellers" -> {
                meta.put("eyebrow", "Dynamic Collection • Clientele Icons");
                meta.put("title", "Best Sellers");
                meta.put("subtitle", "The most-coveted verified silhouettes requested by LUNVA private clients across Colombo and Sri Lanka.");
                meta.put("banner", "/images/hero/slide-5.jpg");
            }
            case "sale", "archive" -> {
                meta.put("eyebrow", "Dynamic Collection • Seasonal Archive");
                meta.put("title", "Seasonal Sale");
                meta.put("subtitle", "Select verified seasonal editions offered with private atelier reductions in limited final quantities.");
                meta.put("banner", "/images/hero/slide-4.jpg");
            }
            case "new arrivals", "new" -> {
                meta.put("eyebrow", "Dynamic Collection • Season 2026 Edit");
                meta.put("title", "New Arrivals");
                meta.put("subtitle", "Freshly unveiled verified silhouettes from our Colombo 07 atelier — sculpted silk gowns, pleated skirts, and crisp tailoring.");
                meta.put("banner", "/images/hero/slide-1.jpg");
            }
            default -> {
                meta.put("eyebrow", "LUNVA Ready-To-Wear • 10 Curated Departments");
                meta.put("title", "All Collections");
                meta.put("subtitle", "Explore the complete LUNVA wardrobe across 10 curated departments — Dresses, Tops & Blouses, Trousers & Pants, Denim & Jeans, Co-ord Sets, Skirts, Shorts, Menswear, Basics, and Accessories.");
                meta.put("banner", "/images/hero/slide-5.jpg");
            }
        }
        return meta;
    }

    private boolean matchesColor(Product e, String cLower, List<com.lunva.dto.GarmentVariantDto> variants) {
        StringBuilder sb = new StringBuilder();
        if (e.getEventName() != null) sb.append(e.getEventName()).append(' ');
        if (e.getDescription() != null) sb.append(e.getDescription()).append(' ');
        if (e.getEventType() != null) sb.append(e.getEventType()).append(' ');
        if (e.getAvailableColors() != null) sb.append(e.getAvailableColors()).append(' ');
        if (variants != null) {
            for (com.lunva.dto.GarmentVariantDto v : variants) {
                if (v.getColorName() != null) {
                    sb.append(v.getColorName()).append(' ');
                }
            }
        }
        String text = sb.toString().toLowerCase();
        if (text.contains(cLower)) return true;

        return switch (cLower) {
            case "ivory", "white", "cream", "ecru" ->
                text.contains("ivory") || text.contains("white") || text.contains("cream") || text.contains("ecru")
                || text.contains("alabaster") || text.contains("blanc") || text.contains("oatmeal") || text.contains("pearl") || text.contains("chalk");
            case "noir", "black", "charcoal" ->
                text.contains("noir") || text.contains("black") || text.contains("charcoal") || text.contains("obsidian") || text.contains("onyx") || text.contains("midnight");
            case "champagne", "gold", "beige", "sand", "camel" ->
                text.contains("champagne") || text.contains("gold") || text.contains("sand") || text.contains("beige")
                || text.contains("camel") || text.contains("cognac") || text.contains("ochre") || text.contains("taupe") || text.contains("saddle") || text.contains("chestnut");
            case "navy", "indigo", "blue" ->
                text.contains("navy") || text.contains("indigo") || text.contains("blue") || text.contains("denim") || text.contains("porcelain") || text.contains("cobalt");
            case "emerald", "green", "sage", "olive" ->
                text.contains("emerald") || text.contains("forest") || text.contains("green") || text.contains("sage") || text.contains("olive") || text.contains("celadon") || text.contains("khaki");
            case "crimson", "red", "terracotta", "rust" ->
                text.contains("crimson") || text.contains("rouge") || text.contains("terracotta") || text.contains("rust") || text.contains("red");
            case "amethyst", "purple" ->
                text.contains("amethyst") || text.contains("purple") || text.contains("plum");
            default -> false;
        };
    }

    private boolean matchesSize(Product e, String sUpper) {
        if (!e.isAvailable()) return false;
        List<String> sizes = e.getSizeList();
        for (String sz : sizes) {
            if (sz.equalsIgnoreCase(sUpper)) {
                return true;
            }
        }
        return false;
    }
}
