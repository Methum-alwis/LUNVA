package com.lunva.controller;

import com.lunva.dto.OrderSummaryDto;
import com.lunva.dto.PaymentRequestDto;
import com.lunva.dto.PaymentResponseDto;
import com.lunva.entity.Order;
import com.lunva.entity.Payment;
import com.lunva.entity.PaymentStatus;
import com.lunva.entity.PaymentTransaction;
import com.lunva.entity.User;
import com.lunva.repository.OrderRepository;
import com.lunva.service.OrderAccessService;
import com.lunva.service.PayHereService;
import com.lunva.service.PaymentService;
import com.lunva.service.SavedPaymentMethodService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@Controller
public class PaymentController {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private OrderAccessService orderAccess;

    @Autowired
    private PayHereService payHereService;

    @Autowired
    private OrderRepository bookingRepository;

    @Autowired(required = false)
    private SavedPaymentMethodService savedCardService;

    private static final String SESSION_RECEIPTS_KEY = "lunvaUploadedReceipts";

    @GetMapping("/payment/select")
    public String paymentSelect(HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);
        List<OrderSummaryDto> pendingPayments = paymentService.getPendingPaymentBookings().stream()
                .filter(b -> orderAccess.canAccess(session, b))
                .map(b -> paymentService.getBookingById(b.getId()))
                .toList();
        model.addAttribute("pendingPayments", pendingPayments);
        return "pay_select";
    }

    @GetMapping("/payment/card/{bookingId}")
    public String paymentCard(@PathVariable Long bookingId, HttpSession session, Model model,
                              RedirectAttributes redirectAttributes) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);
        Order entity = paymentService.getBookingEntity(bookingId);
        if (entity == null || !orderAccess.canAccess(session, entity)) {
            redirectAttributes.addFlashAttribute("error", "Order not found for this session. Please sign in with the account used to place it.");
            return "redirect:/payment/select";
        }
        model.addAttribute("booking", paymentService.getBookingById(bookingId));
        return "pay_card";
    }

    @PostMapping("/payment/process")
    @ResponseBody
    public ResponseEntity<?> processPayment(@RequestBody PaymentRequestDto paymentRequest, HttpSession session) {
        Order entity = paymentService.getBookingEntity(paymentRequest.getBookingId());
        if (entity == null || !orderAccess.canAccess(session, entity)) {
            return ResponseEntity.status(403).body("You are not authorised to settle this order.");
        }
        try {
            PaymentResponseDto response = paymentService.processPayment(paymentRequest);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body("Error processing payment: " + e.getMessage());
        }
    }

    @GetMapping("/payment/success/{paymentId}")
    public String paymentSuccess(@PathVariable Long paymentId, HttpSession session, Model model) {
        Payment payment = paymentService.getPaymentById(paymentId);
        if (payment == null || !orderAccess.canAccess(session, payment.getBooking())) {
            return "redirect:/payment/select";
        }
        model.addAttribute("paymentId", paymentId);
        model.addAttribute("payment", payment);
        return "pay_suc_bill";
    }

    @GetMapping("/payment/details/{paymentId}")
    @ResponseBody
    public ResponseEntity<?> getPaymentDetails(@PathVariable Long paymentId, HttpSession session) {
        Payment payment = paymentService.getPaymentById(paymentId);
        if (payment == null || !orderAccess.canAccess(session, payment.getBooking())) {
            return ResponseEntity.notFound().build();
        }
        Map<String, Object> safeDetails = new HashMap<>();
        safeDetails.put("id", payment.getId());
        safeDetails.put("transactionId", payment.getTransactionId());
        safeDetails.put("bookingId", payment.getBookingId());
        safeDetails.put("amount", payment.getAmount());
        safeDetails.put("currency", payment.getCurrency());
        safeDetails.put("paymentStatus", payment.getNormalizedStatus());
        safeDetails.put("paymentMethod", payment.getPaymentMethod());
        safeDetails.put("paymentChannel", payment.getPaymentChannel());
        safeDetails.put("paymentDate", payment.getPaymentDate());
        return ResponseEntity.ok(safeDetails);
    }

    @GetMapping("/payment/booking/{bookingId}")
    @ResponseBody
    public ResponseEntity<OrderSummaryDto> getBookingDetails(@PathVariable Long bookingId, HttpSession session) {
        Order entity = paymentService.getBookingEntity(bookingId);
        if (entity == null || !orderAccess.canAccess(session, entity)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(paymentService.getBookingById(bookingId));
    }

    /* =========================================================================
       PAYHERE OFFICIAL CHECKOUT CALLBACK, RETURN, CANCEL & STATUS ENDPOINTS
       ========================================================================= */

    /**
     * Server-to-server PayHere IPN Notification Webhook (notify_url).
     * Never trusts browser redirects; verifies MD5 signature, merchant_id, order_id, LKR currency, and exact amount.
     */
    @PostMapping("/api/payments/payhere/notify")
    @ResponseBody
    public ResponseEntity<?> handlePayHereNotify(@RequestParam Map<String, String> params) {
        Map<String, Object> res = paymentService.processPayHereNotification(params);
        if (Boolean.TRUE.equals(res.get("accepted"))) {
            return ResponseEntity.ok(res);
        }
        return ResponseEntity.badRequest().body(res);
    }

    /**
     * PayHere browser return_url landing page.
     * STRICT SECURITY: Never marks the order PAID here — displays actual server-verified status
     * and polls /api/payments/status/{orderRef} until the server-side IPN callback finalizes it.
     */
    @GetMapping("/payment/payhere/return")
    public String payHereReturn(@RequestParam(name = "order_id", required = false) String orderId,
                                HttpSession session, Model model) {
        return renderPaymentStatusPage(orderId, "RETURN", session, model);
    }

    /**
     * PayHere browser cancel_url landing page.
     */
    @GetMapping("/payment/payhere/cancel")
    public String payHereCancel(@RequestParam(name = "order_id", required = false) String orderId,
                                HttpSession session, Model model) {
        if (orderId != null && !orderId.isBlank()) {
            paymentService.getPaymentByOrderReference(orderId).ifPresent(p -> {
                if (p.getBooking() != null && orderAccess.canAccess(session, p.getBooking())) {
                    User u = (User) session.getAttribute("user");
                    paymentService.markOrderCancelledByCustomer(orderId, u != null ? u.getEmail() : p.getBooking().getCustomerEmail());
                }
            });
        }
        return renderPaymentStatusPage(orderId, "CANCEL", session, model);
    }

    @GetMapping({"/payment/status/{orderRef}", "/payment/pending/{orderRef}", "/payment/failed/{orderRef}"})
    public String paymentStatusPage(@PathVariable String orderRef, HttpSession session, Model model) {
        return renderPaymentStatusPage(orderRef, "STATUS", session, model);
    }

    private String renderPaymentStatusPage(String orderRef, String sourceMode, HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        model.addAttribute("user", user);
        model.addAttribute("isLoggedIn", user != null);
        model.addAttribute("orderRef", orderRef);
        model.addAttribute("sourceMode", sourceMode);
        model.addAttribute("payhereSandbox", payHereService.isSandbox());

        if (orderRef != null && !orderRef.isBlank()) {
            Optional<Payment> payOpt = paymentService.getPaymentByOrderReference(orderRef.trim());
            if (payOpt.isPresent()) {
                Payment p = payOpt.get();
                Order b = p.getBooking();
                if (b != null && orderAccess.canAccess(session, b)) {
                    List<Order> lines = bookingRepository.findByTrackingNumberWithEvent(orderRef.trim());
                    model.addAttribute("authorized", true);
                    model.addAttribute("payment", p);
                    model.addAttribute("booking", b);
                    model.addAttribute("orderLines", lines.isEmpty() ? List.of(b) : lines);
                    model.addAttribute("paymentStatus", p.getNormalizedStatus());
                    model.addAttribute("history", paymentService.getPaymentHistoryByOrderRef(orderRef.trim()));
                    return "payment_status";
                }
            }
        }
        model.addAttribute("authorized", false);
        model.addAttribute("paymentStatus", "UNKNOWN");
        return "payment_status";
    }

    /**
     * Live server-authoritative payment status & transaction timeline endpoint (used by PayHere return polling).
     */
    @GetMapping("/api/payments/status/{orderRef}")
    @ResponseBody
    public ResponseEntity<?> getOrderPaymentStatus(@PathVariable String orderRef, HttpSession session) {
        Optional<Payment> payOpt = paymentService.getPaymentByOrderReference(orderRef);
        if (payOpt.isEmpty() || payOpt.get().getBooking() == null || !orderAccess.canAccess(session, payOpt.get().getBooking())) {
            return ResponseEntity.status(404).body(Map.of("found", false, "message", "Order payment record not found for this session."));
        }
        Payment p = payOpt.get();
        Order b = p.getBooking();
        List<Map<String, Object>> history = paymentService.getPaymentHistoryByOrderRef(orderRef).stream().map(tx -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("eventType", tx.getEventType());
            m.put("paymentStatus", tx.getPaymentStatus());
            m.put("provider", tx.getProvider());
            m.put("gatewayTransactionId", tx.getGatewayTransactionId());
            m.put("failureReason", tx.getFailureReason());
            m.put("notes", tx.getNotes());
            m.put("createdAt", tx.getCreatedAt() != null ? tx.getCreatedAt().toString() : "");
            return m;
        }).toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("found", true);
        res.put("orderReference", orderRef);
        res.put("paymentId", p.getId());
        res.put("transactionId", p.getTransactionId());
        res.put("gatewayPaymentId", p.getGatewayPaymentId());
        res.put("paymentMethod", p.getPaymentMethod());
        res.put("paymentStatus", p.getNormalizedStatus());
        res.put("fulfillmentStatus", b.getDeliveryStatus());
        res.put("amount", p.getAmount());
        res.put("currency", p.getCurrency());
        res.put("failureReason", p.getFailureReason());
        res.put("receiptFileUrl", p.getReceiptFileUrl());
        res.put("verifiedAt", p.getVerifiedAt() != null ? p.getVerifiedAt().toString() : null);
        res.put("history", history);
        return ResponseEntity.ok(res);
    }

    /**
     * Bank Transfer receipt / deposit slip upload endpoint (JPG, PNG, WEBP, PDF up to 10MB).
     * Files are stored privately and served only via the access-controlled /api/payments/receipts/{filename} endpoint.
     */
    @PostMapping("/api/payments/upload-receipt")
    @ResponseBody
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> uploadBankReceipt(@RequestParam("file") MultipartFile file, HttpSession session) {
        try {
            String url = paymentService.uploadBankTransferReceipt(file);
            if (session != null && url != null) {
                String filename = url.substring(url.lastIndexOf('/') + 1);
                Set<String> uploaded = (Set<String>) session.getAttribute(SESSION_RECEIPTS_KEY);
                if (uploaded == null) uploaded = new LinkedHashSet<>();
                uploaded.add(filename);
                session.setAttribute(SESSION_RECEIPTS_KEY, uploaded);
            }
            return ResponseEntity.ok(Map.of("success", true, "receiptFileUrl", url));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    /**
     * Access-controlled bank receipt download/preview endpoint.
     * Strictly restricted to ADMIN, the order's authenticated owner, or the guest checkout session that uploaded it.
     */
    @GetMapping("/api/payments/receipts/{filename:.+}")
    @ResponseBody
    @SuppressWarnings("unchecked")
    public ResponseEntity<Resource> serveProtectedReceipt(@PathVariable String filename, HttpSession session) {
        if (filename == null || !filename.matches("^[A-Za-z0-9._-]+$")) {
            return ResponseEntity.badRequest().build();
        }
        boolean allowed = orderAccess.isAdmin();
        if (!allowed && session != null) {
            Set<String> uploaded = (Set<String>) session.getAttribute(SESSION_RECEIPTS_KEY);
            if (uploaded != null && uploaded.contains(filename)) {
                allowed = true;
            }
        }
        if (!allowed) {
            Optional<Payment> payOpt = paymentService.findPaymentByReceiptFilename(filename);
            if (payOpt.isPresent() && payOpt.get().getBooking() != null
                    && orderAccess.canAccess(session, payOpt.get().getBooking())) {
                allowed = true;
            }
        }
        if (!allowed) {
            return ResponseEntity.status(403).build();
        }
        try {
            Path dir = Paths.get("uploads", "receipts").toAbsolutePath().normalize();
            Path target = dir.resolve(filename).normalize();
            if (!target.startsWith(dir) || !Files.exists(target) || !Files.isRegularFile(target)) {
                return ResponseEntity.notFound().build();
            }
            String contentType = Files.probeContentType(target);
            if (contentType == null) contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
            Resource resource = new UrlResource(target.toUri());
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                    .header("X-Content-Type-Options", "nosniff")
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /* =========================================================================
       SAVED PAYMENT METHODS (ADD CARD — PAYHERE PREAPPROVAL TOKENIZATION)
       ========================================================================= */

    @GetMapping("/api/saved-cards")
    @ResponseBody
    public ResponseEntity<?> listSavedCards(HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null || user.getId() == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Authentication required."));
        }
        List<Map<String, Object>> cards = savedCardService != null
                ? savedCardService.getActiveCardsForUser(user.getId())
                : List.of();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("cards", cards);
        res.put("payhereConfigured", payHereService.isEnabledAndConfigured());
        res.put("payhereSandbox", payHereService.isSandbox());
        res.put("tokenizationAvailable", payHereService.isTokenizationAvailable());
        res.put("chargingEnabled", payHereService.isSavedCardChargingEnabled());
        return ResponseEntity.ok(res);
    }

    @PostMapping("/api/saved-cards/initiate")
    @ResponseBody
    public ResponseEntity<?> initiateAddCard(@RequestBody(required = false) Map<String, Object> body,
                                             HttpSession session,
                                             HttpServletRequest request) {
        User user = (User) session.getAttribute("user");
        if (user == null || user.getId() == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Please sign in to add a card."));
        }
        if (savedCardService == null) {
            return ResponseEntity.status(503).body(Map.of("success", false, "message", "Saved card service unavailable."));
        }
        boolean consentGiven = body != null && Boolean.TRUE.equals(body.get("consentGiven"));
        try {
            Map<String, Object> res = savedCardService.initiatePayHereAddCard(user, consentGiven, request.getRemoteAddr());
            return ResponseEntity.ok(res);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(503).body(Map.of("success", false, "message", e.getMessage(), "disabled", true));
        }
    }

    @PostMapping("/api/saved-cards/{cardId}/default")
    @ResponseBody
    public ResponseEntity<?> setDefaultSavedCard(@PathVariable Long cardId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null || user.getId() == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Authentication required."));
        }
        try {
            Map<String, Object> updated = savedCardService.setDefaultCard(user.getId(), cardId);
            return ResponseEntity.ok(Map.of("success", true, "card", updated));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @DeleteMapping("/api/saved-cards/{cardId}")
    @ResponseBody
    public ResponseEntity<?> removeSavedCard(@PathVariable Long cardId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null || user.getId() == null) {
            return ResponseEntity.status(401).body(Map.of("success", false, "message", "Authentication required."));
        }
        try {
            savedCardService.removeCard(user.getId(), cardId);
            return ResponseEntity.ok(Map.of("success", true, "message", "Saved card removed and provider token revoked."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/api/payments/payhere/preapprove/notify")
    @ResponseBody
    public ResponseEntity<?> handlePayHerePreapprovalNotify(@RequestParam Map<String, String> params) {
        if (savedCardService == null) {
            return ResponseEntity.status(503).body(Map.of("accepted", false, "message", "Service unavailable."));
        }
        Map<String, Object> res = savedCardService.handlePayHerePreapprovalNotify(params);
        return Boolean.TRUE.equals(res.get("accepted"))
                ? ResponseEntity.ok(res)
                : ResponseEntity.badRequest().body(res);
    }

    @GetMapping("/payment/payhere/preapprove/return")
    public String payHerePreapproveReturn(@RequestParam(required = false) String ref, RedirectAttributes ra) {
        ra.addFlashAttribute("successMessage",
                "Returned from PayHere. Your Visa/Mastercard will appear under Payment Methods once PayHere's server verification completes.");
        return "redirect:/user/profile?tab=payments";
    }

    @GetMapping("/payment/payhere/preapprove/cancel")
    public String payHerePreapproveCancel(@RequestParam(required = false) String ref, RedirectAttributes ra) {
        ra.addFlashAttribute("errorMessage", "Add Card was cancelled before completion. No card was saved.");
        return "redirect:/user/profile?tab=payments";
    }

    /**
     * Admin-only payment audit history & analytics JSON endpoints.
     */
    @GetMapping("/api/admin/payments/{paymentId}/history")
    @ResponseBody
    public ResponseEntity<?> getAdminPaymentHistory(@PathVariable Long paymentId) {
        Payment p = paymentService.getPaymentById(paymentId);
        if (p == null) return ResponseEntity.notFound().build();
        List<Map<String, Object>> list = paymentService.getPaymentHistoryByPaymentId(paymentId).stream().map(tx -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", tx.getId());
            m.put("eventType", tx.getEventType());
            m.put("previousStatus", tx.getPreviousStatus());
            m.put("paymentStatus", tx.getPaymentStatus());
            m.put("provider", tx.getProvider());
            m.put("amount", tx.getAmount());
            m.put("gatewayTransactionId", tx.getGatewayTransactionId());
            m.put("externalReference", tx.getExternalReference());
            m.put("signatureVerified", tx.getSignatureVerified());
            m.put("actor", tx.getActor());
            m.put("failureReason", tx.getFailureReason());
            m.put("notes", tx.getNotes());
            m.put("createdAt", tx.getCreatedAt() != null ? tx.getCreatedAt().toString() : "");
            return m;
        }).toList();
        return ResponseEntity.ok(Map.of(
                "paymentId", p.getId(),
                "transactionId", p.getTransactionId(),
                "paymentStatus", p.getNormalizedStatus(),
                "paymentMethod", p.getPaymentMethod(),
                "receiptFileUrl", p.getReceiptFileUrl() != null ? p.getReceiptFileUrl() : "",
                "failureReason", p.getFailureReason() != null ? p.getFailureReason() : "",
                "history", list
        ));
    }

    @GetMapping("/api/admin/payments/summary")
    @ResponseBody
    public ResponseEntity<?> getAdminPaymentSummary(@RequestParam(required = false) String channel,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) String method,
                                                    @RequestParam(required = false) String q) {
        Map<String, Object> data = paymentService.getAdminPaymentDashboardData(channel, status, method, q);
        Map<String, Object> safe = new LinkedHashMap<>();
        safe.put("totalPaidRevenue", data.get("totalPaidRevenue"));
        safe.put("onlinePaidRevenue", data.get("onlinePaidRevenue"));
        safe.put("posPaidRevenue", data.get("posPaidRevenue"));
        safe.put("pendingCodTotal", data.get("pendingCodTotal"));
        safe.put("pendingVerificationTotal", data.get("pendingVerificationTotal"));
        safe.put("refundedTotal", data.get("refundedTotal"));
        safe.put("paidCount", data.get("paidCount"));
        safe.put("pendingCount", data.get("pendingCount"));
        safe.put("pendingVerifCount", data.get("pendingVerifCount"));
        safe.put("failedCount", data.get("failedCount"));
        safe.put("cancelledCount", data.get("cancelledCount"));
        safe.put("refundedCount", data.get("refundedCount"));
        safe.put("dailySummaries", data.get("dailySummaries"));
        return ResponseEntity.ok(safe);
    }
}
