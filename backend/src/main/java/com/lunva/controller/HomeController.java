package com.lunva.controller;

import com.lunva.dto.GarmentVariantDto;
import com.lunva.entity.Category;
import com.lunva.entity.Product;
import com.lunva.entity.User;
import com.lunva.service.CategoryService;
import com.lunva.service.ProductService;
import com.lunva.service.GarmentVariantService;
import com.lunva.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;

@Controller
public class HomeController {

    @Autowired
    private UserService userService;

    @Autowired
    private ProductService eventService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private GarmentVariantService variantService;

    @Autowired(required = false)
    private com.lunva.repository.StoreBannerRepository storeBannerRepository;

    /**
     * Show LUNVA luxury fashion home page
     */
    @GetMapping("/")
    public String home(@RequestParam(required = false) String category,
            HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);

        if (user != null) {
            model.addAttribute("welcomeMessage", "Welcome back, " + user.getFirstName() + "!");
        }

        List<Product> allPieces = eventService.getAllEvents();
        List<Product> featuredPieces;
        if (category != null && !category.trim().isEmpty() && !"all".equalsIgnoreCase(category)) {
            featuredPieces = allPieces.stream()
                    .filter(e -> ProductController.matchesCategory(e, category))
                    .toList();
        } else {
            featuredPieces = allPieces;
        }

        List<Category> allCategories = categoryService.getAllActiveCategories();
        List<Category> departmentCategories = categoryService.getCanonicalMainCategories();

        // Real database colour variants & hover secondary photos (no CSS filter faking)
        Map<Long, List<GarmentVariantDto>> variantsByEventId = variantService.getAllVariantsGroupedByEventId();
        Map<Long, String> hoverImageByEventId = ProductController.buildHoverImageMap(allPieces, variantsByEventId);
        // Only count verified PUBLISHED storefront products (hide DRAFT and IMAGE_REQUIRED items from public counts)
        List<Product> storefrontPieces = allPieces.stream()
                .filter(e -> e.isPublished() && !e.isNeedsImage())
                .toList();
        Map<String, Long> categoryCounts = ProductController.computeCategoryCounts(storefrontPieces);

        // Verified PUBLISHED photography pool for homepage showcases (Admin-featured items prioritized first)
        List<Product> verifiedPool = allPieces.stream()
                .filter(e -> e.isPublished() && !e.isNeedsImage())
                .sorted(java.util.Comparator.comparing(Product::isFeatured, java.util.Comparator.reverseOrder())
                        .thenComparing(Product::getId, java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                .toList();

        // Section 5: New Arrivals (up to 8 verified published pieces, newest first)
        List<Product> newArrivals = verifiedPool.stream()
                .limit(8)
                .toList();

        // Section 7: Best Sellers (prioritize verified published distinct icons first, then top booked)
        java.util.Set<Long> newArrivalIds = newArrivals.stream().map(Product::getId).collect(java.util.stream.Collectors.toSet());
        List<Product> bestSellers = new java.util.ArrayList<>(verifiedPool.stream()
                .filter(e -> !newArrivalIds.contains(e.getId()))
                .sorted(java.util.Comparator.comparing(Product::getBookedSeats, java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder()))
                        .thenComparing(Product::getPrice, java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                .limit(8)
                .toList());
        if (bestSellers.size() < 8) {
            for (Product candidate : verifiedPool) {
                if (bestSellers.size() >= 8) break;
                if (bestSellers.stream().noneMatch(b -> b.getId().equals(candidate.getId()))) {
                    bestSellers.add(candidate);
                }
            }
        }

        // Section 8: Editorial Fashion Gallery ("Shop the Look" — 4 distinct canonical departments)
        List<Product> editorialLooks = new java.util.ArrayList<>();
        for (String preferredDept : List.of("Dresses", "Tops & Blouses", "Co-ord Sets", "Trousers & Pants", "Skirts", "Menswear")) {
            if (editorialLooks.size() >= 4) break;
            verifiedPool.stream()
                    .filter(e -> ProductController.matchesCategory(e, preferredDept))
                    .findFirst()
                    .ifPresent(editorialLooks::add);
        }
        for (Product fallback : verifiedPool) {
            if (editorialLooks.size() >= 4) break;
            if (editorialLooks.stream().noneMatch(x -> x.getId().equals(fallback.getId()))) {
                editorialLooks.add(fallback);
            }
        }

        List<Product> salePieces = verifiedPool.stream()
                .filter(e -> ProductController.matchesCategory(e, "Sale"))
                .sorted(java.util.Comparator.comparing(Product::getPrice, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .limit(4)
                .toList();

        model.addAttribute("featuredPieces", featuredPieces);
        model.addAttribute("newArrivals", newArrivals);
        model.addAttribute("bestSellers", bestSellers);
        model.addAttribute("editorialLooks", editorialLooks);
        model.addAttribute("salePieces", salePieces);
        model.addAttribute("allCategories", allCategories);
        model.addAttribute("mainCategories", departmentCategories);
        model.addAttribute("departmentCategories", departmentCategories);
        model.addAttribute("canonicalCategories", CategoryService.CANONICAL_CATEGORIES);
        model.addAttribute("selectedCategory", category != null ? category : "All");
        model.addAttribute("variantsByEventId", variantsByEventId);
        model.addAttribute("hoverImageByEventId", hoverImageByEventId);
        model.addAttribute("categoryCounts", categoryCounts);
        model.addAttribute("totalCatalogCount", storefrontPieces.size());
        model.addAttribute("publishedCatalogCount", verifiedPool.size());
        if (storeBannerRepository != null) {
            storeBannerRepository.findBySlotKeyIgnoreCase("HERO_PRIMARY")
                    .filter(com.lunva.entity.StoreBanner::getIsActive)
                    .ifPresent(b -> model.addAttribute("heroBanner", b));
            storeBannerRepository.findBySlotKeyIgnoreCase("CAMPAIGN_MID")
                    .filter(com.lunva.entity.StoreBanner::getIsActive)
                    .ifPresent(b -> model.addAttribute("campaignBanner", b));
        }

        return "index";
    }

    @GetMapping("/about")
    public String about(HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);
        return "about";
    }

    @GetMapping("/contact")
    public String contact(HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);
        return "contact";
    }

    @GetMapping({ "/track", "/order/{ref}" })
    public String trackPage(@PathVariable(required = false) String ref,
            @RequestParam(required = false) String trackingRef,
            @RequestParam(name = "ref", required = false) String queryRef,
            HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);
        String finalRef = "";
        if (ref != null && !ref.trim().isEmpty())
            finalRef = ref.trim();
        else if (queryRef != null && !queryRef.trim().isEmpty())
            finalRef = queryRef.trim();
        else if (trackingRef != null && !trackingRef.trim().isEmpty())
            finalRef = trackingRef.trim();
        model.addAttribute("trackingRef", finalRef);
        return "pay_select";
    }
}
