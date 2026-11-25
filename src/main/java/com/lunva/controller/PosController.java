package com.lunva.controller;

import com.lunva.entity.CashierShift;
import com.lunva.entity.DeliverySetting;
import com.lunva.entity.User;
import com.lunva.service.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Controller
public class PosController {

    @Autowired
    private PosService posService;

    @Autowired
    private UserService userService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private DeliveryService deliveryService;

    @Autowired
    private PaymentGatewayVerifier gatewayVerifier;

    private User resolveAuthenticatedStaff(HttpSession session, Authentication auth) {
        User u = (User) session.getAttribute("user");
        if (u != null && u.getId() != null) {
            return userService.findById(u.getId()).orElse(u);
        }
        if (auth != null && auth.getName() != null) {
            return userService.findByEmail(auth.getName()).orElse(null);
        }
        return null;
    }

    @GetMapping("/pos")
    public String posDashboard(HttpSession session, Authentication auth, Model model) {
        User staff = resolveAuthenticatedStaff(session, auth);
        if (staff == null) {
            return "redirect:/user/login?error=Please+sign+in+with+a+Cashier+or+Admin+account";
        }
        session.setAttribute("user", staff);
        Optional<CashierShift> activeShift = posService.getActiveShift(staff.getId());
        DeliverySetting settings = deliveryService.getSettings();

        model.addAttribute("staff", staff);
        model.addAttribute("isAdmin", PosService.isAdminRole(staff.getRole()));
        model.addAttribute("activeShift", activeShift.orElse(null));
        model.addAttribute("settings", settings);
        model.addAttribute("categories", categoryService.getCanonicalMainCategories());
        model.addAttribute("cardGatewayConfigured", gatewayVerifier != null && gatewayVerifier.isConfigured());
        model.addAttribute("posCardTerminalEnabled", !Boolean.FALSE.equals(settings.getPosCardTerminalEnabled()));
        return "pos";
    }

    @GetMapping("/api/pos/products")
    @ResponseBody
    public ResponseEntity<?> searchProducts(@RequestParam(required = false, defaultValue = "") String q,
                                            @RequestParam(required = false, defaultValue = "ALL") String gender,
                                            @RequestParam(required = false, defaultValue = "ALL") String category) {
        try {
            return ResponseEntity.ok(posService.searchPosCatalog(q, gender, category));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/api/pos/shift/active")
    @ResponseBody
    public ResponseEntity<?> getActiveShift(HttpSession session, Authentication auth) {
        User staff = resolveAuthenticatedStaff(session, auth);
        if (staff == null) return ResponseEntity.status(401).body(Map.of("error", "Authentication required"));

        Optional<CashierShift> active = posService.getActiveShift(staff.getId());
        DeliverySetting settings = deliveryService.getSettings();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("staffId", staff.getId());
        res.put("staffName", staff.getFullName());
        res.put("staffEmail", staff.getEmail());
        res.put("staffRole", staff.getRole());
        res.put("isAdmin", PosService.isAdminRole(staff.getRole()));
        res.put("hasOpenShift", active.isPresent());
        res.put("activeShift", active.orElse(null));
        res.put("recentShifts", posService.getCashierShifts(staff.getId()).stream().limit(10).toList());
        res.put("cashierMaxDiscountPercent", settings.getCashierMaxDiscountPercent());
        res.put("taxRatePercent", settings.getTaxRatePercent());
        res.put("cardGatewayConfigured", gatewayVerifier != null && gatewayVerifier.isConfigured());
        res.put("posCardTerminalEnabled", !Boolean.FALSE.equals(settings.getPosCardTerminalEnabled()));
        res.put("storeName", settings.getStoreName());
        res.put("storeAddress", settings.getStoreAddress());
        res.put("storePhone", settings.getStorePhone());
        res.put("receiptFooter", settings.getPosReceiptFooter());
        return ResponseEntity.ok(res);
    }

    @PostMapping("/api/pos/shift/open")
    @ResponseBody
    public ResponseEntity<?> openShift(@RequestBody(required = false) Map<String, Object> body,
                                       HttpSession session, Authentication auth) {
        User staff = resolveAuthenticatedStaff(session, auth);
        if (staff == null) return ResponseEntity.status(401).body(Map.of("error", "Authentication required"));
        try {
            double openingCash = body != null && body.get("openingCash") instanceof Number n ? n.doubleValue() : 0.0;
            String registerName = body != null && body.get("registerName") != null ? String.valueOf(body.get("registerName")) : null;
            String notes = body != null && body.get("notes") != null ? String.valueOf(body.get("notes")) : null;
            CashierShift shift = posService.openShift(staff, openingCash, registerName, notes);
            return ResponseEntity.ok(Map.of("success", true, "shift", shift, "message", "Shift #" + shift.getId() + " opened."));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/api/pos/shift/close")
    @ResponseBody
    public ResponseEntity<?> closeShift(@RequestBody(required = false) Map<String, Object> body,
                                        HttpSession session, Authentication auth) {
        User staff = resolveAuthenticatedStaff(session, auth);
        if (staff == null) return ResponseEntity.status(401).body(Map.of("error", "Authentication required"));
        try {
            Double closingCash = body != null && body.get("closingCash") instanceof Number n ? n.doubleValue() : null;
            String notes = body != null && body.get("notes") != null ? String.valueOf(body.get("notes")) : null;
            CashierShift closed = posService.closeShift(staff, closingCash, notes);
            return ResponseEntity.ok(Map.of("success", true, "shift", closed, "message", "Shift #" + closed.getId() + " closed successfully."));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/api/pos/sale")
    @ResponseBody
    public ResponseEntity<?> completeSale(@RequestBody Map<String, Object> payload,
                                          HttpSession session, Authentication auth) {
        User staff = resolveAuthenticatedStaff(session, auth);
        if (staff == null) return ResponseEntity.status(401).body(Map.of("error", "Authentication required"));
        try {
            Map<String, Object> receipt = posService.completePosSale(staff, payload);
            return ResponseEntity.ok(receipt);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/api/pos/transactions")
    @ResponseBody
    public ResponseEntity<?> getShiftTransactions(HttpSession session, Authentication auth) {
        User staff = resolveAuthenticatedStaff(session, auth);
        if (staff == null) return ResponseEntity.status(401).body(Map.of("error", "Authentication required"));
        try {
            return ResponseEntity.ok(posService.getShiftTransactions(staff));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/api/pos/refund")
    @ResponseBody
    public ResponseEntity<?> processRefund(@RequestBody Map<String, String> body,
                                           HttpSession session, Authentication auth) {
        User staff = resolveAuthenticatedStaff(session, auth);
        if (staff == null) return ResponseEntity.status(401).body(Map.of("error", "Authentication required"));
        try {
            String receiptNumber = body.get("receiptNumber");
            String reason = body.get("reason");
            String managerEmail = body.get("managerEmail");
            String managerPassword = body.get("managerPassword");
            Map<String, Object> result = posService.processAuthorizedRefund(staff, receiptNumber, reason, managerEmail, managerPassword);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}
