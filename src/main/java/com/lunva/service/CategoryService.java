package com.lunva.service;

import com.lunva.entity.Category;
import com.lunva.repository.CategoryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class CategoryService {

    public static final int MIN_PRODUCTS_PER_CATEGORY = 6;

    /** Exact canonical order of the 10 LUNVA main clothing departments. */
    public static final List<String> CANONICAL_CATEGORIES = List.of(
            "Dresses",
            "Tops & Blouses",
            "Trousers & Pants",
            "Denim & Jeans",
            "Co-ord Sets",
            "Skirts",
            "Shorts",
            "Menswear",
            "Basics",
            "Accessories"
    );

    /** Dynamic collections (computed from catalog rules — never stored as duplicate main departments). */
    public static final List<String> DYNAMIC_COLLECTIONS = List.of(
            "New Arrivals",
            "Best Sellers",
            "Sale"
    );

    @Autowired
    private CategoryRepository categoryRepository;

    public static String normalizeCategoryName(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        return switch (trimmed.toLowerCase()) {
            case "dresses", "dress", "mini dresses", "midi dresses", "maxi dresses" -> "Dresses";
            case "tops", "top", "tops & blouses", "tops and blouses", "blouses", "blouse",
                 "crop tops", "sleeveless tops", "long sleeves" -> "Tops & Blouses";
            case "trousers", "trouser", "trousers & pants", "trousers and pants", "pants",
                 "wide leg", "straight fit", "cargo" -> "Trousers & Pants";
            case "denim", "jeans", "denim & jeans", "denim and jeans" -> "Denim & Jeans";
            case "co-ord sets", "co-ords", "co-ord", "coord sets", "coords" -> "Co-ord Sets";
            case "skirts", "skirt", "denim skirts" -> "Skirts";
            case "shorts", "short", "denim shorts" -> "Shorts";
            case "menswear", "men", "mens", "shirts", "mens shirts", "mens trousers" -> "Menswear";
            case "basics", "essentials", "basic tops", "t-shirts", "casual wear", "mens t-shirts" -> "Basics";
            case "accessories", "accessory", "bags" -> "Accessories";
            case "new arrivals", "new" -> "New Arrivals";
            case "best sellers", "bestsellers" -> "Best Sellers";
            case "sale", "archive" -> "Sale";
            case "all" -> "All";
            default -> trimmed;
        };
    }

    public static boolean isCanonicalCategory(String name) {
        if (name == null) return false;
        String norm = normalizeCategoryName(name);
        return CANONICAL_CATEGORIES.stream().anyMatch(c -> c.equalsIgnoreCase(norm));
    }

    public static boolean isDynamicCollection(String name) {
        if (name == null) return false;
        String norm = normalizeCategoryName(name);
        return DYNAMIC_COLLECTIONS.stream().anyMatch(c -> c.equalsIgnoreCase(norm));
    }

    public List<Category> getAllCategories() {
        return categoryRepository.findAll(org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Order.asc("displayOrder"),
                org.springframework.data.domain.Sort.Order.asc("name")
        ));
    }

    public List<Category> getAllActiveCategories() {
        return categoryRepository.findByIsActiveTrueOrderByDisplayOrderAsc();
    }

    public Optional<Category> getCategoryById(Long id) {
        return categoryRepository.findById(id);
    }

    public Category toggleCategory(Long id) {
        Category cat = categoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Category not found: " + id));
        cat.setIsActive(!Boolean.TRUE.equals(cat.getIsActive()));
        return categoryRepository.save(cat);
    }

    public void deleteCategory(Long id) {
        categoryRepository.deleteById(id);
    }

    public List<Category> getMainCategories() {
        return categoryRepository.findByParentNameIsNullAndIsActiveTrueOrderByDisplayOrderAsc();
    }

    /**
     * Returns the exact 10 canonical main clothing categories in their official order (1-10).
     */
    public List<Category> getCanonicalMainCategories() {
        List<Category> main = getMainCategories();
        Map<String, Category> byLower = new LinkedHashMap<>();
        for (Category c : main) {
            if (c.getName() != null) {
                byLower.putIfAbsent(c.getName().trim().toLowerCase(), c);
            }
        }
        List<Category> ordered = new ArrayList<>();
        for (String name : CANONICAL_CATEGORIES) {
            Category match = byLower.get(name.toLowerCase());
            if (match != null) {
                ordered.add(match);
            }
        }
        return ordered.isEmpty() ? main : ordered;
    }

    public List<Category> getSubcategories(String parentName) {
        return categoryRepository.findByParentNameAndIsActiveTrueOrderByDisplayOrderAsc(parentName);
    }

    public Optional<Category> getCategoryBySlug(String slug) {
        return categoryRepository.findBySlug(slug);
    }

    public Optional<Category> getCategoryByName(String name) {
        return categoryRepository.findByNameIgnoreCase(name);
    }

    public Category saveCategory(Category category) {
        return categoryRepository.save(category);
    }
}
