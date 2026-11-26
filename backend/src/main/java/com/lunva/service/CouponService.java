package com.lunva.service;

import com.lunva.entity.Coupon;
import com.lunva.repository.CouponRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class CouponService {

    @Autowired
    private CouponRepository couponRepository;

    public List<Coupon> getAllCoupons() {
        return couponRepository.findAll();
    }

    public Optional<Coupon> getCouponByCode(String code) {
        if (code == null) return Optional.empty();
        String trimmed = code.trim();
        Optional<Coupon> direct = couponRepository.findByCodeIgnoreCaseAndIsActiveTrue(trimmed);
        if (direct.isPresent()) return direct;
        if ("DINEE10".equalsIgnoreCase(trimmed)) {
            return couponRepository.findByCodeIgnoreCaseAndIsActiveTrue("LUNVA10");
        }
        return Optional.empty();
    }

    public Map<String, Object> validateAndCalculate(String code, Double subtotal) {
        Map<String, Object> response = new HashMap<>();
        if (code == null || code.trim().isEmpty()) {
            response.put("valid", false);
            response.put("message", "Please enter a valid coupon code.");
            return response;
        }

        Optional<Coupon> opt = getCouponByCode(code.trim());
        if (opt.isEmpty()) {
            response.put("valid", false);
            response.put("message", "Invalid or expired promotional code.");
            return response;
        }

        Coupon coupon = opt.get();
        double orderSubtotal = subtotal != null ? subtotal : 0.0;

        if (coupon.getMinimumSpend() != null && orderSubtotal < coupon.getMinimumSpend()) {
            response.put("valid", false);
            response.put("message", String.format("This code requires a minimum acquisition of LKR %,.2f.", coupon.getMinimumSpend()));
            return response;
        }

        double discount = 0.0;
        if (coupon.getDiscountPercent() != null && coupon.getDiscountPercent() > 0) {
            discount = (orderSubtotal * coupon.getDiscountPercent()) / 100.0;
        } else if (coupon.getDiscountAmount() != null && coupon.getDiscountAmount() > 0) {
            discount = coupon.getDiscountAmount();
        }

        if (discount > orderSubtotal) {
            discount = orderSubtotal;
        }

        response.put("valid", true);
        response.put("code", coupon.getCode());
        response.put("description", coupon.getDescription());
        response.put("discountAmount", discount);
        response.put("newSubtotal", Math.max(0, orderSubtotal - discount));
        response.put("message", "Promo code applied successfully!");
        return response;
    }

    public Coupon saveCoupon(Coupon coupon) {
        return couponRepository.save(coupon);
    }

    public Optional<Coupon> getCouponById(Long id) {
        return couponRepository.findById(id);
    }

    public Coupon toggleCoupon(Long id) {
        Coupon c = couponRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Discount code not found: " + id));
        c.setIsActive(!Boolean.TRUE.equals(c.getIsActive()));
        return couponRepository.save(c);
    }

    public void deleteCoupon(Long id) {
        couponRepository.deleteById(id);
    }
}
