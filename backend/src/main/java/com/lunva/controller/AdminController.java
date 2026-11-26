package com.lunva.controller;

import com.lunva.entity.*;
import com.lunva.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;
import java.util.*;

@Controller
public class AdminController {
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private ProductService eventService;
    
    @Autowired
    private PaymentService paymentService;
    
    @Autowired
    private OrderService bookingService;

    @Autowired
    private CouponService couponService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private DeliveryService deliveryService;

    @Autowired
    private ProductImageService productImageService;

    @Autowired
    private ReportService reportService;

    @Autowired
    private InventoryAuditService inventoryAuditService;

    @Autowired
    private PosService posService;

    @Autowired
    private com.lunva.repository.StoreBannerRepository storeBannerRepository;

    @Autowired
    private com.lunva.repository.PaymentRepository paymentRepository;

    @Autowired
    private PaymentGatewayVerifier gatewayVerifier;

    @Autowired(required = false)
    private PayHereService payHereService;

    @ModelAttribute("adminStaff")
    public User populateAdminStaff(jakarta.servlet.http.HttpSession session,
                                   org.springframework.security.core.Authentication auth) {
        User u = (User) session.getAttribute("user");
        if (u != null && u.getId() != null) {
            return userService.findById(u.getId()).orElse(u);
        }
        if (auth != null && auth.getName() != null) {
            return userService.findByEmail(auth.getName()).orElse(null);
        }
        return null;
    }

    @GetMapping("/api/admin/search")
    @ResponseBody
    public ResponseEntity<?> globalAdminSearch(@RequestParam(required = false, defaultValue = "") String q) {
        String term = q != null ? q.trim().toLowerCase() : "";
        List<Map<String, Object>> products = eventService.getAllEvents().stream()
                .filter(e -> term.isEmpty()
                        || (e.getEventName() != null && e.getEventName().toLowerCase().contains(term))
                        || (e.getSku() != null && e.getSku().toLowerCase().contains(term))
                        || (e.getBarcode() != null && e.getBarcode().toLowerCase().contains(term))
                        || (e.getEventType() != null && e.getEventType().toLowerCase().contains(term)))
                .limit(5)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", e.getId());
                    m.put("name", e.getEventName());
                    m.put("sku", e.getSku());
                    m.put("category", e.getEventType());
                    m.put("price", e.getPrice());
                    m.put("stock", e.getAvailableSeats());
                    m.put("image", e.getDisplayImageUrl());
                    return m;
                })
                .toList();

        List<Map<String, Object>> orders = bookingService.getAllBookingsWithEvent().stream()
                .filter(b -> term.isEmpty()
                        || (b.getTrackingNumber() != null && b.getTrackingNumber().toLowerCase().contains(term))
                        || (b.getBookingName() != null && b.getBookingName().toLowerCase().contains(term))
                        || (b.getEventName() != null && b.getEventName().toLowerCase().contains(term)))
                .limit(4)
                .map(b -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", b.getId());
                    m.put("ref", b.getTrackingNumber() != null ? b.getTrackingNumber() : ("ORD-" + b.getId()));
                    m.put("customer", b.getBookingName());
                    m.put("channel", b.getOrderChannel());
                    m.put("amount", b.getTotalAmount() != null ? b.getTotalAmount() : 0.0);
                    return m;
                })
                .toList();

        List<Map<String, String>> allPages = List.of(
                Map.of("label", "Executive Overview", "url", "/admin-dashboard", "icon", "fa-gauge-high"),
                Map.of("label", "Products & Inventory", "url", "/admin-events", "icon", "fa-shirt"),
                Map.of("label", "Low-Stock Alerts", "url", "/admin-events?status=LOW_STOCK", "icon", "fa-boxes-stacked"),
                Map.of("label", "Categories", "url", "/admin-catalog", "icon", "fa-layer-group"),
                Map.of("label", "Discounts & Promo Codes", "url", "/admin-discounts", "icon", "fa-percent"),
                Map.of("label", "Orders & Returns", "url", "/admin-book", "icon", "fa-clipboard-list"),
                Map.of("label", "Customers", "url", "/admin-user?roleFilter=CUSTOMER", "icon", "fa-users"),
                Map.of("label", "Cashiers & Staff", "url", "/admin-user?roleFilter=CASHIER", "icon", "fa-user-tie"),
                Map.of("label", "Sales Reports", "url", "/admin-report.html", "icon", "fa-chart-line"),
                Map.of("label", "Store Settings", "url", "/admin-settings", "icon", "fa-sliders"),
                Map.of("label", "Open Cashier POS", "url", "/pos", "icon", "fa-cash-register")
        );
        List<Map<String, String>> matchedPages = allPages.stream()
                .filter(p -> term.isEmpty() || p.get("label").toLowerCase().contains(term))
                .limit(6)
                .toList();

        return ResponseEntity.ok(Map.of("products", products, "orders", orders, "pages", matchedPages));
    }

    @GetMapping("/api/admin/notifications")
    @ResponseBody
    public ResponseEntity<?> getAdminNotifications() {
        List<Map<String, Object>> items = new ArrayList<>();
        List<Product> lowStock = eventService.getAllEvents().stream()
                .filter(e -> e.isPublished() && e.getAvailableSeats() != null && e.getAvailableSeats() <= e.getLowStockThreshold())
                .sorted(Comparator.comparing(Product::getAvailableSeats, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        for (Product e : lowStock.stream().limit(4).toList()) {
            items.add(Map.of(
                    "severity", e.getAvailableSeats() == 0 ? "danger" : "warning",
                    "icon", "fa-triangle-exclamation",
                    "title", (e.getAvailableSeats() == 0 ? "Out of Stock: " : "Low Stock: ") + e.getEventName(),
                    "detail", e.getSku() + " • " + e.getAvailableSeats() + " units left (threshold " + e.getLowStockThreshold() + ")",
                    "url", "/admin-events?status=LOW_STOCK"
            ));
        }

        long pendingPayments = paymentService.getAllPayments().stream()
                .filter(p -> {
                    PaymentStatus st = PaymentStatus.normalize(p.getPaymentStatus());
                    return st == PaymentStatus.PENDING || st == PaymentStatus.PENDING_VERIFICATION;
                })
                .count();
        if (pendingPayments > 0) {
            items.add(Map.of(
                    "severity", "warning",
                    "icon", "fa-receipt",
                    "title", pendingPayments + " Payment(s) Awaiting Verification",
                    "detail", "Review pending COD or bank transfer settlements.",
                    "url", "/admin-pay"
            ));
        }

        long openShifts = posService.getAllShifts().stream()
                .filter(s -> "OPEN".equalsIgnoreCase(s.getStatus()))
                .count();
        if (openShifts > 0) {
            items.add(Map.of(
                    "severity", "info",
                    "icon", "fa-cash-register",
                    "title", openShifts + " Active Cashier POS Shift(s)",
                    "detail", "In-store register live and synced with MySQL stock.",
                    "url", "/admin-dashboard#cashierShiftsCard"
            ));
        }

        long pendingReturns = deliveryService.getAllReturnRequests().stream()
                .filter(r -> r.getStatus() != null && r.getStatus().equalsIgnoreCase("REQUESTED"))
                .count();
        if (pendingReturns > 0) {
            items.add(Map.of(
                    "severity", "danger",
                    "icon", "fa-rotate-left",
                    "title", pendingReturns + " Open Return Request(s)",
                    "detail", "Customer return/exchange requests awaiting approval.",
                    "url", "/admin-book"
            ));
        }

        long imageRequiredCount = eventService.getAllEvents().stream().filter(Product::isNeedsImage).count();
        if (imageRequiredCount > 0) {
            items.add(Map.of(
                    "severity", "warning",
                    "icon", "fa-images",
                    "title", imageRequiredCount + " Product(s) Marked Image Required",
                    "detail", "Kept unpublished until verified 3:4 studio photography is uploaded.",
                    "url", "/admin-images"
            ));
        }

        int alertCount = lowStock.size() + (int) pendingPayments + (int) pendingReturns + (int) imageRequiredCount;
        return ResponseEntity.ok(Map.of("alertCount", alertCount, "items", items));
    }

    @GetMapping("/admin")
    public String index() {
        return "redirect:/admin-dashboard";
    }

    @GetMapping("/admin-dashboard")
    public String adminDashboard(Model model) {
        Map<String, Object> overview = reportService.getExecutiveOverview();
        List<Order> recentOrders = bookingService.getAllBookingsWithEvent().stream().limit(12).toList();
        List<Product> allEvents = eventService.getAllEvents();
        List<Product> lowStockItems = allEvents.stream()
                .filter(e -> e.isPublished() && e.getAvailableSeats() != null && e.getAvailableSeats() <= e.getLowStockThreshold())
                .sorted(Comparator.comparing(Product::getAvailableSeats, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        model.addAttribute("overview", overview);
        model.addAttribute("recentOrders", recentOrders);
        model.addAttribute("lowStockItems", lowStockItems);
        model.addAttribute("recentAudits", inventoryAuditService.getRecentAuditLogs().stream().limit(15).toList());
        model.addAttribute("shifts", posService.getAllShifts().stream().limit(8).toList());
        model.addAttribute("settings", deliveryService.getSettings());
        model.addAttribute("needsImageCount", allEvents.stream().filter(Product::isNeedsImage).count());
        return "admin-dashboard";
    }

    @GetMapping("/admin-banners")
    public String adminBanners(Model model) {
        model.addAttribute("banners", storeBannerRepository.findAllByOrderByDisplayOrderAscIdAsc());
        model.addAttribute("canonicalCategories", CategoryService.CANONICAL_CATEGORIES);
        return "admin-banners";
    }

    @PostMapping("/admin-banners/save")
    public String saveBanner(@RequestParam(required = false) Long id,
                             @RequestParam String slotKey,
                             @RequestParam(required = false) String eyebrow,
                             @RequestParam String title,
                             @RequestParam(required = false) String subtitle,
                             @RequestParam(required = false) String ctaLabel,
                             @RequestParam(required = false) String ctaUrl,
                             @RequestParam(required = false) String imageUrl,
                             @RequestParam(required = false) String collectionCategory,
                             @RequestParam(required = false, defaultValue = "1") Integer displayOrder,
                             RedirectAttributes ra) {
        try {
            String key = slotKey != null ? slotKey.trim().toUpperCase().replaceAll("[^A-Z0-9_]", "_") : "CUSTOM_BANNER";
            StoreBanner banner = (id != null ? storeBannerRepository.findById(id) : storeBannerRepository.findBySlotKeyIgnoreCase(key))
                    .orElseGet(StoreBanner::new);
            banner.setSlotKey(key);
            banner.setEyebrow(eyebrow != null ? eyebrow.trim() : "");
            banner.setTitle(title != null ? title.trim() : "LUNVA Editorial");
            banner.setSubtitle(subtitle != null ? subtitle.trim() : "");
            banner.setCtaLabel(ctaLabel != null && !ctaLabel.isBlank() ? ctaLabel.trim() : "Shop Collection");
            banner.setCtaUrl(ctaUrl != null && !ctaUrl.isBlank() ? ctaUrl.trim() : "/events");
            if (imageUrl != null && !imageUrl.isBlank()) banner.setImageUrl(imageUrl.trim());
            banner.setCollectionCategory(collectionCategory != null ? collectionCategory.trim() : "All");
            banner.setDisplayOrder(displayOrder != null ? displayOrder : 1);
            banner.setIsActive(true);
            storeBannerRepository.save(banner);
            ra.addFlashAttribute("success", "Banner '" + banner.getTitle() + "' saved and synced to storefront.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Could not save banner: " + e.getMessage());
        }
        return "redirect:/admin-banners";
    }

    @PostMapping("/admin-banners/{id}/toggle")
    public String toggleBanner(@PathVariable Long id, RedirectAttributes ra) {
        try {
            StoreBanner b = storeBannerRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Banner not found"));
            b.setIsActive(!Boolean.TRUE.equals(b.getIsActive()));
            storeBannerRepository.save(b);
            ra.addFlashAttribute("success", "Banner '" + b.getTitle() + "' is now " + (Boolean.TRUE.equals(b.getIsActive()) ? "Active" : "Paused") + ".");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin-banners";
    }

    @GetMapping("/admin-settings")
    public String adminSettings(Model model) {
        model.addAttribute("settings", deliveryService.getSettings());
        model.addAttribute("cardGatewayConfigured", gatewayVerifier != null && gatewayVerifier.isConfigured());
        model.addAttribute("payhereConfigured", payHereService != null && payHereService.isEnabledAndConfigured());
        model.addAttribute("payhereHasCredentials", payHereService != null && payHereService.hasCredentials());
        model.addAttribute("payhereSandbox", payHereService == null || payHereService.isSandbox());
        model.addAttribute("payhereMode", payHereService != null ? payHereService.getEffectiveMode() : "SANDBOX");
        model.addAttribute("payhereMaskedMerchantId", payHereService != null ? payHereService.getMaskedMerchantId() : "Not Configured");
        model.addAttribute("payhereNotifyUrl", payHereService != null ? payHereService.getNotifyUrl() : "");
        model.addAttribute("payhereCheckoutUrl", payHereService != null ? payHereService.getCheckoutEndpoint() : "");
        return "admin-settings";
    }

    @PostMapping("/admin-settings/save")
    public String saveAdminSettings(DeliverySetting settings, RedirectAttributes ra) {
        try {
            deliveryService.updateSettings(settings);
            ra.addFlashAttribute("success", "LUNVA store, courier, POS, and security settings saved successfully.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Could not save settings: " + e.getMessage());
        }
        return "redirect:/admin-settings";
    }

    @GetMapping("/admin-report/print")
    public String printableExecutiveReport(Model model) {
        model.addAttribute("overview", reportService.getExecutiveOverview());
        model.addAttribute("dailySeries", reportService.getSalesTimeSeries("daily"));
        model.addAttribute("monthlySeries", reportService.getSalesTimeSeries("monthly"));
        model.addAttribute("payments", paymentService.getAllPayments().stream().limit(40).toList());
        model.addAttribute("shifts", posService.getAllShifts().stream().limit(15).toList());
        model.addAttribute("settings", deliveryService.getSettings());
        model.addAttribute("generatedAt", java.time.LocalDateTime.now());
        return "admin-report-print";
    }

    @PostMapping("/admin-events/{id}/restock")
    public String restockProduct(@PathVariable Long id,
                                 @RequestParam Integer addUnits,
                                 @RequestParam(required = false) String notes,
                                 @RequestParam(required = false, defaultValue = "/admin-events") String returnUrl,
                                 org.springframework.security.core.Authentication auth,
                                 RedirectAttributes ra) {
        try {
            String actor = auth != null ? auth.getName() : "Admin";
            Product updated = inventoryAuditService.adjustStock(id, addUnits != null ? addUnits : 0, null, actor, notes);
            ra.addFlashAttribute("success", "Stock updated for '" + updated.getEventName() + "'. Available units: " + updated.getAvailableSeats());
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Could not adjust stock: " + e.getMessage());
        }
        String safeReturn = (returnUrl != null && returnUrl.startsWith("/admin")) ? returnUrl : "/admin-events";
        return "redirect:" + safeReturn;
    }

    @PostMapping("/api/admin/stock/adjust")
    @ResponseBody
    public ResponseEntity<?> adjustStockJson(@RequestBody Map<String, Object> body,
                                             org.springframework.security.core.Authentication auth) {
        try {
            Long eventId = body.get("eventId") instanceof Number n ? n.longValue() : null;
            Integer addUnits = body.get("addUnits") instanceof Number n ? n.intValue() : 0;
            Long variantId = body.get("variantId") instanceof Number n ? n.longValue() : null;
            String notes = body.get("notes") != null ? String.valueOf(body.get("notes")) : "Admin quick restock";
            String actor = auth != null ? auth.getName() : "Admin";
            Product updated = inventoryAuditService.adjustStock(eventId, addUnits, variantId, actor, notes);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "eventId", updated.getId(),
                    "eventName", updated.getEventName(),
                    "availableStock", updated.getAvailableSeats(),
                    "maxCapacity", updated.getMaxCapacity()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    private List<Map<String, Object>> buildCategoryHealth(List<Product> allEvents) {
        List<Map<String, Object>> health = new ArrayList<>();
        for (String catName : CategoryService.CANONICAL_CATEGORIES) {
            List<Product> catItems = allEvents.stream()
                    .filter(e -> ProductController.matchesCategory(e, catName))
                    .toList();
            long total = catItems.size();
            long published = catItems.stream().filter(Product::isPublished).count();
            long draft = catItems.stream().filter(Product::isDraft).count();
            boolean belowMinTotal = total < CategoryService.MIN_PRODUCTS_PER_CATEGORY;
            boolean belowMinPublished = published < CategoryService.MIN_PRODUCTS_PER_CATEGORY;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", catName);
            row.put("totalCount", total);
            row.put("publishedCount", published);
            row.put("draftCount", draft);
            row.put("belowMinTotal", belowMinTotal);
            row.put("belowMinPublished", belowMinPublished);
            row.put("needsAttention", belowMinTotal || belowMinPublished);
            health.add(row);
        }
        return health;
    }

    @GetMapping("/admin-catalog")
    public String adminCatalog(Model model) {
        List<Product> allEvents = eventService.getAllEvents();
        List<Map<String, Object>> categoryHealth = buildCategoryHealth(allEvents);
        long belowMinTotalCount = categoryHealth.stream().filter(r -> Boolean.TRUE.equals(r.get("belowMinTotal"))).count();
        long belowMinPublishedCount = categoryHealth.stream().filter(r -> Boolean.TRUE.equals(r.get("belowMinPublished"))).count();

        model.addAttribute("categories", categoryService.getCanonicalMainCategories());
        model.addAttribute("allCategories", categoryService.getAllCategories());
        model.addAttribute("coupons", couponService.getAllCoupons());
        model.addAttribute("events", allEvents);
        model.addAttribute("categoryHealth", categoryHealth);
        model.addAttribute("categoryCounts", ProductController.computeCategoryCounts(allEvents));
        model.addAttribute("belowMinTotalCount", belowMinTotalCount);
        model.addAttribute("belowMinPublishedCount", belowMinPublishedCount);
        return "admin-catalog";
    }

    @PostMapping("/admin-catalog/category")
    public String saveAdminCategory(@RequestParam String name,
                                    @RequestParam(required = false) String description,
                                    @RequestParam(required = false) String imageUrl,
                                    @RequestParam(required = false) String gender,
                                    @RequestParam(required = false, defaultValue = "10") Integer displayOrder,
                                    RedirectAttributes ra) {
        try {
            String trimmed = name != null ? name.trim() : "";
            if (trimmed.isEmpty()) {
                ra.addFlashAttribute("error", "Category name is required.");
                return "redirect:/admin-catalog";
            }
            if (CategoryService.isDynamicCollection(trimmed)) {
                ra.addFlashAttribute("error", "'" + trimmed + "' is a dynamic collection and cannot be created as a duplicate main category.");
                return "redirect:/admin-catalog";
            }
            String slug = trimmed.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
            Category cat = categoryService.getCategoryByName(trimmed).orElseGet(Category::new);
            cat.setName(trimmed);
            cat.setSlug(slug.isEmpty() ? "category" : slug);
            cat.setDescription(description != null ? description.trim() : "");
            if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                cat.setImageUrl(imageUrl.trim());
            }
            if (gender != null && !gender.trim().isEmpty()) {
                cat.setGender(gender.trim().toUpperCase());
            }
            cat.setDisplayOrder(displayOrder != null ? displayOrder : 10);
            cat.setIsActive(true);
            cat.setParentName(null);
            categoryService.saveCategory(cat);
            ra.addFlashAttribute("success", "Category '" + trimmed + "' saved.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Could not save category: " + e.getMessage());
        }
        return "redirect:/admin-catalog";
    }

    @PostMapping("/admin-catalog/category/{id}/toggle")
    public String toggleAdminCategory(@PathVariable Long id, RedirectAttributes ra) {
        try {
            Category c = categoryService.toggleCategory(id);
            ra.addFlashAttribute("success", "Category '" + c.getName() + "' is now " + (Boolean.TRUE.equals(c.getIsActive()) ? "Active" : "Hidden") + ".");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin-catalog";
    }

    @GetMapping("/admin-discounts")
    public String adminDiscounts(Model model) {
        List<Coupon> coupons = new ArrayList<>(couponService.getAllCoupons());
        coupons.sort(Comparator.comparing((Coupon c) -> !Boolean.TRUE.equals(c.getIsActive()))
                .thenComparing(Coupon::getId, Comparator.nullsLast(Comparator.reverseOrder())));
        long activeCount = coupons.stream().filter(c -> Boolean.TRUE.equals(c.getIsActive())).count();
        long pausedCount = coupons.size() - activeCount;
        long percentCount = coupons.stream().filter(c -> c.getDiscountPercent() != null && c.getDiscountPercent() > 0).count();
        long fixedCount = coupons.stream().filter(c -> c.getDiscountAmount() != null && c.getDiscountAmount() > 0).count();

        model.addAttribute("coupons", coupons);
        model.addAttribute("totalCoupons", coupons.size());
        model.addAttribute("activeCoupons", activeCount);
        model.addAttribute("pausedCoupons", pausedCount);
        model.addAttribute("percentCoupons", percentCount);
        model.addAttribute("fixedCoupons", fixedCount);
        model.addAttribute("settings", deliveryService.getSettings());
        return "admin-discounts";
    }

    private String resolveDiscountRedirect(String returnTo) {
        if ("/admin-catalog".equals(returnTo) || "/admin-catalog#discounts".equals(returnTo)) {
            return "redirect:/admin-catalog#discounts";
        }
        return "redirect:/admin-discounts";
    }

    @PostMapping({"/admin-catalog/coupon", "/admin-discounts/save"})
    public String saveAdminCoupon(@RequestParam(required = false) Long id,
                                  @RequestParam String code,
                                  @RequestParam(required = false) String description,
                                  @RequestParam(required = false) String discountType,
                                  @RequestParam(required = false) Double discountValue,
                                  @RequestParam(required = false, defaultValue = "0") Double minimumSpend,
                                  @RequestParam(required = false, defaultValue = "/admin-discounts") String returnTo,
                                  RedirectAttributes ra) {
        String redirect = resolveDiscountRedirect(returnTo);
        try {
            String cleanCode = code != null ? code.trim().toUpperCase().replaceAll("\\s+", "") : "";
            if (cleanCode.isEmpty() || discountValue == null || discountValue <= 0) {
                ra.addFlashAttribute("error", "Enter a valid promo code and a positive discount value.");
                return redirect;
            }
            boolean isFixed = "AMOUNT".equalsIgnoreCase(discountType) || "FIXED".equalsIgnoreCase(discountType);
            if (!isFixed && discountValue > 95.0) {
                ra.addFlashAttribute("error", "Percentage discount must be between 0.01% and 95%.");
                return redirect;
            }

            Coupon coupon;
            boolean isUpdate = false;
            if (id != null) {
                coupon = couponService.getCouponById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Discount code #" + id + " not found."));
                Optional<Coupon> conflict = couponService.getAllCoupons().stream()
                        .filter(c -> c.getCode() != null && c.getCode().equalsIgnoreCase(cleanCode) && !c.getId().equals(id))
                        .findFirst();
                if (conflict.isPresent()) {
                    ra.addFlashAttribute("error", "Promo code '" + cleanCode + "' already exists. Choose a different code.");
                    return redirect;
                }
                isUpdate = true;
            } else {
                Optional<Coupon> existing = couponService.getAllCoupons().stream()
                        .filter(c -> c.getCode() != null && c.getCode().equalsIgnoreCase(cleanCode))
                        .findFirst();
                if (existing.isPresent()) {
                    coupon = existing.get();
                    isUpdate = true;
                } else {
                    coupon = new Coupon();
                    coupon.setIsActive(true);
                }
            }

            coupon.setCode(cleanCode);
            coupon.setDescription(description != null && !description.trim().isEmpty()
                    ? description.trim()
                    : (isFixed ? "LKR " + Math.round(discountValue) + " off store order" : discountValue + "% off store order"));
            if (isFixed) {
                coupon.setDiscountAmount(discountValue);
                coupon.setDiscountPercent(null);
            } else {
                coupon.setDiscountPercent(discountValue);
                coupon.setDiscountAmount(null);
            }
            coupon.setMinimumSpend(minimumSpend != null && minimumSpend > 0 ? minimumSpend : 0.0);
            if (coupon.getIsActive() == null) {
                coupon.setIsActive(true);
            }
            couponService.saveCoupon(coupon);
            ra.addFlashAttribute("success", "Discount code '" + cleanCode + "' " + (isUpdate ? "updated" : "created") + " and ready for Checkout & POS.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Could not save discount code: " + e.getMessage());
        }
        return redirect;
    }

    @PostMapping({"/admin-catalog/coupon/{id}/toggle", "/admin-discounts/{id}/toggle"})
    public String toggleAdminCoupon(@PathVariable Long id,
                                    @RequestParam(required = false, defaultValue = "/admin-discounts") String returnTo,
                                    RedirectAttributes ra) {
        try {
            Coupon c = couponService.toggleCoupon(id);
            ra.addFlashAttribute("success", "Discount '" + c.getCode() + "' is now " + (Boolean.TRUE.equals(c.getIsActive()) ? "Active" : "Paused") + ".");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return resolveDiscountRedirect(returnTo);
    }

    @PostMapping({"/admin-catalog/coupon/{id}/delete", "/admin-discounts/{id}/delete"})
    public String deleteAdminCoupon(@PathVariable Long id,
                                    @RequestParam(required = false, defaultValue = "/admin-discounts") String returnTo,
                                    RedirectAttributes ra) {
        try {
            couponService.deleteCoupon(id);
            ra.addFlashAttribute("success", "Discount code deleted.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Could not delete discount code: " + e.getMessage());
        }
        return resolveDiscountRedirect(returnTo);
    }

    @GetMapping("/admin-images")
    public String adminImages(@RequestParam(required = false) Long productId, Model model) {
        List<Product> events = eventService.getAllEvents();
        model.addAttribute("events", events);
        model.addAttribute("focusProductId", productId);
        return "admin-images";
    }
    
    @GetMapping("/admin-user")
    public String adminUser(@RequestParam(required = false, defaultValue = "ALL") String roleFilter, Model model) {
        List<User> allUsers = userService.getAllUsers();
        String rf = roleFilter != null ? roleFilter.trim().toUpperCase() : "ALL";
        List<User> filtered = allUsers;
        if ("ADMIN".equals(rf)) {
            filtered = allUsers.stream().filter(u -> "ROLE_ADMIN".equalsIgnoreCase(u.getRole())).toList();
        } else if ("CASHIER".equals(rf)) {
            filtered = allUsers.stream().filter(u -> "ROLE_CASHIER".equalsIgnoreCase(u.getRole())).toList();
        } else if ("CUSTOMER".equals(rf)) {
            filtered = allUsers.stream().filter(u -> !"ROLE_ADMIN".equalsIgnoreCase(u.getRole()) && !"ROLE_CASHIER".equalsIgnoreCase(u.getRole())).toList();
        }
        model.addAttribute("users", filtered);
        model.addAttribute("allUsersCount", allUsers.size());
        model.addAttribute("adminCount", allUsers.stream().filter(u -> "ROLE_ADMIN".equalsIgnoreCase(u.getRole())).count());
        model.addAttribute("cashierCount", allUsers.stream().filter(u -> "ROLE_CASHIER".equalsIgnoreCase(u.getRole())).count());
        model.addAttribute("customerCount", allUsers.stream().filter(u -> !"ROLE_ADMIN".equalsIgnoreCase(u.getRole()) && !"ROLE_CASHIER".equalsIgnoreCase(u.getRole())).count());
        model.addAttribute("activeRoleFilter", rf);
        model.addAttribute("user", new User());
        return "admin-user";
    }
    
    @PostMapping("/admin-user")
    public String addUser(@Valid User user,
                          @RequestParam(required = false, defaultValue = "ROLE_CUSTOMER") String accountRole,
                          RedirectAttributes ra) {
        try {
            if (userService.emailExists(user.getEmail())) {
                ra.addFlashAttribute("error", "User with email " + user.getEmail() + " already exists.");
            } else {
                String cleanRole = List.of("ROLE_ADMIN", "ROLE_CASHIER", "ROLE_CUSTOMER").contains(accountRole)
                        ? accountRole : "ROLE_CUSTOMER";
                user.setRole(cleanRole);
                if ("ROLE_CASHIER".equals(cleanRole) || "ROLE_ADMIN".equals(cleanRole)) {
                    user.setMembershipTier("STAFF");
                }
                user.setIsActive(true);
                userService.registerUser(user);
                ra.addFlashAttribute("success", "Account created for " + user.getFullName() + " (" + cleanRole.replace("ROLE_", "") + ").");
            }
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Error adding user: " + e.getMessage());
        }
        return "redirect:/admin-user";
    }

    @PostMapping("/admin-user/{id}/role")
    public String updateUserRoleAndStatus(@PathVariable Long id,
                                          @RequestParam String role,
                                          @RequestParam(required = false, defaultValue = "true") Boolean isActive,
                                          RedirectAttributes ra) {
        try {
            User existing = userService.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Account not found."));
            if ("admin@lunva.lk".equalsIgnoreCase(existing.getEmail()) && (!"ROLE_ADMIN".equals(role) || !Boolean.TRUE.equals(isActive))) {
                ra.addFlashAttribute("error", "Primary system administrator account (admin@lunva.lk) cannot be deactivated or demoted.");
                return "redirect:/admin-user";
            }
            String cleanRole = List.of("ROLE_ADMIN", "ROLE_CASHIER", "ROLE_CUSTOMER").contains(role)
                    ? role : "ROLE_CUSTOMER";
            User update = new User();
            update.setId(id);
            update.setRole(cleanRole);
            update.setIsActive(isActive);
            userService.updateUser(update);
            ra.addFlashAttribute("success", "Updated permissions for " + existing.getFullName() + " -> " + cleanRole.replace("ROLE_", "") + (Boolean.TRUE.equals(isActive) ? " (Active)." : " (Suspended)."));
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Could not update role: " + e.getMessage());
        }
        return "redirect:/admin-user";
    }
    
    @GetMapping("/admin-events")
    public String adminEvents(@RequestParam(required = false) String category,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) String q,
                              Model model) {
        List<Product> allEvents = eventService.getAllEvents();
        List<Order> bookings = bookingService.getAllBookings();
        List<Payment> payments = new ArrayList<>();
        try {
            payments = paymentService.getAllPayments();
        } catch (Exception ignored) {}

        double totalRevenue = 0.0;
        for (Payment p : payments) {
            if (p.isPaid() && p.getAmount() != null) totalRevenue += p.getAmount();
        }

        List<Product> filtered = new ArrayList<>(allEvents);
        String activeCategory = (category != null && !category.trim().isEmpty() && !"ALL".equalsIgnoreCase(category.trim()))
                ? CategoryService.normalizeCategoryName(category.trim())
                : "ALL";
        if (!"ALL".equalsIgnoreCase(activeCategory)) {
            final String catKey = activeCategory;
            filtered = filtered.stream().filter(e -> ProductController.matchesCategory(e, catKey)).toList();
        }

        String activeStatus = (status != null && !status.trim().isEmpty()) ? status.trim().toUpperCase() : "ALL";
        if ("PUBLISHED".equals(activeStatus)) {
            filtered = filtered.stream().filter(Product::isPublished).toList();
        } else if ("DRAFT".equals(activeStatus)) {
            filtered = filtered.stream().filter(Product::isDraft).toList();
        } else if ("NEEDS_IMAGE".equals(activeStatus) || "IMAGE_REQUIRED".equals(activeStatus)) {
            filtered = filtered.stream().filter(Product::isNeedsImage).toList();
        } else if ("LOW_STOCK".equals(activeStatus)) {
            filtered = filtered.stream()
                    .filter(e -> e.isPublished() && e.getAvailableSeats() != null && e.getAvailableSeats() <= e.getLowStockThreshold())
                    .toList();
        } else if ("FEATURED".equals(activeStatus)) {
            filtered = filtered.stream().filter(Product::isFeatured).toList();
        }

        if (q != null && !q.trim().isEmpty()) {
            final String term = q.trim().toLowerCase();
            filtered = filtered.stream()
                    .filter(e -> (e.getEventName() != null && e.getEventName().toLowerCase().contains(term))
                            || (e.getEventType() != null && e.getEventType().toLowerCase().contains(term))
                            || (e.getSku() != null && e.getSku().toLowerCase().contains(term))
                            || (e.getBarcode() != null && e.getBarcode().toLowerCase().contains(term)))
                    .toList();
        }

        // Order: Drafts needing verification or Published sorted cleanly by department + id
        List<Product> displayEvents = new ArrayList<>(filtered);
        displayEvents.sort(Comparator.comparing(Product::isDraft)
                .thenComparing(Product::getEventType, Comparator.nullsLast(String::compareToIgnoreCase))
                .thenComparing(Product::getId, Comparator.nullsLast(Long::compareTo)));

        long publishedCount = allEvents.stream().filter(Product::isPublished).count();
        long draftCount = allEvents.stream().filter(Product::isDraft).count();
        long needsImageCount = allEvents.stream().filter(Product::isNeedsImage).count();
        long lowStockCount = allEvents.stream()
                .filter(e -> e.isPublished() && e.getAvailableSeats() != null && e.getAvailableSeats() <= e.getLowStockThreshold())
                .count();
        long featuredCount = allEvents.stream().filter(Product::isFeatured).count();
        List<Map<String, Object>> categoryHealth = buildCategoryHealth(allEvents);
        long categoriesBelowMinTotal = categoryHealth.stream().filter(r -> Boolean.TRUE.equals(r.get("belowMinTotal"))).count();
        long categoriesBelowMinPublished = categoryHealth.stream().filter(r -> Boolean.TRUE.equals(r.get("belowMinPublished"))).count();

        model.addAttribute("events", displayEvents);
        model.addAttribute("event", new Product());
        model.addAttribute("categories", categoryService.getCanonicalMainCategories());
        model.addAttribute("canonicalCategories", CategoryService.CANONICAL_CATEGORIES);
        model.addAttribute("categoryHealth", categoryHealth);
        model.addAttribute("categoriesBelowMinTotal", categoriesBelowMinTotal);
        model.addAttribute("categoriesBelowMinPublished", categoriesBelowMinPublished);
        model.addAttribute("totalRevenue", totalRevenue);
        model.addAttribute("totalOrders", bookings.size());
        model.addAttribute("totalProducts", allEvents.size());
        model.addAttribute("publishedCount", publishedCount);
        model.addAttribute("draftCount", draftCount);
        model.addAttribute("needsImageCount", needsImageCount);
        model.addAttribute("lowStockCount", lowStockCount);
        model.addAttribute("featuredCount", featuredCount);
        model.addAttribute("activeCategoryFilter", activeCategory);
        model.addAttribute("activeStatusFilter", activeStatus);
        model.addAttribute("searchQuery", q != null ? q : "");
        return "admin-events";
    }
    
    @PostMapping("/admin-events")
    public String addEvent(@Valid Product event,
                           @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
                           RedirectAttributes ra) {
        try {
            if (event.getBookedSeats() == null) event.setBookedSeats(0);
            if (event.getCurrentBookings() == null) event.setCurrentBookings(0);
            if (event.getName() == null || event.getName().trim().isEmpty()) {
                event.setName(event.getEventName() != null ? event.getEventName() : "LUNVA Garment");
            }
            if (event.getEventDate() == null) event.setEventDate(java.time.LocalDateTime.now());
            if (event.getStartDate() == null) event.setStartDate(event.getEventDate().toLocalDate());
            if (event.getEndDate() == null) event.setEndDate(event.getStartDate());
            if (event.getVenue() == null || event.getVenue().trim().isEmpty()) {
                event.setVenue("Flagship Store, Colombo 07");
            }
            if (event.getLocation() == null || event.getLocation().trim().isEmpty()) {
                event.setLocation("Colombo Atelier");
            }
            Product saved = eventService.saveEvent(event);
            if (imageFile != null && !imageFile.isEmpty()) {
                productImageService.uploadProductImage(saved.getId(), imageFile, null, "FRONT",
                        saved.getEventName() + " — Front View", true);
            }
            ra.addFlashAttribute("success", "Product '" + saved.getEventName() + "' added to " + saved.getEventType()
                    + " (" + (saved.isDraft() ? "Draft Preview" : "Published") + ").");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Could not add product: " + e.getMessage());
        }
        return "redirect:/admin-events";
    }

    @PostMapping("/admin-events/update")
    public String updateEvent(@RequestParam Long id,
                              @RequestParam String eventName,
                              @RequestParam String eventType,
                              @RequestParam Double price,
                              @RequestParam Integer maxCapacity,
                              @RequestParam(required = false) String imageUrl,
                              @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
                              @RequestParam(required = false) String availableSizes,
                              @RequestParam(required = false) String availableColors,
                              @RequestParam(required = false) String publicationStatus,
                              @RequestParam(required = false) String description,
                              @RequestParam(required = false) String location,
                              @RequestParam(required = false) String sku,
                              @RequestParam(required = false) String barcode,
                              @RequestParam(required = false) String gender,
                              @RequestParam(required = false) Integer lowStockThreshold,
                              @RequestParam(required = false, defaultValue = "false") Boolean featured,
                              RedirectAttributes ra) {
        try {
            Product updateData = new Product();
            updateData.setEventName(eventName);
            updateData.setEventType(eventType);
            updateData.setPrice(price);
            updateData.setMaxCapacity(maxCapacity);
            if (imageFile == null || imageFile.isEmpty()) {
                updateData.setImageUrl(imageUrl);
            }
            updateData.setAvailableSizes(availableSizes);
            updateData.setAvailableColors(availableColors);
            updateData.setPublicationStatus(publicationStatus);
            updateData.setDescription(description);
            updateData.setLocation(location != null ? location : "Colombo Atelier");
            if (sku != null && !sku.isBlank()) updateData.setSku(sku);
            if (barcode != null && !barcode.isBlank()) updateData.setBarcode(barcode);
            if (gender != null && !gender.isBlank()) updateData.setGender(gender);
            if (lowStockThreshold != null) updateData.setLowStockThreshold(lowStockThreshold);
            updateData.setFeatured(Boolean.TRUE.equals(featured));
            Product updated = eventService.updateEvent(id, updateData);
            if (imageFile != null && !imageFile.isEmpty()) {
                productImageService.uploadProductImage(updated.getId(), imageFile, null, "FRONT",
                        updated.getEventName() + " — Front View", true);
            }
            ra.addFlashAttribute("success", "Updated '" + updated.getEventName() + "' successfully.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Error updating garment: " + e.getMessage());
        }
        return "redirect:/admin-events";
    }

    @PostMapping("/admin-events/{id}/publish")
    public String publishProduct(@PathVariable Long id,
                                 @RequestParam(required = false) String returnCategory,
                                 @RequestParam(required = false) String returnStatus,
                                 RedirectAttributes ra) {
        try {
            Product published = eventService.publishProduct(id);
            ra.addFlashAttribute("success", "Verified & Published '" + published.getEventName() + "' (" + published.getEventType() + ") — now live for customer purchase.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return buildAdminEventsRedirect(returnCategory, returnStatus);
    }

    @PostMapping("/admin-events/{id}/draft")
    public String moveProductToDraft(@PathVariable Long id,
                                     @RequestParam(required = false) String returnCategory,
                                     @RequestParam(required = false) String returnStatus,
                                     RedirectAttributes ra) {
        try {
            Product draft = eventService.moveToDraft(id);
            ra.addFlashAttribute("success", "Moved '" + draft.getEventName() + "' to Draft Preview — paused from customer checkout.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return buildAdminEventsRedirect(returnCategory, returnStatus);
    }

    @PostMapping("/admin-events/{id}/featured")
    public String toggleFeaturedProduct(@PathVariable Long id,
                                        @RequestParam(required = false) String returnCategory,
                                        @RequestParam(required = false) String returnStatus,
                                        RedirectAttributes ra) {
        try {
            Product ev = eventService.toggleFeatured(id);
            ra.addFlashAttribute("success", ev.isFeatured()
                    ? "Starred '" + ev.getEventName() + "' as a Featured Homepage product."
                    : "Removed '" + ev.getEventName() + "' from Homepage Featured priority.");
        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return buildAdminEventsRedirect(returnCategory, returnStatus);
    }

    private String buildAdminEventsRedirect(String category, String status) {
        StringBuilder sb = new StringBuilder("redirect:/admin-events");
        List<String> params = new ArrayList<>();
        if (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) {
            params.add("category=" + java.net.URLEncoder.encode(category, java.nio.charset.StandardCharsets.UTF_8));
        }
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            params.add("status=" + java.net.URLEncoder.encode(status, java.nio.charset.StandardCharsets.UTF_8));
        }
        if (!params.isEmpty()) {
            sb.append('?').append(String.join("&", params));
        }
        return sb.toString();
    }

    @GetMapping("/api/events/{id}")
    @ResponseBody
    public ResponseEntity<?> getEventJson(@PathVariable Long id) {
        Optional<Product> eventOpt = eventService.getEventById(id);
        if (eventOpt.isPresent()) {
            return ResponseEntity.ok(eventOpt.get());
        }
        return ResponseEntity.notFound().build();
    }
    
    @GetMapping("/admin-pay")
    public String adminPay(@RequestParam(required = false, defaultValue = "ALL") String channel,
                           @RequestParam(required = false, defaultValue = "ALL") String status,
                           @RequestParam(required = false, defaultValue = "ALL") String method,
                           @RequestParam(required = false, defaultValue = "") String q,
                           Model model) {
        try {
            Map<String, Object> data = paymentService.getAdminPaymentDashboardData(channel, status, method, q);
            model.addAllAttributes(data);
        } catch (Exception e) {
            model.addAttribute("payments", new ArrayList<>());
            model.addAttribute("pendingVerificationQueue", new ArrayList<>());
            model.addAttribute("failedPayments", new ArrayList<>());
            model.addAttribute("dailySummaries", new ArrayList<>());
            model.addAttribute("totalPaidRevenue", 0.0);
            model.addAttribute("onlinePaidRevenue", 0.0);
            model.addAttribute("posPaidRevenue", 0.0);
            model.addAttribute("pendingCodTotal", 0.0);
            model.addAttribute("pendingVerificationTotal", 0.0);
            model.addAttribute("refundedTotal", 0.0);
            model.addAttribute("paidCount", 0L);
            model.addAttribute("pendingCount", 0L);
            model.addAttribute("pendingVerifCount", 0L);
            model.addAttribute("failedCount", 0L);
            model.addAttribute("cancelledCount", 0L);
            model.addAttribute("refundedCount", 0L);
            model.addAttribute("allCount", 0);
            model.addAttribute("message", "Payment data unavailable: " + e.getMessage());
        }
        model.addAttribute("activeChannel", channel != null ? channel.trim().toUpperCase() : "ALL");
        model.addAttribute("activeStatus", status != null ? status.trim().toUpperCase() : "ALL");
        model.addAttribute("activeMethod", method != null ? method.trim().toUpperCase() : "ALL");
        model.addAttribute("searchQuery", q != null ? q : "");
        model.addAttribute("settings", deliveryService.getSettings());
        model.addAttribute("payhereConfigured", payHereService != null && payHereService.isEnabledAndConfigured());
        model.addAttribute("payhereSandbox", payHereService == null || payHereService.isSandbox());
        model.addAttribute("payhereMode", payHereService != null ? payHereService.getEffectiveMode() : "SANDBOX");
        model.addAttribute("payhereMaskedMerchantId", payHereService != null ? payHereService.getMaskedMerchantId() : "Not Configured");
        model.addAttribute("payhereNotifyUrl", payHereService != null ? payHereService.getNotifyUrl() : "");
        return "admin-pay";
    }

    @PostMapping("/admin-pay/verify")
    public String verifyPayment(@RequestParam Long paymentId,
                                @RequestParam String paymentStatus,
                                @RequestParam(required = false) String reason,
                                @RequestParam(required = false, defaultValue = "true") boolean restoreStock,
                                org.springframework.security.core.Authentication auth,
                                RedirectAttributes ra) {
        try {
            String actor = auth != null && auth.getName() != null ? auth.getName() : "Admin";
            Payment updated = paymentService.verifyPaymentStatus(paymentId, paymentStatus, actor, reason, restoreStock);
            ra.addFlashAttribute("success", "Payment #PAY-" + paymentId + " updated to " + updated.getNormalizedStatus() + " by " + actor + ".");
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Error updating payment status: " + e.getMessage());
        }
        return "redirect:/admin-pay";
    }

    @PostMapping("/admin-pay/refund")
    public String refundPayment(@RequestParam Long paymentId,
                                @RequestParam(required = false) String reason,
                                @RequestParam(required = false, defaultValue = "true") boolean restoreStock,
                                org.springframework.security.core.Authentication auth,
                                RedirectAttributes ra) {
        try {
            String actor = auth != null && auth.getName() != null ? auth.getName() : "Admin";
            Payment updated = paymentService.verifyPaymentStatus(paymentId, PaymentStatus.REFUNDED.name(), actor, reason, restoreStock);
            ra.addFlashAttribute("success", "Payment #PAY-" + paymentId + " refunded (LKR "
                    + String.format("%,.2f", updated.getAmount()) + ")" + (restoreStock ? " and stock restored atomically." : "."));
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Refund failed: " + e.getMessage());
        }
        return "redirect:/admin-pay";
    }
    
    @GetMapping("/admin-book")
    public String adminBook(@RequestParam(required = false, defaultValue = "ALL") String channel, Model model) {
        List<Order> allBookings = bookingService.getAllBookingsWithEvent();
        String ch = channel != null ? channel.trim().toUpperCase() : "ALL";
        List<Order> bookings = allBookings;
        if ("ONLINE".equals(ch)) {
            bookings = allBookings.stream().filter(b -> !"POS".equalsIgnoreCase(b.getOrderChannel())).toList();
        } else if ("POS".equals(ch)) {
            bookings = allBookings.stream().filter(b -> "POS".equalsIgnoreCase(b.getOrderChannel())).toList();
        }
        model.addAttribute("bookings", bookings);
        model.addAttribute("activeChannel", ch);
        model.addAttribute("allBookingsCount", allBookings.size());
        model.addAttribute("onlineCount", allBookings.stream().filter(b -> !"POS".equalsIgnoreCase(b.getOrderChannel())).count());
        model.addAttribute("posCount", allBookings.stream().filter(b -> "POS".equalsIgnoreCase(b.getOrderChannel())).count());
        model.addAttribute("deliverySettings", deliveryService.getSettings());
        model.addAttribute("allStatuses", DeliveryService.ALL_STATUSES);
        model.addAttribute("returnRequests", deliveryService.getAllReturnRequests());
        return "admin-book";
    }

    @PostMapping("/admin-book/update-status")
    public String updateBookingStatus(@RequestParam Long bookingId,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) String deliveryStatus,
                                      @RequestParam(required = false) String courierName,
                                      @RequestParam(required = false) String trackingNumber,
                                      @RequestParam(required = false) String courierTrackingUrl,
                                      @RequestParam(required = false) String deliveryNotes,
                                      @RequestParam(required = false) String location,
                                      Model model) {
        try {
            Optional<Order> bOpt = bookingService.getBookingById(bookingId);
            if (bOpt.isPresent()) {
                Order b = bOpt.get();
                if (courierName != null && !courierName.trim().isEmpty()) {
                    b.setCourierName(courierName.trim());
                }
                if (trackingNumber != null && !trackingNumber.trim().isEmpty()) {
                    b.setTrackingNumber(trackingNumber.trim());
                }
                if (courierTrackingUrl != null && !courierTrackingUrl.trim().isEmpty()) {
                    b.setCourierTrackingUrl(courierTrackingUrl.trim());
                } else if (b.getCourierName() != null && b.getTrackingNumber() != null) {
                    String resolved = deliveryService.resolveCourierTrackingUrl(b.getCourierName(), b.getTrackingNumber());
                    if (resolved != null) {
                        b.setCourierTrackingUrl(resolved);
                    }
                }
                if (deliveryNotes != null) {
                    b.setDeliveryNotes(deliveryNotes);
                }
                String prevStatus = b.getStatus() != null ? b.getStatus().trim().toUpperCase() : "";
                boolean transitioningToCancelled = status != null
                        && "CANCELLED".equalsIgnoreCase(status.trim())
                        && !"CANCELLED".equals(prevStatus)
                        && !prevStatus.contains("REFUND");

                if (status != null && !status.trim().isEmpty()) {
                    b.setStatus(status.trim());
                }
                bookingService.saveBooking(b);

                if (transitioningToCancelled) {
                    paymentRepository.findByBooking(b).ifPresent(pay -> {
                        PaymentStatus curPay = PaymentStatus.normalize(pay.getPaymentStatus());
                        if (curPay != PaymentStatus.CANCELLED && curPay != PaymentStatus.REFUNDED && curPay != PaymentStatus.FAILED) {
                            paymentService.verifyPaymentStatus(pay.getId(), PaymentStatus.CANCELLED.name(),
                                    "Admin Orders", "Order cancelled via Admin Orders logistics panel", true);
                        }
                    });
                }

                if (deliveryStatus != null && !deliveryStatus.trim().isEmpty()) {
                    deliveryService.recordStatusChange(b, deliveryStatus.trim(), location, deliveryNotes, "Admin Concierge");
                }
                model.addAttribute("success", "Order #" + b.getId() + " logistics updated successfully!");
            }
        } catch (Exception e) {
            model.addAttribute("error", "Error updating order: " + e.getMessage());
        }
        List<Order> bookings = bookingService.getAllBookingsWithEvent();
        model.addAttribute("bookings", bookings);
        model.addAttribute("deliverySettings", deliveryService.getSettings());
        model.addAttribute("allStatuses", DeliveryService.ALL_STATUSES);
        model.addAttribute("returnRequests", deliveryService.getAllReturnRequests());
        return "admin-book";
    }

    @PostMapping("/admin-book/update-settings")
    public String updateDeliverySettings(DeliverySetting settings, Model model) {
        try {
            deliveryService.updateSettings(settings);
            model.addAttribute("success", "Delivery & shipping rules updated successfully!");
        } catch (Exception e) {
            model.addAttribute("error", "Failed to update delivery settings: " + e.getMessage());
        }
        return "redirect:/admin-book?settingsUpdated=true";
    }

    @GetMapping("/admin-report")
    public String adminReport() {
        return "redirect:/admin-report.html";
    }

    @DeleteMapping("/api/users/{userId}")
    @ResponseBody
    public ResponseEntity<?> deleteUser(@PathVariable Long userId) {
        try {
            userService.deleteUser(userId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error deleting user: " + e.getMessage());
        }
    }

    @DeleteMapping("/api/events/{eventId}")
    @ResponseBody
    public ResponseEntity<?> deleteEvent(@PathVariable Long eventId) {
        try {
            eventService.deleteEvent(eventId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Error deleting event: " + e.getMessage());
        }
    }
}
