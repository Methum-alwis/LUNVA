package com.lunva.service;

import com.lunva.dto.GarmentVariantDto;
import com.lunva.entity.Product;
import com.lunva.entity.GarmentVariant;
import com.lunva.repository.ProductRepository;
import com.lunva.repository.GarmentVariantRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Transactional
public class GarmentVariantService {

    @Autowired
    private GarmentVariantRepository variantRepository;

    @Autowired
    private ProductRepository eventRepository;

    @Autowired
    private ProductImageService productImageService;

    @Autowired
    private com.lunva.repository.ProductImageRepository productImageRepository;

    @Transactional(readOnly = true)
    public List<GarmentVariant> getVariantsForEvent(Long eventId) {
        return variantRepository.findByEventIdOrderByIdAsc(eventId);
    }

    @Transactional(readOnly = true)
    public List<GarmentVariantDto> getVariantDtosForEvent(Long eventId) {
        return variantRepository.findByEventIdOrderByIdAsc(eventId).stream()
                .sorted(Comparator.comparing((GarmentVariant v) -> Boolean.TRUE.equals(v.getIsDefault())).reversed()
                        .thenComparing(GarmentVariant::hasMatchingImages, Comparator.reverseOrder())
                        .thenComparing(GarmentVariant::getId, Comparator.nullsLast(Long::compareTo)))
                .map(GarmentVariantDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Map<Long, List<GarmentVariantDto>> getAllVariantsGroupedByEventId() {
        Map<Long, List<GarmentVariantDto>> grouped = new HashMap<>();
        List<GarmentVariant> all = variantRepository.findAll();
        all.sort(Comparator.comparing((GarmentVariant v) -> Boolean.TRUE.equals(v.getIsDefault())).reversed()
                .thenComparing(GarmentVariant::hasMatchingImages, Comparator.reverseOrder())
                .thenComparing(GarmentVariant::getId, Comparator.nullsLast(Long::compareTo)));
        for (GarmentVariant v : all) {
            if (v.getEvent() != null && v.getEvent().getId() != null) {
                Long eventId = v.getEvent().getId();
                grouped.computeIfAbsent(eventId, k -> new ArrayList<>()).add(GarmentVariantDto.fromEntity(v));
            }
        }
        return grouped;
    }

    @Transactional(readOnly = true)
    public Optional<GarmentVariant> getVariantById(Long variantId) {
        return variantRepository.findById(variantId);
    }

    @Transactional(readOnly = true)
    public GarmentVariant getDefaultOrFirstVariant(Long eventId) {
        Optional<GarmentVariant> defOpt = variantRepository.findFirstByEventIdAndIsDefaultTrue(eventId);
        if (defOpt.isPresent()) return defOpt.get();
        List<GarmentVariant> all = variantRepository.findByEventIdOrderByIdAsc(eventId);
        return all.isEmpty() ? null : all.get(0);
    }

    public GarmentVariant saveVariant(GarmentVariant variant) {
        return variantRepository.save(variant);
    }

    public GarmentVariant createOrUpdateVariant(Long eventId, GarmentVariantDto dto) {
        Product event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Garment not found with ID: " + eventId));

        String frontUrl = cleanUrl(dto.getFrontImageUrl());
        String backUrl = cleanUrl(dto.getBackImageUrl());
        String sideUrl = cleanUrl(dto.getSideImageUrl());

        // Enforce cross-product uniqueness for every variant angle URL
        productImageService.assertNoCrossProductDuplicate(eventId, frontUrl);
        productImageService.assertNoCrossProductDuplicate(eventId, backUrl);
        productImageService.assertNoCrossProductDuplicate(eventId, sideUrl);

        GarmentVariant variant;
        if (dto.getId() != null) {
            variant = variantRepository.findById(dto.getId()).orElse(new GarmentVariant());
        } else {
            variant = new GarmentVariant();
        }

        variant.setEvent(event);
        variant.setColorName(dto.getColorName());
        variant.setColorHex(dto.getColorHex());
        variant.setFrontImageUrl(frontUrl);
        variant.setBackImageUrl(backUrl);
        variant.setSideImageUrl(sideUrl);
        variant.setPrice(dto.getPrice() != null ? dto.getPrice() : event.getPrice());
        variant.setStockUnits(dto.getStockUnits() != null ? dto.getStockUnits() : 10);
        variant.setThreeSilhouette(dto.getThreeSilhouette());
        variant.setThreeColorHex(dto.getThreeColorHex() != null ? dto.getThreeColorHex() : dto.getColorHex());
        variant.setIsDefault(dto.getIsDefault() != null ? dto.getIsDefault() : false);
        variant.setIsAvailable(dto.getIsAvailable() != null ? dto.getIsAvailable() : true);

        GarmentVariant saved = variantRepository.save(variant);

        // Keep normalized product_images table aligned with this variant's verified angles
        productImageRepository.deleteByVariantId(saved.getId());
        productImageRepository.flush();
        int order = productImageRepository.findByEventIdOrdered(eventId).size();
        if (frontUrl != null) {
            productImageRepository.save(new com.lunva.entity.ProductImage(
                    event, saved, "FRONT", frontUrl,
                    ProductImageService.normalizeImageUrl(frontUrl),
                    event.getEventName() + " — " + saved.getColorName() + " (Front)",
                    order++, Boolean.TRUE.equals(saved.getIsDefault()), true));
        }
        if (backUrl != null && !backUrl.equals(frontUrl)) {
            productImageRepository.save(new com.lunva.entity.ProductImage(
                    event, saved, "BACK", backUrl,
                    ProductImageService.normalizeImageUrl(backUrl),
                    event.getEventName() + " — " + saved.getColorName() + " (Back)",
                    order++, false, true));
        }
        if (sideUrl != null && !sideUrl.equals(frontUrl) && !sideUrl.equals(backUrl)) {
            productImageRepository.save(new com.lunva.entity.ProductImage(
                    event, saved, "DETAIL", sideUrl,
                    ProductImageService.normalizeImageUrl(sideUrl),
                    event.getEventName() + " — " + saved.getColorName() + " (Detail)",
                    order++, false, true));
        }
        productImageService.syncProductAndVariantsFromGallery(eventId);

        return saved;
    }

    private String cleanUrl(String url) {
        if (url == null) return null;
        String t = url.trim();
        return t.isEmpty() ? null : t;
    }

    public void deleteVariant(Long variantId) {
        Optional<GarmentVariant> opt = variantRepository.findById(variantId);
        Long eventId = opt.map(v -> v.getEvent() != null ? v.getEvent().getId() : null).orElse(null);
        productImageRepository.deleteByVariantId(variantId);
        variantRepository.deleteById(variantId);
        if (eventId != null) {
            productImageService.syncProductAndVariantsFromGallery(eventId);
        }
    }
}
