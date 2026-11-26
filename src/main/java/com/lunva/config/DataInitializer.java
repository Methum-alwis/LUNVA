package com.lunva.config;

import com.lunva.entity.Order;
import com.lunva.entity.Category;
import com.lunva.entity.Coupon;
import com.lunva.entity.DeliverySetting;
import com.lunva.entity.Product;
import com.lunva.entity.GarmentVariant;
import com.lunva.entity.NotificationLog;
import com.lunva.entity.OrderStatusHistory;
import com.lunva.entity.Payment;
import com.lunva.entity.ProductImage;
import com.lunva.entity.StoreBanner;
import com.lunva.entity.User;
import com.lunva.repository.OrderRepository;
import com.lunva.repository.CategoryRepository;
import com.lunva.repository.CouponRepository;
import com.lunva.repository.DeliverySettingRepository;
import com.lunva.repository.ProductRepository;
import com.lunva.repository.GarmentVariantRepository;
import com.lunva.repository.NotificationLogRepository;
import com.lunva.repository.OrderStatusHistoryRepository;
import com.lunva.repository.PaymentRepository;
import com.lunva.repository.ProductImageRepository;
import com.lunva.repository.StoreBannerRepository;
import com.lunva.repository.UserRepository;
import com.lunva.service.CategoryService;
import com.lunva.service.ProductImageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Component
@org.springframework.core.annotation.Order(1)
public class DataInitializer implements CommandLineRunner {

    @Autowired
    private ProductRepository eventRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private GarmentVariantRepository variantRepository;

    @Autowired
    private ProductImageRepository productImageRepository;

    @Autowired
    private CouponRepository couponRepository;

    @Autowired
    private DeliverySettingRepository deliverySettingRepository;

    @Autowired
    private OrderRepository bookingRepository;

    @Autowired
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Autowired
    private NotificationLogRepository notificationLogRepository;

    @Autowired
    private StoreBannerRepository storeBannerRepository;

    @Value("${lunva.bootstrap.admin-password:}")
    private String bootstrapAdminPassword;

    @Value("${lunva.bootstrap.cashier-password:}")
    private String bootstrapCashierPassword;

    @Override
    @Transactional
    public void run(String... args) {
        // 1. Safely remove any legacy hotel/conference seed items without touching real fashion data
        List<Product> existingEvents = eventRepository.findAll();
        for (Product ev : existingEvents) {
            String type = ev.getEventType() != null ? ev.getEventType() : "";
            String name = ev.getEventName() != null ? ev.getEventName() : "";
            if ("Wedding".equalsIgnoreCase(type) || "Conference".equalsIgnoreCase(type) || "Party".equalsIgnoreCase(type)
                    || name.contains("Tech Conference") || name.contains("Wedding Reception")) {
                try {
                    eventRepository.delete(ev);
                } catch (Exception ignored) {}
            }
        }

        // 2. One-time verified ProductImage catalog migration (never overwrites subsequent admin uploads/edits)
        if (productImageRepository.count() == 0) {
            migrateVerifiedProductImageCatalog();
        }

        // 3. Reorganize categories into the 10 canonical main departments (no duplicates; dynamic edits stay dynamic)
        synchronizeCanonicalCategories();

        // 4. Normalize existing real product categories, restore verified photos for NEEDS_IMAGE real products,
        //    and seed clearly marked DRAFT preview entries so every canonical category has >= 6 unique products
        synchronizeExistingCatalogProducts();
        seedMinimumDraftProductsPerCategory();

        // 5. Seed or upgrade default Admin account strictly from LUNVA_ADMIN_PASSWORD env var (never hardcoded)
        Optional<User> legacyAdminOpt = userRepository.findByEmail("admin@dinee.lk");
        Optional<User> adminOpt = userRepository.findByEmail("admin@lunva.lk");
        if (adminOpt.isEmpty() && legacyAdminOpt.isPresent()) {
            User legacyAdmin = legacyAdminOpt.get();
            legacyAdmin.setFirstName("LUNVA");
            legacyAdmin.setEmail("admin@lunva.lk");
            legacyAdmin.setRole("ROLE_ADMIN");
            userRepository.save(legacyAdmin);
        } else if (adminOpt.isEmpty()) {
            if (bootstrapAdminPassword != null && !bootstrapAdminPassword.isBlank()) {
                User admin = new User(
                        "LUNVA",
                        "Executive",
                        "admin@lunva.lk",
                        passwordEncoder.encode(bootstrapAdminPassword.trim())
                );
                admin.setPhoneNumber("0771234567");
                admin.setRole("ROLE_ADMIN");
                admin.setMembershipTier("BLACK LABEL");
                admin.setLoyaltyPoints(3500);
                admin.setCity("Colombo 07");
                admin.setDistrict("Western Province");
                admin.setAddress("No. 42 Cinnamon Gardens, Flagship Atelier");
                userRepository.save(admin);
            } else {
                System.err.println("[LUNVA SECURITY] No admin@lunva.lk account found and LUNVA_ADMIN_PASSWORD is not set. Set LUNVA_ADMIN_PASSWORD to bootstrap an initial admin.");
            }
        } else {
            User admin = adminOpt.get();
            boolean changed = false;
            if ("DINEE".equalsIgnoreCase(admin.getFirstName())) {
                admin.setFirstName("LUNVA");
                changed = true;
            }
            if (!"ROLE_ADMIN".equals(admin.getRole())) {
                admin.setRole("ROLE_ADMIN");
                changed = true;
            }
            if (changed) {
                userRepository.save(admin);
            }
        }

        // 6. Sanitize any legacy payment records so raw card numbers are never stored in payment_reference
        try {
            List<Payment> payments = paymentRepository.findAll();
            for (Payment p : payments) {
                String ref = p.getPaymentReference();
                boolean changed = false;
                if (ref != null && ref.replaceAll("\\s+", "").matches("^\\d{12,19}$")) {
                    p.setPaymentReference("REDACTED_NO_RAW_CARD_STORED");
                    changed = true;
                }
                if (p.getCardHolderName() != null && p.getCardHolderName().contains("DINEE")) {
                    p.setCardHolderName(p.getCardHolderName().replace("DINEE", "LUNVA"));
                    changed = true;
                }
                if (changed) {
                    paymentRepository.save(p);
                }
            }
        } catch (Exception ignored) {}

        // 7. Seed initial store discount coupons if missing and synchronize brand metadata to LUNVA
        seedCoupons();
        synchronizeBrandMetadataToLunva();

        // 8. Seed initial Cashier staff account (from LUNVA_CASHIER_PASSWORD env var if absent), POS SKUs/barcodes, and Store Banners
        seedDefaultCashierAccount();
        backfillProductSkusAndGenders();
        seedDefaultStoreBanners();

        // 9. Enforce verified visual image integrity: fix gender misalignment, move multi-angle shots,
        //    flag mismatched stock photos as IMAGE_REQUIRED (unpublished DRAFT), and remove phantom unphotographed variants
        enforceVerifiedProductImageIntegrity();
    }

    /**
     * Reorganizes the categories table cleanly into the 10 canonical LUNVA departments in exact order 1-10.
     * Removes duplicate main rows and dynamic collection duplicates (New Arrivals, Best Sellers, Sale stay dynamic).
     */
    private void synchronizeCanonicalCategories() {
        record DeptSpec(String name, String slug, String desc, String img, int order, List<String> legacyAliases) {}

        List<DeptSpec> specs = List.of(
                new DeptSpec("Dresses", "dresses",
                        "Fluid Mulberry silk maxis, sculpted linen wrap midis, and architectural evening gowns.",
                        "https://images.unsplash.com/photo-1733043014211-8d699f6a82b1?auto=format&fit=crop&w=900&q=85",
                        1, List.of("Dress")),
                new DeptSpec("Tops & Blouses", "tops-blouses",
                        "Silk georgette blouses, sculpted sleeveless tops, fine cashmere knits, and structured layering.",
                        "https://images.unsplash.com/photo-1778826971124-c5ee892e266e?auto=format&fit=crop&w=900&q=85",
                        2, List.of("Tops", "Top", "Blouses")),
                new DeptSpec("Trousers & Pants", "trousers-pants",
                        "High-waisted wool tailoring, relaxed linen drawstring trousers, and elongated wide-leg pants.",
                        "https://images.unsplash.com/photo-1687825515654-23620796760c?auto=format&fit=crop&w=900&q=85",
                        3, List.of("Trousers", "Trouser", "Pants")),
                new DeptSpec("Denim & Jeans", "denim-jeans",
                        "Shuttle-loomed Japanese raw selvedge indigo and relaxed everyday denim silhouettes.",
                        "https://images.unsplash.com/photo-1714143136372-ddaf8b606da7?auto=format&fit=crop&w=900&q=85",
                        4, List.of("Denim", "Jeans")),
                new DeptSpec("Co-ord Sets", "co-ord-sets",
                        "Harmonised two-piece tailored ensembles and resort silk sets designed to dress in one gesture.",
                        "https://images.unsplash.com/photo-1584273143981-41c073dfe8f8?auto=format&fit=crop&w=900&q=85",
                        5, List.of("Co-ords", "Coord Sets")),
                new DeptSpec("Skirts", "skirts",
                        "Sunray-pleated champagne silk midis, crisp linen wraps, and architectural A-line skirts.",
                        "https://images.unsplash.com/photo-1786641982527-f14ae5685e6e?auto=format&fit=crop&w=900&q=85",
                        6, List.of("Skirt")),
                new DeptSpec("Shorts", "shorts",
                        "High-waist resort linen shorts and selvedge denim essentials for coastal ease.",
                        "https://images.unsplash.com/photo-1789110519985-b1bce47eb35d?auto=format&fit=crop&w=900&q=85",
                        7, List.of("Short")),
                new DeptSpec("Menswear", "menswear",
                        "Merino wool tailoring, unstructured chore coats, and breathable resort linen & poplin shirts.",
                        "/images/hero/slide-2.jpg",
                        8, List.of("Men", "Mens")),
                new DeptSpec("Basics", "basics",
                        "Heavyweight 240 GSM organic Supima cotton tees, mercerized jerseys, and clean foundation knits.",
                        "https://images.unsplash.com/photo-1778671394516-8270eac13c42?auto=format&fit=crop&w=900&q=85",
                        9, List.of("Essentials", "Basic Tops")),
                new DeptSpec("Accessories", "accessories",
                        "Full-grain calfskin totes, sculpted handbags, artisan belts, acetate eyewear, and silk scarves.",
                        "https://images.unsplash.com/photo-1760624294469-550753ec203a?auto=format&fit=crop&w=900&q=85",
                        10, List.of("Accessory"))
        );

        List<Category> allExisting = categoryRepository.findAll();

        // Remove dynamic collection rows (New Arrivals, Best Sellers, Sale) & conflicting duplicate subcategories
        for (Category c : allExisting) {
            String n = c.getName() != null ? c.getName().trim() : "";
            String p = c.getParentName() != null ? c.getParentName().trim() : "";
            boolean isDynamicRow = CategoryService.isDynamicCollection(n);
            boolean isConflictingSub = !p.isEmpty() && (
                    n.equalsIgnoreCase("Shorts") || n.equalsIgnoreCase("Skirts")
                            || n.equalsIgnoreCase("Trousers") || n.equalsIgnoreCase("Basic Tops")
            );
            if (isDynamicRow || isConflictingSub) {
                categoryRepository.delete(c);
            }
        }
        categoryRepository.flush();

        // Upsert each of the 10 canonical main categories, merging any legacy alias row cleanly
        List<Category> remaining = categoryRepository.findAll();
        Set<Long> keptCanonicalIds = new HashSet<>();

        for (DeptSpec spec : specs) {
            Category target = null;
            List<Category> duplicates = new ArrayList<>();
            for (Category c : remaining) {
                if (c.getParentName() != null && !c.getParentName().isBlank()) continue;
                String cn = c.getName() != null ? c.getName().trim() : "";
                boolean exactMatch = cn.equalsIgnoreCase(spec.name());
                boolean aliasMatch = spec.legacyAliases().stream().anyMatch(a -> a.equalsIgnoreCase(cn));
                if (exactMatch || aliasMatch) {
                    if (target == null || exactMatch) {
                        if (target != null) duplicates.add(target);
                        target = c;
                    } else {
                        duplicates.add(c);
                    }
                }
            }
            for (Category dup : duplicates) {
                categoryRepository.delete(dup);
            }
            if (target == null) {
                target = new Category();
            }
            target.setName(spec.name());
            target.setSlug(spec.slug());
            target.setDescription(spec.desc());
            target.setImageUrl(spec.img());
            target.setDisplayOrder(spec.order());
            target.setIsActive(true);
            target.setParentName(null);
            Category saved = categoryRepository.save(target);
            keptCanonicalIds.add(saved.getId());
        }
        categoryRepository.flush();

        // Remap parent_name of remaining valid subcategories to the canonical parent names
        for (Category c : categoryRepository.findAll()) {
            if (c.getParentName() != null && !c.getParentName().isBlank()) {
                String normParent = CategoryService.normalizeCategoryName(c.getParentName());
                if (normParent != null && !normParent.equals(c.getParentName())) {
                    c.setParentName(normParent);
                    categoryRepository.save(c);
                }
            }
        }
    }

    /**
     * Preserves all 27 existing genuine products:
     * - Remaps legacy/wrong categories (New Arrivals -> Tops & Blouses, Tops -> Tops & Blouses,
     *   Trousers -> Trousers & Pants, Denim -> Denim & Jeans)
     * - Restores proper description if corrupted by prior test edit
     * - Populates unique visually verified photography ONLY for existing real products currently flagged NEEDS_IMAGE
     * - Populates availableSizes & availableColors so catalog filtering works reliably on every item
     */
    private void synchronizeExistingCatalogProducts() {
        List<Product> events = eventRepository.findAll();

        for (Product ev : events) {
            String name = ev.getEventName() != null ? ev.getEventName().trim() : "";
            String lower = name.toLowerCase();
            boolean changed = false;

            // Persist explicit PUBLISHED status for existing verified rows where DB column was NULL
            if (!ev.isDraft() && !ev.isNeedsImage()) {
                ev.setPublicationStatus("PUBLISHED");
                changed = true;
            }

            // Normalize category assignments cleanly
            if (lower.contains("aurelia belted trench coat")) {
                if (!"Tops & Blouses".equals(ev.getEventType())) {
                    ev.setEventType("Tops & Blouses");
                    changed = true;
                }
                if (ev.getDescription() == null || ev.getDescription().trim().length() < 20
                        || "test update".equalsIgnoreCase(ev.getDescription().trim())) {
                    ev.setDescription("Double-breasted water-repellent gabardine trench coat with storm flap, horn buttons, and sculpted waist belt. Tailored for effortless layering.");
                    changed = true;
                }
                if (ev.isNeedsImage()) {
                    assignVerifiedPhotoAndVariant(ev, "Warm Sand", "#C9B396",
                            "https://images.unsplash.com/photo-1633821879282-0c4e91f96232?auto=format&fit=crop&w=1000&q=85",
                            ev.getPrice(), 14, "belted_trench");
                    changed = false; // already saved
                }
            } else if (lower.contains("double-breasted wool blazer")) {
                if (!"Tops & Blouses".equals(ev.getEventType())) {
                    ev.setEventType("Tops & Blouses");
                    changed = true;
                }
                if (ev.isNeedsImage()) {
                    assignVerifiedPhotoAndVariant(ev, "Noir Obsidian", "#171717",
                            "https://images.unsplash.com/photo-1616065297556-f05bc00c9a3e?auto=format&fit=crop&w=1000&q=85",
                            ev.getPrice(), 12, "belted_trench");
                    changed = false;
                }
            } else if (lower.contains("cotton-linen chore coat")) {
                if (!"Menswear".equals(ev.getEventType())) {
                    ev.setEventType("Menswear");
                    changed = true;
                }
                if (ev.isNeedsImage()) {
                    assignVerifiedPhotoAndVariant(ev, "Khaki Olive", "#5D5843",
                            "https://images.unsplash.com/photo-1548883354-94bcfe321cbb?auto=format&fit=crop&w=1000&q=85",
                            ev.getPrice(), 12, "belted_trench");
                    changed = false;
                }
            } else if (lower.contains("sculpted leather daily tote")) {
                if (!"Accessories".equals(ev.getEventType())) {
                    ev.setEventType("Accessories");
                    changed = true;
                }
                if (ev.isNeedsImage()) {
                    assignVerifiedPhotoAndVariant(ev, "Saddle Cognac", "#8B5A2B",
                            "https://images.unsplash.com/photo-1624687943971-e86af76d57de?auto=format&fit=crop&w=1000&q=85",
                            ev.getPrice(), 12, "belted_trench");
                    changed = false;
                }
            } else if (lower.contains("mercerized minimalist black tee")) {
                if (!"Basics".equals(ev.getEventType())) {
                    ev.setEventType("Basics");
                    changed = true;
                }
                if (ev.isNeedsImage()) {
                    assignVerifiedPhotoAndVariant(ev, "Noir Obsidian", "#171717",
                            "https://images.unsplash.com/photo-1571455786673-9d9d6c194f90?auto=format&fit=crop&w=1000&q=85",
                            ev.getPrice(), 18, "wrap_midi");
                    changed = false;
                }
            } else if (lower.contains("wide-leg relaxed ecru jeans")) {
                if (!"Denim & Jeans".equals(ev.getEventType())) {
                    ev.setEventType("Denim & Jeans");
                    changed = true;
                }
            } else if (lower.contains("relaxed linen drawstring trousers")) {
                if (!"Trousers & Pants".equals(ev.getEventType())) {
                    ev.setEventType("Trousers & Pants");
                    changed = true;
                }
                if (ev.isNeedsImage()) {
                    assignVerifiedPhotoAndVariant(ev, "Ochre Linen", "#C99A3B",
                            "https://images.unsplash.com/photo-1789110520143-9f54f069b43f?auto=format&fit=crop&w=1000&q=85",
                            ev.getPrice(), 14, "belted_trench");
                    changed = false;
                }
            } else if (lower.contains("cashmere knit")) {
                if (!"Tops & Blouses".equals(ev.getEventType())) {
                    ev.setEventType("Tops & Blouses");
                    changed = true;
                }
                if (ev.isNeedsImage()) {
                    assignVerifiedPhotoAndVariant(ev, "Pearl Heather", "#D8D3CC",
                            "https://images.unsplash.com/photo-1574201635302-388dd92a4c3f?auto=format&fit=crop&w=1000&q=85",
                            ev.getPrice(), 12, "wrap_midi");
                    changed = false;
                }
            } else if (lower.contains("ivory linen tailored co-ord set")) {
                if (!"Co-ord Sets".equals(ev.getEventType())) {
                    ev.setEventType("Co-ord Sets");
                    changed = true;
                }
                if (ev.isNeedsImage()) {
                    assignVerifiedPhotoAndVariant(ev, "Alabaster Ivory", "#F4F1EA",
                            "https://images.unsplash.com/photo-1619473792839-1d3b0355a7c8?auto=format&fit=crop&w=1000&q=85",
                            ev.getPrice(), 10, "wrap_midi");
                    changed = false;
                }
            } else if (lower.contains("sartorial high-waist resort linen shorts")) {
                if (!"Shorts".equals(ev.getEventType())) {
                    ev.setEventType("Shorts");
                    changed = true;
                }
                if (ev.isNeedsImage()) {
                    assignVerifiedPhotoAndVariant(ev, "Ivory Linen", "#F6F3EC",
                            "https://images.unsplash.com/photo-1789110854417-28997be7605f?auto=format&fit=crop&w=1000&q=85",
                            ev.getPrice(), 14, "wrap_midi");
                    changed = false;
                }
            } else {
                // Normalize legacy department names on remaining products (Tops -> Tops & Blouses, etc.)
                String normCat = CategoryService.normalizeCategoryName(ev.getEventType());
                if (normCat != null && CategoryService.isCanonicalCategory(normCat)
                        && !normCat.equals(ev.getEventType())) {
                    ev.setEventType(normCat);
                    changed = true;
                }
            }

            // Ensure availableSizes & availableColors are always populated for accurate filters
            if (ev.getAvailableSizes() == null || ev.getAvailableSizes().isBlank()) {
                String defaultSizes = "Accessories".equalsIgnoreCase(ev.getEventType()) ? "OS"
                        : ("Menswear".equalsIgnoreCase(ev.getEventType()) ? "S,M,L,XL" : "XS,S,M,L,XL");
                ev.setAvailableSizes(defaultSizes);
                changed = true;
            }
            if (ev.getAvailableColors() == null || ev.getAvailableColors().isBlank()) {
                List<GarmentVariant> vs = variantRepository.findByEventIdOrderByIdAsc(ev.getId());
                if (!vs.isEmpty()) {
                    String colors = vs.stream()
                            .map(GarmentVariant::getColorName)
                            .filter(Objects::nonNull)
                            .distinct()
                            .reduce((a, b) -> a + ", " + b)
                            .orElse("Signature");
                    ev.setAvailableColors(colors);
                    changed = true;
                }
            }

            if (changed) {
                eventRepository.save(ev);
            }
        }
    }

    private void assignVerifiedPhotoAndVariant(Product ev, String colorName, String colorHex,
                                               String imgUrl, Double price, Integer stock,
                                               String silhouette) {
        GarmentVariant v = ensureVerifiedVariant(ev, colorName, colorHex, imgUrl, price, stock, silhouette, true);
        setOnlyDefaultVariant(ev.getId(), v.getId());
        if (productImageRepository.findByEventIdOrdered(ev.getId()).isEmpty()) {
            registerVerifiedProductImage(ev, v, "FRONT", imgUrl, ev.getEventName() + " — " + colorName + " (Front)", 0, true);
        }
        ev.setAvailableColors(colorName);
        if (ev.getAvailableSizes() == null || ev.getAvailableSizes().isBlank()) {
            ev.setAvailableSizes("Accessories".equalsIgnoreCase(ev.getEventType()) ? "OS"
                    : ("Menswear".equalsIgnoreCase(ev.getEventType()) ? "S,M,L,XL" : "XS,S,M,L,XL"));
        }
        markVerified(ev, imgUrl, null);
    }

    /**
     * Ensures every one of the 10 canonical categories has at least 6 distinct products (61 total).
     * All newly added entries are strictly marked DRAFT so they are NEVER published as real
     * purchasable inventory until an administrator verifies their photo, LKR price, and physical stock.
     */
    private void seedMinimumDraftProductsPerCategory() {
        record DraftSpec(String name, String category, double price, String colorName, String colorHex,
                         String sizes, String photoId, String description) {}

        List<DraftSpec> drafts = List.of(
                // 1. Dresses (+3 drafts -> 3 published + 3 drafts = 6)
                new DraftSpec("Champagne Bias-Cut Silk Midi Dress", "Dresses", 42500.0,
                        "Champagne Ivory", "#E8DCC8", "XS,S,M,L", "1733043014211-8d699f6a82b1",
                        "Fluid bias-cut Mulberry silk midi dress draped cleanly through the waist with delicate French seams."),
                new DraftSpec("Ochre Belted Linen Shirt Midi Dress", "Dresses", 28500.0,
                        "Warm Ochre", "#C89B3C", "XS,S,M,L,XL", "1789111161022-1970ba92f3b9",
                        "Sleeveless European linen button-down midi dress sculpted with a matching self-tie waist belt."),
                new DraftSpec("Sage Botanical Slip Midi Dress", "Dresses", 31000.0,
                        "Celadon Sage", "#8FA695", "XS,S,M,L", "1789110519607-6176d668fb72",
                        "Minimalist spaghetti-strap midi slip dress in breathable botanical-dyed cupro silk blend."),

                // 2. Tops & Blouses (+2 drafts -> 5 published + 2 drafts = 7)
                new DraftSpec("Crisp Poplin Atelier Button Blouse", "Tops & Blouses", 18500.0,
                        "Optic White", "#F9F8F6", "XS,S,M,L,XL", "1600884350802-c6d0bf14dcc6",
                        "Relaxed-tailored long-sleeve cotton poplin blouse with concealed placket and mother-of-pearl cuffs."),
                new DraftSpec("Ivory Ruffled Broderie Silk Blouse", "Tops & Blouses", 24500.0,
                        "Ivory Cream", "#F5F1E8", "XS,S,M,L", "1778826971124-c5ee892e266e",
                        "Romantic ivory blouse crafted from featherlight silk-cotton voile with artisanal sculpted ruffles."),

                // 3. Trousers & Pants (+3 drafts -> 3 published + 3 drafts = 6)
                new DraftSpec("Olive Tailored Wide-Leg Trousers", "Trousers & Pants", 24500.0,
                        "Olive Moss", "#556B2F", "XS,S,M,L,XL", "1687825515654-23620796760c",
                        "High-rise tailored wide-leg trousers in structured olive twill with crisp front pleats."),
                new DraftSpec("Ivory Pinstripe High-Waist Trousers", "Trousers & Pants", 26500.0,
                        "Ivory Pinstripe", "#F4F2EC", "XS,S,M,L", "1789110854083-e4752bded644",
                        "Elongated high-waisted ivory trousers traced with fine charcoal vertical pinstripes."),
                new DraftSpec("Sage Cropped Resort Linen Pants", "Trousers & Pants", 19500.0,
                        "Celadon Sage", "#8CA08E", "XS,S,M,L,XL", "1789110520410-4fce7246f844",
                        "Breathable ankle-cropped European linen pants finished with a tonal braided drawstring waist."),

                // 4. Denim & Jeans (+4 drafts -> 2 published + 4 drafts = 6)
                new DraftSpec("Classic Mid-Wash Straight Denim Jeans", "Denim & Jeans", 21500.0,
                        "Heritage Indigo", "#3B5978", "XS,S,M,L,XL", "1714143136372-ddaf8b606da7",
                        "13oz Japanese cotton straight-leg jeans in a balanced heritage mid-indigo rinse."),
                new DraftSpec("Vintage Indigo High-Rise Jeans", "Denim & Jeans", 23000.0,
                        "Vintage Wash", "#4E6E8E", "XS,S,M,L", "1602293589930-45aad59ba3ab",
                        "Sculpted high-rise five-pocket jeans cut from rigid non-stretch organic cotton denim."),
                new DraftSpec("Belted Wide-Leg Indigo Denim Jeans", "Denim & Jeans", 25500.0,
                        "Deep Indigo", "#273B59", "XS,S,M,L,XL", "1789110854236-8de32351d62a",
                        "Trouser-inspired wide-leg indigo denim jeans tailored with a waist tie belt and clean hem."),
                new DraftSpec("Washed Selvedge Relaxed Fit Jeans", "Denim & Jeans", 22500.0,
                        "Stone Indigo", "#5B7692", "S,M,L,XL", "1576995853123-5a10305d93c0",
                        "Relaxed-leg selvedge denim gently stone-washed for an effortless broken-in finish."),

                // 5. Co-ord Sets (+4 drafts -> 2 published + 4 drafts = 6)
                new DraftSpec("Noir Tailored Two-Piece Suit Co-ord Set", "Co-ord Sets", 38500.0,
                        "Noir Obsidian", "#171717", "XS,S,M,L", "1584273143981-41c073dfe8f8",
                        "Matched architectural noir blazer and full-length tailored trouser set cut from Italian wool crepe."),
                new DraftSpec("Midnight Minimalist Jersey Co-ord Set", "Co-ord Sets", 26500.0,
                        "Midnight Noir", "#1F1F1F", "XS,S,M,L,XL", "1614786269829-d24616faf56d",
                        "Sleek all-black long-sleeve fitted top paired with matching high-waist fluid trousers."),
                new DraftSpec("Celadon Belted Linen Resort Co-ord Set", "Co-ord Sets", 29500.0,
                        "Celadon Mist", "#9BB5B0", "XS,S,M,L", "1612215326956-c2bb6228c72d",
                        "Two-piece resort linen tunic and matching relaxed trousers in tranquil celadon mist."),
                new DraftSpec("Slate Sartorial Blazer Co-ord Set", "Co-ord Sets", 41000.0,
                        "Slate Grey", "#6E7175", "XS,S,M,L", "1604904612715-47bf9d9bc670",
                        "Structured double-vented slate blazer paired with coordinating high-waist tailoring."),

                // 6. Skirts (+4 drafts -> 2 published + 4 drafts = 6)
                new DraftSpec("Porcelain Floral Linen Midi Skirt", "Skirts", 15500.0,
                        "Porcelain Blue", "#DCE6F1", "XS,S,M,L", "1789110854735-67c4e4737aa2",
                        "Breezy A-line linen midi skirt printed in delicate porcelain-blue botanical motifs."),
                new DraftSpec("Crisp Ivory A-Line Cotton Midi Skirt", "Skirts", 14800.0,
                        "Crisp Ivory", "#FAF8F4", "XS,S,M,L,XL", "1786641746094-d7f82c3c5ef8",
                        "Clean high-waisted ivory cotton poplin midi skirt with architectural side pockets."),
                new DraftSpec("Broderie Anglaise White Lace Midi Skirt", "Skirts", 18900.0,
                        "Alabaster Lace", "#F7F5F0", "XS,S,M,L", "1786641982527-f14ae5685e6e",
                        "Hand-finished white eyelet broderie midi skirt lined in pure breathable cotton voile."),
                new DraftSpec("Warm Camel Linen Wrap Midi Skirt", "Skirts", 16200.0,
                        "Warm Camel", "#B08458", "XS,S,M,L", "1618244942912-7351be026e8b",
                        "Warm camel European linen midi skirt with clean front drape for daytime elegance."),

                // 7. Shorts (+4 drafts -> 2 published + 4 drafts = 6)
                new DraftSpec("Alabaster Tailored Resort Shorts", "Shorts", 10500.0,
                        "Alabaster White", "#FAF8F5", "XS,S,M,L", "1789110519985-b1bce47eb35d",
                        "Crisp high-waisted alabaster resort shorts tailored with sharp trouser-style pockets."),
                new DraftSpec("Forest Emerald Tailored Cotton Shorts", "Shorts", 11800.0,
                        "Forest Emerald", "#1E4D3B", "XS,S,M,L,XL", "1789110519919-ac034e2a0986",
                        "Deep emerald brushed-cotton tailored shorts with mid-thigh editorial silhouette."),
                new DraftSpec("Cream Crochet Drawstring Resort Shorts", "Shorts", 12400.0,
                        "Natural Cream", "#EFE8D8", "XS,S,M,L", "1789110521184-7bd44a7103fa",
                        "Open-knit natural cotton crochet resort shorts with scalloped hem and waist tie."),
                new DraftSpec("Pearl-Trim Midnight Denim Shorts", "Shorts", 13200.0,
                        "Midnight Indigo", "#243044", "XS,S,M,L", "1789110854900-b088e04d8c88",
                        "Dark-wash structured cotton denim shorts accented with understated faux-pearl studs."),

                // 8. Menswear (+2 drafts -> 4 published + 2 drafts = 6)
                new DraftSpec("Colombo Linen Resort Dress Shirt", "Menswear", 18500.0,
                        "Optic White", "#FAF8F5", "S,M,L,XL", "1627686011747-74adda3d2343",
                        "Breathable pure Irish linen long-sleeve men's shirt tailored for Sri Lankan warm evenings."),
                new DraftSpec("Sand Linen Double-Breasted Resort Suit", "Menswear", 68000.0,
                        "Warm Taupe", "#9C8570", "S,M,L,XL", "1712773663204-9dce38ddae57",
                        "Half-canvassed sand taupe linen-wool suit tailored with peak lapels and horn buttons."),

                // 9. Basics (+4 drafts -> 2 published + 4 drafts = 6)
                new DraftSpec("Organic Cotton Studio White Crew Tee", "Basics", 9500.0,
                        "Chalk White", "#F9F8F6", "XS,S,M,L,XL", "1778671394516-8270eac13c42",
                        "220 GSM combed organic cotton crew-neck tee with reinforced ribbed collar."),
                new DraftSpec("Alabaster Ribbed Sleeveless Essential Tank", "Basics", 8800.0,
                        "Alabaster", "#F4F1EA", "XS,S,M,L", "1598554793905-075f7b355cd9",
                        "Sculpted high-neck sleeveless tank crafted from fine-ribbed stretch cotton jersey."),
                new DraftSpec("Charcoal Heavy-Jersey Everyday Tee", "Basics", 10500.0,
                        "Charcoal Noir", "#232323", "XS,S,M,L,XL", "1610502778270-c5c6f4c7d575",
                        "Structured heavyweight charcoal-noir cotton tee cut for a clean boxy drape."),
                new DraftSpec("Fine-Gauge Espresso Knit Essential Pullover", "Basics", 16500.0,
                        "Espresso Brown", "#5C3A29", "XS,S,M,L", "1773747310662-e7cc9e681226",
                        "Lightweight fine-gauge merino-cotton knit pullover in rich espresso brown."),

                // 10. Accessories (+4 drafts -> 2 published + 4 drafts = 6)
                new DraftSpec("Noir Acetate Atelier Sunglasses", "Accessories", 18500.0,
                        "Obsidian Noir", "#171717", "OS", "1610136649349-0f646f318053",
                        "Hand-polished Mazzucchelli noir acetate sunglasses fitted with UV400 polarized lenses."),
                new DraftSpec("Handcrafted Saddle Calfskin Waist Belt", "Accessories", 14500.0,
                        "Chestnut Leather", "#7C4B2A", "S,M,L", "1664286074176-5206ee5dc878",
                        "Vegetable-tanned full-grain chestnut calfskin belt with brushed antique brass buckle."),
                new DraftSpec("Cognac Sculpted Leather Shoulder Bag", "Accessories", 34500.0,
                        "Cognac Tan", "#9C5A34", "OS", "1760624294469-550753ec203a",
                        "Minimalist structured cognac calfskin shoulder bag lined in soft tonal suede."),
                new DraftSpec("Botanical Printed Silk Atelier Scarf", "Accessories", 12800.0,
                        "Ivory Botanical", "#EDE6D8", "OS", "1777795530497-205664bbd965",
                        "Hand-rolled 16-momme Mulberry silk twill square scarf printed in limited botanical artwork.")
        );

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        for (DraftSpec spec : drafts) {
            Optional<Product> existing = eventRepository.findFirstByEventNameIgnoreCase(spec.name());
            if (existing.isPresent()) {
                // Keep any admin edits (including if admin already published it!)
                continue;
            }
            String imgUrl = "https://images.unsplash.com/photo-" + spec.photoId() + "?auto=format&fit=crop&w=1000&q=85";

            Product ev = new Product();
            ev.setEventName(spec.name());
            ev.setName(spec.name());
            ev.setEventType(spec.category());
            ev.setPrice(spec.price());
            ev.setDescription(spec.description());
            ev.setImageUrl(imgUrl);
            ev.setImageStatus("VERIFIED");
            ev.setPublicationStatus("DRAFT");
            ev.setImageAuditNote("Draft catalog preview — verify studio photo, LKR price, and physical inventory in Admin before publishing.");
            ev.setAvailableSizes(spec.sizes());
            ev.setAvailableColors(spec.colorName());
            ev.setMaxCapacity(12);
            ev.setBookedSeats(0);
            ev.setCurrentBookings(0);
            ev.setVenue("Flagship Store, Colombo 07");
            ev.setLocation("Colombo Atelier");
            ev.setOrganizer("LUNVA Atelier");
            ev.setContactInfo("concierge@lunva-fashion.com");
            ev.setEventDate(now);
            ev.setStartDate(today);
            ev.setEndDate(today.plusMonths(6));

            Product saved = eventRepository.save(ev);
            GarmentVariant variant = ensureVerifiedVariant(saved, spec.colorName(), spec.colorHex(), imgUrl,
                    spec.price(), 12, "wrap_midi", true);
            setOnlyDefaultVariant(saved.getId(), variant.getId());
            registerVerifiedProductImage(saved, variant, "FRONT", imgUrl,
                    spec.name() + " — " + spec.colorName() + " (Front)", 0, true);
        }
    }

    /**
     * One-time audited migration of the DINEE catalog:
     * - Preserves every existing product & real product name (never deletes products)
     * - Eliminates cross-product duplicate images & third-party branded photos
     * - Populates normalized `product_images` rows with productId + variantId
     */
    private void migrateVerifiedProductImageCatalog() {
        List<Product> events = eventRepository.findAll();

        for (Product ev : events) {
            String name = ev.getEventName() != null ? ev.getEventName().trim() : "";
            String lower = name.toLowerCase();

            ev.setSecondaryImageUrl(null);
            List<GarmentVariant> variants = variantRepository.findByEventIdOrderByIdAsc(ev.getId());
            for (GarmentVariant v : variants) {
                v.setFrontImageUrl(null);
                v.setBackImageUrl(null);
                v.setSideImageUrl(null);
                variantRepository.save(v);
            }

            if (lower.contains("ethereal pleated silk maxi dress")) {
                String img = "https://images.unsplash.com/photo-1595777457583-95e059d581b8?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Dresses");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Crimson Silk", "#A81C2E", img,
                        ev.getPrice(), 14, "maxi_pleated", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Crimson Silk (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("sculpted linen wrap midi dress")) {
                String ecruImg = "https://images.unsplash.com/photo-1496747611176-843222e1e57c?auto=format&fit=crop&w=1000&q=85";
                String rustImg = "https://images.unsplash.com/photo-1572804013309-59a88b7e92f1?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Dresses");
                GarmentVariant vEcru = ensureVerifiedVariant(ev, "Natural Ecru", "#FAF8F5", ecruImg,
                        ev.getPrice(), 12, "wrap_midi", true);
                GarmentVariant vRust = ensureVerifiedVariant(ev, "Terracotta Rust", "#C2593F", rustImg,
                        ev.getPrice(), 7, "wrap_midi", false);
                setOnlyDefaultVariant(ev.getId(), vEcru.getId());
                registerVerifiedProductImage(ev, vEcru, "FRONT", ecruImg, name + " — Natural Ecru (Front)", 0, true);
                registerVerifiedProductImage(ev, vRust, "FRONT", rustImg, name + " — Terracotta Rust (Front)", 1, false);
                markVerified(ev, ecruImg, rustImg);

            } else if (lower.contains("royal amethyst off-shoulder evening gown")) {
                String img = "https://images.unsplash.com/photo-1566174053879-31528523f8ae?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Dresses");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Royal Amethyst", "#4B2E83", img,
                        ev.getPrice(), 7, "evening_gown", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Royal Amethyst (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("merino wool tailored suit jacket")) {
                String navyImg = "https://images.unsplash.com/photo-1507679799987-c73779587ccf?auto=format&fit=crop&w=1000&q=85";
                String cobaltImg = "https://images.unsplash.com/photo-1617137984095-74e4e5e3613f?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Menswear");
                GarmentVariant vNavy = ensureVerifiedVariant(ev, "Midnight Navy", "#1C2541", navyImg,
                        ev.getPrice(), 12, "belted_trench", true);
                GarmentVariant vCobalt = ensureVerifiedVariant(ev, "Royal Cobalt", "#1D3E8A", cobaltImg,
                        ev.getPrice(), 9, "belted_trench", false);
                setOnlyDefaultVariant(ev.getId(), vNavy.getId());
                registerVerifiedProductImage(ev, vNavy, "FRONT", navyImg, name + " — Midnight Navy (Front)", 0, true);
                registerVerifiedProductImage(ev, vCobalt, "FRONT", cobaltImg, name + " — Royal Cobalt (Front)", 1, false);
                markVerified(ev, navyImg, cobaltImg);

            } else if (lower.contains("camp-collar linen shirt")) {
                String img = "https://images.unsplash.com/photo-1596755094514-f87e34085b2c?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Menswear");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Indigo Micro-Dot", "#355070", img,
                        ev.getPrice(), 12, "belted_trench", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Indigo Micro-Dot (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("poplin cotton oxford shirt")) {
                String img = "https://images.unsplash.com/photo-1602810318383-e386cc2a3ccf?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Menswear");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Crisp Ivory & Navy", "#F5F2EB", img,
                        ev.getPrice(), 14, "belted_trench", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Crisp Poplin Oxford (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("alabaster sculpted sleeveless top")) {
                String img = "https://images.unsplash.com/photo-1598554747436-c9293d6a588f?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Tops & Blouses");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Alabaster Ivory", "#FAF8F5", img,
                        ev.getPrice(), 12, "wrap_midi", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Alabaster Ivory (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("silk georgette pleated blouse")) {
                String img = "https://images.unsplash.com/photo-1551163943-3f6a855d1153?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Tops & Blouses");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Champagne Pearl", "#E6D5BC", img,
                        ev.getPrice(), 14, "wrap_midi", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Champagne Pearl (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("supima cotton heavyweight tee")) {
                String img = "https://images.unsplash.com/photo-1581655353564-df123a1eb820?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Basics");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Optic White", "#FAF8F5", img,
                        ev.getPrice(), 20, "wrap_midi", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Optic White (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("selvedge raw denim straight jeans")) {
                String img = "https://images.unsplash.com/photo-1541099649105-f69ad21f3246?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Denim & Jeans");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Raw Indigo", "#24344D", img,
                        ev.getPrice(), 13, "belted_trench", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Raw Indigo (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("pleated high-waisted wool trousers")) {
                String img = "https://images.unsplash.com/photo-1594633312681-425c7b97ccd1?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Trousers & Pants");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Sandstone Beige", "#CBBBA0", img,
                        ev.getPrice(), 14, "belted_trench", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Sandstone Beige (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("sartorial straight-fit tailored trousers")) {
                String img = "https://images.unsplash.com/photo-1584865288642-42078afe6942?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Trousers & Pants");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Charcoal Slate", "#2B2B2B", img,
                        ev.getPrice(), 12, "belted_trench", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Charcoal Slate (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("champagne pleated silk midi skirt")) {
                String img = "https://images.unsplash.com/photo-1577900232427-18219b9166a0?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Skirts");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Champagne Gold", "#C8A879", img,
                        ev.getPrice(), 12, "maxi_pleated", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Champagne Gold (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("noir architectural pleated a-line skirt")) {
                String img = "https://images.unsplash.com/photo-1583496661160-fb5886a0aaaa?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Skirts");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Noir Obsidian", "#111111", img,
                        ev.getPrice(), 9, "maxi_pleated", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Noir Obsidian (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("crimson polka silk resort co-ord set")) {
                String img = "https://images.unsplash.com/photo-1502716119720-b23a93e5fe1b?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Co-ord Sets");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Crimson Rouge", "#9B1B30", img,
                        ev.getPrice(), 8, "wrap_midi", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Crimson Rouge (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("selvedge denim summer shorts")) {
                String img = "https://images.unsplash.com/photo-1591195853828-11db59a44f6b?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Shorts");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Vintage Indigo", "#3A506B", img,
                        ev.getPrice(), 11, "wrap_midi", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Vintage Indigo (Front)", 0, true);
                markVerified(ev, img, null);

            } else if (lower.contains("maison gold-buckle calfskin top-handle bag")) {
                String img = "https://images.unsplash.com/photo-1584917865442-de89df76afd3?auto=format&fit=crop&w=1000&q=85";
                ev.setEventType("Accessories");
                GarmentVariant vDefault = ensureVerifiedVariant(ev, "Cognac Sienna", "#9E3B2E", img,
                        ev.getPrice(), 10, "belted_trench", true);
                setOnlyDefaultVariant(ev.getId(), vDefault.getId());
                registerVerifiedProductImage(ev, vDefault, "FRONT", img, name + " — Cognac Sienna (Front)", 0, true);
                markVerified(ev, img, null);

            } else {
                if (ev.getImageUrl() != null && !ev.getImageUrl().isBlank()) {
                    ev.setImageStatus("VERIFIED");
                    registerVerifiedProductImage(ev, null, "FRONT", ev.getImageUrl().trim(), name + " — Front View", 0, true);
                    eventRepository.save(ev);
                } else {
                    markNeedsImage(ev, "Upload verified garment photography in Image Studio.");
                }
            }
        }
    }

    private void markVerified(Product ev, String primaryUrl, String secondaryUrl) {
        ev.setImageUrl(primaryUrl);
        ev.setSecondaryImageUrl(secondaryUrl);
        ev.setImageStatus("VERIFIED");
        ev.setImageAuditNote(null);
        eventRepository.save(ev);
    }

    private void markNeedsImage(Product ev, String auditNote) {
        productImageRepository.deleteByEventId(ev.getId());
        productImageRepository.flush();
        for (GarmentVariant v : variantRepository.findByEventIdOrderByIdAsc(ev.getId())) {
            v.setFrontImageUrl(null);
            v.setBackImageUrl(null);
            v.setSideImageUrl(null);
            variantRepository.save(v);
        }
        ev.setImageUrl(null);
        ev.setSecondaryImageUrl(null);
        ev.setImageStatus("IMAGE_REQUIRED");
        ev.setPublicationStatus("DRAFT");
        ev.setImageAuditNote(auditNote);
        eventRepository.save(ev);
    }

    private GarmentVariant ensureVerifiedVariant(Product event, String colorName, String colorHex,
                                                 String frontImg, Double price, Integer stock,
                                                 String threeSilhouette, boolean isDefault) {
        Optional<GarmentVariant> opt = variantRepository.findByEventIdAndColorNameIgnoreCase(event.getId(), colorName);
        GarmentVariant v = opt.orElseGet(GarmentVariant::new);
        v.setEvent(event);
        v.setColorName(colorName);
        v.setColorHex(colorHex);
        v.setFrontImageUrl(frontImg);
        v.setBackImageUrl(null);
        v.setSideImageUrl(null);
        v.setPrice(price != null ? price : event.getPrice());
        v.setStockUnits(stock != null ? stock : 10);
        v.setThreeSilhouette(threeSilhouette);
        v.setThreeColorHex(colorHex);
        v.setIsDefault(isDefault);
        v.setIsAvailable(true);
        return variantRepository.save(v);
    }

    private void setOnlyDefaultVariant(Long eventId, Long defaultVariantId) {
        List<GarmentVariant> all = variantRepository.findByEventIdOrderByIdAsc(eventId);
        for (GarmentVariant v : all) {
            boolean shouldBeDef = v.getId().equals(defaultVariantId);
            if (!Boolean.valueOf(shouldBeDef).equals(v.getIsDefault())) {
                v.setIsDefault(shouldBeDef);
                variantRepository.save(v);
            }
        }
    }

    private void registerVerifiedProductImage(Product ev, GarmentVariant variant, String viewType,
                                              String url, String altText, int order, boolean isPrimary) {
        ProductImage pi = new ProductImage(
                ev, variant, viewType, url,
                ProductImageService.normalizeImageUrl(url),
                altText, order, isPrimary, true
        );
        productImageRepository.save(pi);
    }

    private void seedCoupons() {
        try {
            Optional<Coupon> legacyCoupon = couponRepository.findByCodeIgnoreCase("DINEE10");
            if (legacyCoupon.isPresent()) {
                Coupon c = legacyCoupon.get();
                if (couponRepository.findByCodeIgnoreCase("LUNVA10").isEmpty()) {
                    c.setCode("LUNVA10");
                    c.setDescription("10% off your first LUNVA atelier acquisition over LKR 10,000");
                    couponRepository.save(c);
                } else {
                    couponRepository.delete(c);
                }
            }
            ensureCoupon("LUNVA10", "10% off your first LUNVA atelier acquisition over LKR 10,000", 10.0, null, 10000.0);
            ensureCoupon("LUXE10", "10% off orders over LKR 10,000", 10.0, null, 10000.0);
            ensureCoupon("ATELIER15", "15% off orders over LKR 25,000", 15.0, null, 25000.0);
            ensureCoupon("WELCOME5000", "LKR 5,000 off orders over LKR 30,000", null, 5000.0, 30000.0);
            ensureCoupon("VIP20", "20% off orders over LKR 50,000", 20.0, null, 50000.0);
        } catch (Exception ex) {
            System.err.println("Error seeding coupons: " + ex.getMessage());
        }
    }

    private void synchronizeBrandMetadataToLunva() {
        try {
            for (Coupon c : couponRepository.findAll()) {
                boolean changed = false;
                if (c.getCode() != null && c.getCode().toUpperCase().contains("DINEE")) {
                    c.setCode(c.getCode().replaceAll("(?i)DINEE", "LUNVA"));
                    changed = true;
                }
                if (c.getDescription() != null && c.getDescription().toUpperCase().contains("DINEE")) {
                    c.setDescription(c.getDescription().replaceAll("(?i)DINEE", "LUNVA"));
                    changed = true;
                }
                if (changed) couponRepository.save(c);
            }
            for (Category cat : categoryRepository.findAll()) {
                if (cat.getDescription() != null && cat.getDescription().toUpperCase().contains("DINEE")) {
                    cat.setDescription(cat.getDescription().replaceAll("(?i)DINEE", "LUNVA"));
                    categoryRepository.save(cat);
                }
            }
            for (DeliverySetting ds : deliverySettingRepository.findAll()) {
                if (ds.getBankAccountName() != null && ds.getBankAccountName().toUpperCase().contains("DINEE")) {
                    ds.setBankAccountName(ds.getBankAccountName().replaceAll("(?i)DINEE", "LUNVA"));
                    deliverySettingRepository.save(ds);
                }
            }
            for (Product ev : eventRepository.findAll()) {
                boolean changed = false;
                if (ev.getOrganizer() != null && ev.getOrganizer().toUpperCase().contains("DINEE")) {
                    ev.setOrganizer(ev.getOrganizer().replaceAll("(?i)DINEE", "LUNVA"));
                    changed = true;
                }
                if (ev.getContactInfo() != null && ev.getContactInfo().toLowerCase().contains("dinee")) {
                    ev.setContactInfo(ev.getContactInfo().replaceAll("(?i)dinee", "lunva"));
                    changed = true;
                }
                if (ev.getVenue() != null && ev.getVenue().toUpperCase().contains("DINEE")) {
                    ev.setVenue(ev.getVenue().replaceAll("(?i)DINEE", "LUNVA"));
                    changed = true;
                }
                if (changed) eventRepository.save(ev);
            }
            for (User u : userRepository.findAll()) {
                boolean changed = false;
                if (u.getFirstName() != null && "DINEE".equalsIgnoreCase(u.getFirstName().trim())) {
                    u.setFirstName("LUNVA");
                    changed = true;
                }
                if (changed) userRepository.save(u);
            }
            for (Order b : bookingRepository.findAll()) {
                boolean changed = false;
                if (b.getBookingName() != null && b.getBookingName().toUpperCase().contains("DINEE")) {
                    b.setBookingName(b.getBookingName().replaceAll("(?i)DINEE", "LUNVA"));
                    changed = true;
                }
                if (b.getCourierName() != null && b.getCourierName().toUpperCase().contains("DINEE")) {
                    b.setCourierName(b.getCourierName().replaceAll("(?i)DINEE", "LUNVA"));
                    changed = true;
                }
                if (changed) bookingRepository.save(b);
            }
            for (OrderStatusHistory h : orderStatusHistoryRepository.findAll()) {
                boolean changed = false;
                if (h.getLocation() != null && h.getLocation().toUpperCase().contains("DINEE")) {
                    h.setLocation(h.getLocation().replaceAll("(?i)DINEE", "LUNVA"));
                    changed = true;
                }
                if (h.getStatusDescription() != null && h.getStatusDescription().toUpperCase().contains("DINEE")) {
                    h.setStatusDescription(h.getStatusDescription().replaceAll("(?i)DINEE", "LUNVA"));
                    changed = true;
                }
                if (changed) orderStatusHistoryRepository.save(h);
            }
            for (NotificationLog nl : notificationLogRepository.findAll()) {
                boolean changed = false;
                if (nl.getTitle() != null && nl.getTitle().toUpperCase().contains("DINEE")) {
                    nl.setTitle(nl.getTitle().replaceAll("(?i)DINEE", "LUNVA"));
                    changed = true;
                }
                if (nl.getMessage() != null && nl.getMessage().toLowerCase().contains("dinee")) {
                    nl.setMessage(nl.getMessage().replaceAll("(?i)dinee\\.lk", "lunva.lk").replaceAll("(?i)DINEE", "LUNVA"));
                    changed = true;
                }
                if (changed) notificationLogRepository.save(nl);
            }
        } catch (Exception ignored) {}
    }

    private void ensureCoupon(String code, String desc, Double percent, Double amount, Double minSpend) {
        if (couponRepository.findByCodeIgnoreCase(code).isEmpty()) {
            com.lunva.entity.Coupon c = new com.lunva.entity.Coupon(code, desc, percent, amount, minSpend, true);
            couponRepository.save(c);
        }
    }

    private void seedDefaultCashierAccount() {
        try {
            Optional<User> cashierOpt = userRepository.findByEmail("cashier@lunva.lk");
            if (cashierOpt.isEmpty()) {
                if (bootstrapCashierPassword == null || bootstrapCashierPassword.isBlank()) {
                    System.err.println("[LUNVA SECURITY] No cashier@lunva.lk account found and LUNVA_CASHIER_PASSWORD is not set. Set LUNVA_CASHIER_PASSWORD to bootstrap an initial cashier.");
                    return;
                }
                User cashier = new User(
                        "Nethmi",
                        "Silva",
                        "cashier@lunva.lk",
                        passwordEncoder.encode(bootstrapCashierPassword.trim())
                );
                cashier.setPhoneNumber("0774568901");
                cashier.setRole("ROLE_CASHIER");
                cashier.setMembershipTier("STAFF");
                cashier.setLoyaltyPoints(0);
                cashier.setCity("Colombo 07");
                cashier.setDistrict("Colombo");
                cashier.setAddress("LUNVA Flagship Store, Cinnamon Gardens");
                cashier.setIsActive(true);
                userRepository.save(cashier);
            } else {
                User c = cashierOpt.get();
                if (!"ROLE_CASHIER".equals(c.getRole())) {
                    c.setRole("ROLE_CASHIER");
                    userRepository.save(c);
                }
            }
        } catch (Exception ignored) {}
    }

    private void backfillProductSkusAndGenders() {
        try {
            for (Product ev : eventRepository.findAll()) {
                boolean changed = false;
                if (ev.getId() != null) {
                    String expectedSku = String.format("LNV-%04d", ev.getId());
                    String expectedBarcode = String.format("890100%06d", ev.getId());
                    if (ev.getSku() == null || ev.getSku().equals("LNV-NEW")) {
                        ev.setSku(expectedSku);
                        changed = true;
                    }
                    if (ev.getBarcode() == null) {
                        ev.setBarcode(expectedBarcode);
                        changed = true;
                    }
                }
                if (ev.getLowStockThreshold() == null) {
                    ev.setLowStockThreshold(5);
                    changed = true;
                }
                if (ev.getGender() != null) {
                    // Persist inferred gender cleanly if column was null in DB
                    ev.setGender(ev.getGender());
                    changed = true;
                }
                if (changed) eventRepository.save(ev);
            }
            for (Category cat : categoryRepository.findAll()) {
                String p = cat.getParentName() != null ? cat.getParentName().toLowerCase() : "";
                String s = cat.getSlug() != null ? cat.getSlug().toLowerCase() : "";
                if ((p.contains("mens") || s.startsWith("mens-")) && !"MEN".equalsIgnoreCase(cat.getGender())) {
                    cat.setGender("MEN");
                } else {
                    cat.setGender(cat.getGender());
                }
                categoryRepository.save(cat);
            }
            for (Order b : bookingRepository.findAll()) {
                if (b.getOrderChannel() == null || b.getOrderChannel().isBlank()) {
                    b.setOrderChannel("ONLINE");
                    bookingRepository.save(b);
                }
            }
        } catch (Exception ignored) {}
    }

    private void seedDefaultStoreBanners() {
        try {
            Optional<StoreBanner> existingHero = storeBannerRepository.findBySlotKeyIgnoreCase("HERO_PRIMARY");
            String defaultHeroUrl = "/images/hero/slide-1.jpg";
            if (existingHero.isEmpty()) {
                storeBannerRepository.save(new StoreBanner(
                        "HERO_PRIMARY",
                        "LUNVA Women • Season 2026 Editorial",
                        "The Art of Elegance",
                        "Sculptural tailoring, fluid Mulberry silk silhouettes, and refined essentials crafted for Colombo and beyond.",
                        "Shop Collection",
                        "/events",
                        defaultHeroUrl,
                        "All",
                        true,
                        1
                ));
            } else {
                StoreBanner hero = existingHero.get();
                if (hero.getImageUrl() == null
                        || hero.getImageUrl().contains("1551163943-3f6a855d1153")
                        || hero.getImageUrl().contains("1515886657613-9f3515b0c78f")
                        || hero.getImageUrl().contains("1483985988355-763728e1935b")) {
                    hero.setImageUrl(defaultHeroUrl);
                    storeBannerRepository.save(hero);
                }
            }
            Optional<StoreBanner> existingMid = storeBannerRepository.findBySlotKeyIgnoreCase("CAMPAIGN_MID");
            if (existingMid.isEmpty()) {
                storeBannerRepository.save(new StoreBanner(
                        "CAMPAIGN_MID",
                        "Seasonal Campaign • Colombo 07",
                        "Effortlessly LUNVA",
                        "Weightless Mulberry silk, precision European linen, and architectural cuts made for warm tropical evenings and timeless wardrobes.",
                        "Explore Campaign",
                        "/events?category=Dresses",
                        "/images/hero/slide-3.jpg",
                        "Dresses",
                        true,
                        2
                ));
            } else {
                StoreBanner mid = existingMid.get();
                if (mid.getImageUrl() != null && mid.getImageUrl().contains("1595777457583")) {
                    mid.setImageUrl("/images/hero/slide-3.jpg");
                    storeBannerRepository.save(mid);
                }
            }
            Optional<StoreBanner> existingEd = storeBannerRepository.findBySlotKeyIgnoreCase("EDITORIAL_FEATURE");
            if (existingEd.isEmpty()) {
                storeBannerRepository.save(new StoreBanner(
                        "EDITORIAL_FEATURE",
                        "Menswear & Tailoring Capsule",
                        "Modern Tailored Icons",
                        "Merino wool suiting, unstructured resort shirts, and contemporary menswear separates cut in limited small runs.",
                        "Shop Menswear",
                        "/events?category=Menswear",
                        "/images/hero/slide-2.jpg",
                        "Menswear",
                        true,
                        3
                ));
            } else {
                StoreBanner ed = existingEd.get();
                if (ed.getImageUrl() != null && ed.getImageUrl().contains("1507679799987")) {
                    ed.setImageUrl("/images/hero/slide-2.jpg");
                    storeBannerRepository.save(ed);
                }
            }
        } catch (Exception ignored) {}
    }

    /**
     * Audited visual image integrity enforcement (idempotent — preserves future Admin uploads):
     * 1. Aligns gender on male-modeled Sartorial Straight-Fit Tailored Trousers -> MEN.
     * 2. Consolidates duplicate-garment back view (photo-1786641746094) onto Broderie Anglaise White Lace Midi Skirt as BACK angle.
     * 3. Flags visually mismatched stock photographs as IMAGE_REQUIRED + DRAFT (unpublished) rather than assigning random photos.
     * 4. Removes leftover unphotographed phantom colour variants on verified products so every selectable swatch displays real photography.
     */
    private void enforceVerifiedProductImageIntegrity() {
        List<Product> allEvents = eventRepository.findAll();

        // A. Move duplicate-garment back angle (1786641746094) from Crisp Ivory A-Line Cotton Midi Skirt -> Broderie Anglaise White Lace Midi Skirt (BACK)
        Product ivorySkirt = allEvents.stream()
                .filter(e -> e.getEventName() != null && e.getEventName().toLowerCase().contains("crisp ivory a-line cotton midi skirt"))
                .findFirst().orElse(null);
        Product broderieSkirt = allEvents.stream()
                .filter(e -> e.getEventName() != null && e.getEventName().toLowerCase().contains("broderie anglaise white lace midi skirt"))
                .findFirst().orElse(null);

        if (ivorySkirt != null && ivorySkirt.getImageUrl() != null && ivorySkirt.getImageUrl().contains("1786641746094-d7f82c3c5ef8")) {
            String backAngleUrl = "https://images.unsplash.com/photo-1786641746094-d7f82c3c5ef8?auto=format&fit=crop&w=1000&q=85";
            markNeedsImage(ivorySkirt, "Image Required — prior photo was the alternate angle of Broderie Anglaise White Lace Midi Skirt. Upload a unique crisp ivory A-line cotton skirt photograph.");
            if (broderieSkirt != null) {
                List<ProductImage> brodImgs = productImageRepository.findByEventIdOrdered(broderieSkirt.getId());
                String backNorm = ProductImageService.normalizeImageUrl(backAngleUrl);
                boolean alreadyHasBack = brodImgs.stream().anyMatch(pi -> backNorm.equals(pi.getNormalizedUrl()));
                if (!alreadyHasBack) {
                    List<GarmentVariant> brodVars = variantRepository.findByEventIdOrderByIdAsc(broderieSkirt.getId());
                    GarmentVariant defVar = brodVars.isEmpty() ? null : brodVars.get(0);
                    registerVerifiedProductImage(broderieSkirt, defVar, "BACK", backAngleUrl,
                            broderieSkirt.getEventName() + " — Alabaster Lace (Back View)", brodImgs.size(), false);
                    if (defVar != null) {
                        defVar.setBackImageUrl(backAngleUrl);
                        variantRepository.save(defVar);
                    }
                    broderieSkirt.setSecondaryImageUrl(backAngleUrl);
                    eventRepository.save(broderieSkirt);
                }
            }
        }

        // B. Audit every product for exact known visual mismatches & gender alignment
        for (Product ev : eventRepository.findAll()) {
            String lower = ev.getEventName() != null ? ev.getEventName().toLowerCase() : "";
            String url = ev.getImageUrl() != null ? ev.getImageUrl() : "";

            // Fix MEN/WOMEN alignment on male-photographed tailored trousers
            if (lower.contains("sartorial straight-fit tailored trousers") && url.contains("1584865288642")) {
                if (!"MEN".equalsIgnoreCase(ev.getGender())) {
                    ev.setGender("MEN");
                    eventRepository.save(ev);
                }
            }

            // Clear confirmed visually mismatched stock photos -> IMAGE_REQUIRED + DRAFT (unpublished)
            if (lower.contains("selvedge raw denim straight jeans") && url.contains("1541099649105-f69ad21f3246")) {
                markNeedsImage(ev, "Image Required — prior photo showed distressed patched jeans rather than clean raw selvedge straight jeans. Upload a verified studio photo to publish.");
                continue;
            }
            if (lower.contains("wide-leg relaxed ecru jeans") && url.contains("1475178626620-a4d074967452")) {
                markNeedsImage(ev, "Image Required — prior photo showed slim blue jeans instead of wide-leg ecru jeans. Upload a verified studio photo to publish.");
                continue;
            }
            if (lower.contains("pleated high-waisted wool trousers") && url.contains("1594633312681-425c7b97ccd1")) {
                markNeedsImage(ev, "Image Required — prior photo showed dusty pink cotton drawstring pants instead of sandstone beige pleated wool trousers. Upload a verified studio photo to publish.");
                continue;
            }
            if (lower.contains("silk georgette pleated blouse") && url.contains("1551163943-3f6a855d1153")) {
                markNeedsImage(ev, "Image Required — prior dim distant portrait did not clearly show a champagne silk georgette pleated blouse. Upload a verified studio photo to publish.");
                continue;
            }
            if (lower.contains("maison gold-buckle calfskin top-handle bag") && url.contains("1584917865442-de89df76afd3")) {
                markNeedsImage(ev, "Image Required — prior photo showed a bright red silver-clasp bag instead of cognac calfskin with gold buckle. Upload a verified studio photo to publish.");
                continue;
            }
            if (lower.contains("slate sartorial blazer co-ord set") && url.contains("1604904612715-47bf9d9bc670")) {
                markNeedsImage(ev, "Image Required — prior waist-up corporate portrait did not show the full two-piece trouser co-ord set. Upload a full-length 3:4 photo to publish.");
                continue;
            }

            // Ensure any product flagged IMAGE_REQUIRED / NEEDS_IMAGE is strictly unpublished (DRAFT)
            if (ev.isNeedsImage()) {
                boolean changed = false;
                if (!"IMAGE_REQUIRED".equalsIgnoreCase(ev.getImageStatus())) {
                    ev.setImageStatus("IMAGE_REQUIRED");
                    changed = true;
                }
                if (!ev.isDraft()) {
                    ev.setPublicationStatus("DRAFT");
                    changed = true;
                }
                if (changed) eventRepository.save(ev);
                continue;
            }

            // C. Remove stale unphotographed phantom variants on verified products so every colour swatch shows genuine photography
            List<GarmentVariant> variants = variantRepository.findByEventIdOrderByIdAsc(ev.getId());
            List<GarmentVariant> photographed = variants.stream().filter(GarmentVariant::hasMatchingImages).toList();
            if (!photographed.isEmpty() && photographed.size() < variants.size()) {
                for (GarmentVariant v : variants) {
                    if (!v.hasMatchingImages()) {
                        try {
                            productImageRepository.deleteByVariantId(v.getId());
                            variantRepository.delete(v);
                        } catch (Exception ignored) {}
                    }
                }
                variantRepository.flush();
                // Ensure default flag + availableColors reflect actual verified colourways
                boolean hasDefault = photographed.stream().anyMatch(v -> Boolean.TRUE.equals(v.getIsDefault()));
                if (!hasDefault) {
                    GarmentVariant first = photographed.get(0);
                    first.setIsDefault(true);
                    variantRepository.save(first);
                }
                String realColors = photographed.stream()
                        .map(GarmentVariant::getColorName)
                        .filter(Objects::nonNull)
                        .distinct()
                        .reduce((a, b) -> a + ", " + b)
                        .orElse("Signature");
                if (!realColors.equals(ev.getAvailableColors())) {
                    ev.setAvailableColors(realColors);
                    eventRepository.save(ev);
                }
            }
        }
    }
}
