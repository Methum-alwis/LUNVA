package com.lunva.service;

import com.lunva.dto.OrderSummaryDto;
import com.lunva.dto.PaymentRequestDto;
import com.lunva.dto.PaymentResponseDto;
import com.lunva.entity.*;
import com.lunva.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class PaymentService {

    private static final Set<String> ALLOWED_RECEIPT_EXT = Set.of(".jpg", ".jpeg", ".png", ".webp", ".pdf");
    private static final long MAX_RECEIPT_BYTES = 10L * 1024 * 1024;

    @Autowired
    private OrderRepository bookingRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired(required = false)
    private PaymentTransactionRepository transactionRepository;

    @Autowired
    private PaymentGatewayVerifier gatewayVerifier;

    @Autowired(required = false)
    private PayHereService payHereService;

    @Autowired(required = false)
    private InventoryAuditService inventoryAuditService;

    @Autowired(required = false)
    private DeliveryService deliveryService;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private GarmentVariantRepository garmentVariantRepository;

    private GarmentVariant resolveVariant(Order b) {
        if (b == null || b.getEvent() == null || b.getEvent().getId() == null || garmentVariantRepository == null) {
            return null;
        }
        String color = b.getSelectedColor();
        if (color == null || color.isBlank()) return null;
        return garmentVariantRepository
                .findByEventIdAndColorNameIgnoreCase(b.getEvent().getId(), color.trim())
                .orElse(null);
    }

    public List<OrderSummaryDto> getPendingPayments() {
        List<Order> pendingBookings = bookingRepository.findPendingPayments();
        return pendingBookings.stream()
                .map(this::convertToBookingSummaryDto)
                .collect(Collectors.toList());
    }

    public List<Order> getPendingPaymentBookings() {
        return bookingRepository.findPendingPayments();
    }

    public Order getBookingEntity(Long bookingId) {
        return bookingId == null ? null : bookingRepository.findByIdWithEvent(bookingId);
    }

    public List<OrderSummaryDto> getAllBookings() {
        List<Order> allBookings = bookingRepository.findAll();
        return allBookings.stream()
                .map(this::convertToBookingSummaryDto)
                .collect(Collectors.toList());
    }

    public OrderSummaryDto getBookingById(Long bookingId) {
        Order booking = bookingRepository.findByIdWithEvent(bookingId);
        if (booking == null) {
            throw new RuntimeException("Order not found with ID: " + bookingId);
        }
        return convertToBookingSummaryDto(booking);
    }

    /**
     * Records an immutable payment lifecycle event in payment_transactions (never stores raw card/CVV).
     */
    public PaymentTransaction recordTransaction(Payment payment,
                                                Order booking,
                                                String orderReference,
                                                String channel,
                                                String paymentMethod,
                                                String provider,
                                                String eventType,
                                                String previousStatus,
                                                String newStatus,
                                                Double amount,
                                                String gatewayTxnId,
                                                String externalRef,
                                                String receiptFileUrl,
                                                String gatewayStatusCode,
                                                Boolean signatureVerified,
                                                String idempotencyKey,
                                                String actor,
                                                String failureReason,
                                                String notes) {
        if (transactionRepository == null) return null;
        PaymentTransaction tx = new PaymentTransaction();
        tx.setPayment(payment);
        tx.setBooking(booking);
        tx.setOrderReference(orderReference != null && !orderReference.isBlank()
                ? orderReference
                : (booking != null && booking.getTrackingNumber() != null ? booking.getTrackingNumber() : "ORD-" + (booking != null ? booking.getId() : "0")));
        tx.setChannel(channel != null ? channel : "ONLINE");
        tx.setPaymentMethod(paymentMethod != null ? paymentMethod : "COD");
        tx.setProvider(provider != null ? provider : "INTERNAL");
        tx.setEventType(eventType != null ? eventType : "STATUS_UPDATE");
        tx.setPreviousStatus(previousStatus);
        tx.setPaymentStatus(PaymentStatus.normalize(newStatus).name());
        tx.setAmount(amount != null ? amount : 0.0);
        tx.setCurrency("LKR");
        tx.setGatewayTransactionId(gatewayTxnId);
        tx.setExternalReference(externalRef);
        tx.setReceiptFileUrl(receiptFileUrl);
        tx.setGatewayStatusCode(gatewayStatusCode);
        tx.setSignatureVerified(signatureVerified);
        tx.setIdempotencyKey(idempotencyKey);
        tx.setActor(actor);
        tx.setFailureReason(failureReason);
        tx.setNotes(notes);
        tx.setCreatedAt(LocalDateTime.now());
        return transactionRepository.save(tx);
    }

    /**
     * Safely stores a customer's Bank Transfer deposit slip (JPG, PNG, WEBP, or PDF, <= 10MB).
     */
    public String uploadBankTransferReceipt(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select a receipt image or PDF to upload.");
        }
        if (file.getSize() > MAX_RECEIPT_BYTES) {
            throw new IllegalArgumentException("Receipt file exceeds the 10 MB limit.");
        }
        String orig = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "receipt.jpg";
        int dot = orig.lastIndexOf('.');
        String ext = dot >= 0 ? orig.substring(dot).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_RECEIPT_EXT.contains(ext)) {
            throw new IllegalArgumentException("Only JPG, PNG, WEBP, or PDF bank transfer receipts are accepted.");
        }
        try {
            Path dir = com.lunva.config.WebMediaConfig.resolveUploadsDir("receipts");
            Files.createDirectories(dir);
            String filename = "slip-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8) + ext;
            Path dest = dir.resolve(filename).normalize();
            if (!dest.startsWith(dir)) {
                throw new IllegalArgumentException("Invalid receipt file path.");
            }
            Files.copy(file.getInputStream(), dest, StandardCopyOption.REPLACE_EXISTING);
            return "/api/payments/receipts/" + filename;
        } catch (IOException e) {
            throw new RuntimeException("Could not store uploaded bank receipt: " + e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public Optional<Payment> findPaymentByReceiptFilename(String filename) {
        if (filename == null || filename.isBlank()) return Optional.empty();
        return paymentRepository.findFirstByReceiptFileUrlEndingWith(filename.trim());
    }

    public PaymentResponseDto processPayment(PaymentRequestDto paymentRequest) {
        Order booking = bookingRepository.findByIdWithEvent(paymentRequest.getBookingId());
        if (booking == null) {
            throw new RuntimeException("Order not found with ID: " + paymentRequest.getBookingId());
        }

        if (!"CONFIRMED".equalsIgnoreCase(booking.getStatus())
                && !"AWAITING_VERIFICATION".equalsIgnoreCase(booking.getStatus())
                && !"PENDING".equalsIgnoreCase(booking.getStatus())) {
            throw new RuntimeException("Payment has already been finalized for this order.");
        }

        // payments.booking_id is UNIQUE: never create a second settlement for the same order
        paymentRepository.findByBooking(booking).ifPresent(existing -> {
            throw new RuntimeException("A settlement (" + existing.getNormalizedStatus() + ") is already recorded for this order.");
        });

        String method = paymentRequest.getPaymentMethod() != null && !paymentRequest.getPaymentMethod().trim().isEmpty()
                ? paymentRequest.getPaymentMethod().trim().toUpperCase()
                : "COD";

        Double totalAmount = booking.getTotalAmount();
        if (totalAmount == null || totalAmount <= 0) {
            Double eventPrice = (booking.getEvent() != null && booking.getEvent().getPrice() != null) ? booking.getEvent().getPrice() : 0.0;
            int seats = booking.getNumberOfSeats() != null ? booking.getNumberOfSeats() : 1;
            totalAmount = seats * eventPrice;
        }

        String transactionId = generateTransactionId();
        String paymentStatus;
        String storedPaymentRef;
        String provider = "INTERNAL";
        String externalRef = null;
        String gatewayTxnId = null;

        if ("COD".equals(method)) {
            paymentStatus = PaymentStatus.PENDING.name();
            storedPaymentRef = "CASH_ON_DELIVERY";
        } else if ("BANK_TRANSFER".equals(method)) {
            paymentStatus = PaymentStatus.PENDING_VERIFICATION.name();
            provider = "BANK";
            String ref = paymentRequest.getPaymentReference();
            if (ref == null || ref.trim().isEmpty()) {
                throw new RuntimeException("Please enter your Bank Transfer Reference / Slip Number for verification.");
            }
            externalRef = ref.trim();
            storedPaymentRef = "BANK_REF:" + externalRef;
        } else if ("CARD".equals(method) || "GATEWAY".equals(method) || "PAYHERE_CARD".equals(method)) {
            if (!gatewayVerifier.isConfigured()) {
                throw new RuntimeException("Live card payment gateway is not configured on this server. "
                        + "LUNVA never simulates card payments or stores raw card details. Please choose Cash on Delivery (COD) or Direct Bank Transfer.");
            }
            String gatewayTxn = gatewayVerifier.verify(paymentRequest.getPaymentReference(), totalAmount);
            if (gatewayTxn == null) {
                throw new RuntimeException("Card payment could not be verified: the gateway confirmation signature is missing or invalid.");
            }
            paymentStatus = PaymentStatus.PAID.name();
            provider = "GATEWAY";
            gatewayTxnId = gatewayTxn;
            storedPaymentRef = "GATEWAY_TXN:" + gatewayTxn;
        } else {
            throw new RuntimeException("Unsupported payment method: " + method);
        }

        // Never store raw card numbers, expiry dates, or CVVs
        Payment payment = new Payment();
        payment.setPaymentReference(storedPaymentRef);
        payment.setCardHolderName(paymentRequest.getCardHolderName() != null && !paymentRequest.getCardHolderName().trim().isEmpty()
                ? paymentRequest.getCardHolderName().trim().toUpperCase()
                : booking.getBookingName().toUpperCase());
        payment.setAmount(totalAmount);
        payment.setPaymentStatus(paymentStatus);
        payment.setPaymentMethod(method);
        payment.setPaymentChannel(booking.getOrderChannel() != null ? booking.getOrderChannel() : "ONLINE");
        payment.setProvider(provider);
        payment.setCurrency("LKR");
        payment.setGatewayPaymentId(gatewayTxnId);
        payment.setExternalReference(externalRef);
        payment.setPaymentDate(LocalDateTime.now());
        payment.setUpdatedAt(LocalDateTime.now());
        payment.setTransactionId(transactionId);
        payment.setBooking(booking);
        if (PaymentStatus.PAID.name().equals(paymentStatus)) {
            payment.setVerifiedBy("GATEWAY_HMAC");
            payment.setVerifiedAt(LocalDateTime.now());
        }

        Payment savedPayment = paymentRepository.save(payment);

        booking.setPaymentMethod(method);
        booking.setPaymentStatus(paymentStatus);
        if (PaymentStatus.PAID.name().equals(paymentStatus)) {
            booking.setStatus("CONFIRMED");
            creditLoyaltyIfEligible(booking, totalAmount);
        } else {
            booking.setStatus("CONFIRMED");
        }
        bookingRepository.save(booking);

        recordTransaction(savedPayment, booking, booking.getTrackingNumber(), payment.getPaymentChannel(),
                method, provider, "INITIATED", null, paymentStatus, totalAmount,
                gatewayTxnId, externalRef, null, null,
                PaymentStatus.PAID.name().equals(paymentStatus) ? Boolean.TRUE : null,
                "PAY-" + savedPayment.getId() + "-INIT",
                booking.getCustomerEmail(), null, "Payment initiated via /payment/process");

        return new PaymentResponseDto(
                savedPayment.getId(),
                savedPayment.getTransactionId(),
                savedPayment.getPaymentStatus(),
                savedPayment.getAmount(),
                savedPayment.getPaymentDate(),
                booking.getEvent() != null ? booking.getEvent().getEventName() : "",
                booking.getNumberOfSeats(),
                booking.getBookingName()
        );
    }

    /**
     * Official server-to-server PayHere IPN notification processor.
     * Verifies MD5 signature, merchant_id, order_id, currency, and exact server-stored LKR amount.
     * Completely idempotent: duplicate notifications never double-credit points or double-restore stock.
     */
    public Map<String, Object> processPayHereNotification(Map<String, String> params) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (payHereService == null || !payHereService.hasCredentials()) {
            result.put("accepted", false);
            result.put("message", "PayHere gateway is not configured on this server.");
            return result;
        }

        String incomingMerchant = params.getOrDefault("merchant_id", "").trim();
        String orderId = params.getOrDefault("order_id", "").trim();
        String payherePaymentId = params.getOrDefault("payment_id", "").trim();
        String payhereAmountStr = params.getOrDefault("payhere_amount", "").trim();
        String payhereCurrency = params.getOrDefault("payhere_currency", "").trim();
        String statusCode = params.getOrDefault("status_code", "").trim();
        String md5sig = params.getOrDefault("md5sig", "").trim();
        String statusMessage = params.getOrDefault("status_message", "").trim();
        String cardMethod = params.getOrDefault("method", "PAYHERE_CARD").trim();

        if (orderId.isEmpty() || statusCode.isEmpty() || md5sig.isEmpty()) {
            result.put("accepted", false);
            result.put("message", "Missing required PayHere callback parameters.");
            return result;
        }

        boolean sigValid = payHereService.verifyNotificationSignature(
                incomingMerchant, orderId, payhereAmountStr, payhereCurrency, statusCode, md5sig);

        List<Payment> payments = paymentRepository.findByOrderReferenceWithBooking(orderId);
        Payment payment = payments.isEmpty() ? null : payments.get(0);
        Order primaryBooking = payment != null ? payment.getBooking() : null;

        if (!sigValid) {
            recordTransaction(payment, primaryBooking, orderId, "ONLINE", "PAYHERE_CARD", "PAYHERE",
                    "PAYHERE_CALLBACK_REJECTED", payment != null ? payment.getNormalizedStatus() : null,
                    payment != null ? payment.getNormalizedStatus() : PaymentStatus.FAILED.name(),
                    payment != null ? payment.getAmount() : 0.0,
                    payherePaymentId, null, null, statusCode, false,
                    null, "PAYHERE_IPN", "Invalid PayHere MD5 signature or merchant ID", statusMessage);
            result.put("accepted", false);
            result.put("message", "Invalid PayHere notification signature.");
            return result;
        }

        if (payment == null || primaryBooking == null) {
            result.put("accepted", false);
            result.put("message", "Order reference not found: " + orderId);
            return result;
        }

        // Verify currency is LKR
        if (!"LKR".equalsIgnoreCase(payhereCurrency)) {
            recordTransaction(payment, primaryBooking, orderId, "ONLINE", "PAYHERE_CARD", "PAYHERE",
                    "PAYHERE_CALLBACK_REJECTED", payment.getNormalizedStatus(), payment.getNormalizedStatus(),
                    payment.getAmount(), payherePaymentId, null, null, statusCode, true,
                    null, "PAYHERE_IPN", "Currency mismatch: expected LKR, received " + payhereCurrency, statusMessage);
            result.put("accepted", false);
            result.put("message", "Currency mismatch.");
            return result;
        }

        // Verify exact amount against authoritative server-stored total (prevents amount tampering!)
        double notifiedAmount;
        try {
            notifiedAmount = Double.parseDouble(payhereAmountStr);
        } catch (NumberFormatException ex) {
            result.put("accepted", false);
            result.put("message", "Invalid payhere_amount format.");
            return result;
        }
        double expectedAmount = payment.getAmount() != null ? payment.getAmount() : 0.0;
        if (Math.abs(notifiedAmount - expectedAmount) > 0.015) {
            recordTransaction(payment, primaryBooking, orderId, "ONLINE", "PAYHERE_CARD", "PAYHERE",
                    "PAYHERE_CALLBACK_REJECTED", payment.getNormalizedStatus(), payment.getNormalizedStatus(),
                    notifiedAmount, payherePaymentId, null, null, statusCode, true,
                    null, "PAYHERE_IPN",
                    String.format(Locale.US, "Amount tampering/mismatch detected: expected %.2f, notified %.2f", expectedAmount, notifiedAmount),
                    statusMessage);
            result.put("accepted", false);
            result.put("message", "Amount mismatch detected.");
            return result;
        }

        // Idempotency check on exact (order, gatewayPaymentId, statusCode)
        String callbackKey = "PAYHERE:" + orderId + ":" + (payherePaymentId.isEmpty() ? "NOID" : payherePaymentId) + ":" + statusCode;
        if (transactionRepository != null && transactionRepository.existsByIdempotencyKey(callbackKey)) {
            result.put("accepted", true);
            result.put("duplicate", true);
            result.put("paymentStatus", payment.getNormalizedStatus());
            result.put("message", "Duplicate PayHere notification acknowledged idempotently.");
            return result;
        }

        PaymentStatus currentStatus = PaymentStatus.normalize(payment.getPaymentStatus());
        PaymentStatus nextStatus = switch (statusCode) {
            case "2" -> PaymentStatus.PAID;
            case "0" -> PaymentStatus.PENDING;
            case "-1" -> PaymentStatus.CANCELLED;
            case "-2" -> PaymentStatus.FAILED;
            case "-3" -> PaymentStatus.REFUNDED;
            default -> PaymentStatus.FAILED;
        };

        // Guard: never downgrade an already PAID order on delayed PENDING/CANCELLED/FAILED callbacks
        if (currentStatus == PaymentStatus.PAID && nextStatus != PaymentStatus.REFUNDED && nextStatus != PaymentStatus.PAID) {
            recordTransaction(payment, primaryBooking, orderId, "ONLINE", "PAYHERE_CARD", "PAYHERE",
                    "PAYHERE_CALLBACK_IGNORED", currentStatus.name(), currentStatus.name(),
                    expectedAmount, payherePaymentId, cardMethod, null, statusCode, true,
                    callbackKey, "PAYHERE_IPN", null,
                    "Ignored out-of-order status_code=" + statusCode + " because order is already PAID.");
            result.put("accepted", true);
            result.put("duplicate", true);
            result.put("paymentStatus", currentStatus.name());
            return result;
        }

        // Guard: duplicate PAID callback with a different gateway ref or repeated delivery
        if (currentStatus == PaymentStatus.PAID && nextStatus == PaymentStatus.PAID) {
            recordTransaction(payment, primaryBooking, orderId, "ONLINE", "PAYHERE_CARD", "PAYHERE",
                    "PAYHERE_CALLBACK_DUPLICATE", currentStatus.name(), currentStatus.name(),
                    expectedAmount, payherePaymentId, cardMethod, null, statusCode, true,
                    callbackKey, "PAYHERE_IPN", null, "Order already marked PAID.");
            result.put("accepted", true);
            result.put("duplicate", true);
            result.put("paymentStatus", PaymentStatus.PAID.name());
            return result;
        }

        payment.setPaymentStatus(nextStatus.name());
        payment.setPaymentMethod("PAYHERE_CARD");
        payment.setProvider("PAYHERE");
        if (!payherePaymentId.isEmpty()) {
            payment.setGatewayPaymentId(payherePaymentId);
            payment.setPaymentReference("PAYHERE_TXN:" + payherePaymentId);
        }
        payment.setExternalReference(cardMethod);
        payment.setUpdatedAt(LocalDateTime.now());

        List<Order> allOrderLines = bookingRepository.findByTrackingNumberWithEvent(orderId);
        if (allOrderLines.isEmpty()) allOrderLines = List.of(primaryBooking);

        if (nextStatus == PaymentStatus.PAID) {
            payment.setVerifiedBy("PAYHERE_IPN");
            payment.setVerifiedAt(LocalDateTime.now());
            payment.setFailureReason(null);
            for (Order b : allOrderLines) {
                b.setPaymentStatus(PaymentStatus.PAID.name());
                b.setStatus("CONFIRMED");
                bookingRepository.save(b);
            }
            creditLoyaltyIfEligible(primaryBooking, expectedAmount);
            if (deliveryService != null) {
                deliveryService.recordStatusChange(primaryBooking, "Confirmed", "PayHere Gateway (LKR)",
                        "Online card payment verified by PayHere (Ref: " + payherePaymentId + "). Order queued for atelier packing.", "PAYHERE_IPN");
            }
        } else if (nextStatus == PaymentStatus.FAILED || nextStatus == PaymentStatus.CANCELLED) {
            String reason = !statusMessage.isBlank() ? statusMessage
                    : (nextStatus == PaymentStatus.CANCELLED ? "Customer cancelled PayHere checkout" : "Card payment declined by PayHere");
            payment.setFailureReason(reason);
            boolean shouldRestore = !PaymentStatus.isTerminalNonRevenue(currentStatus.name());
            for (Order b : allOrderLines) {
                if (shouldRestore && inventoryAuditService != null) {
                    inventoryAuditService.restoreStock(
                            b.getEvent(), resolveVariant(b), b.getNumberOfSeats() != null ? b.getNumberOfSeats() : 1,
                            "PAYMENT_" + nextStatus.name(), "ONLINE", orderId,
                            "PAYHERE_IPN", "Automatic stock release after PayHere " + nextStatus.name()
                    );
                }
                b.setPaymentStatus(nextStatus.name());
                b.setStatus("CANCELLED");
                b.setDeliveryStatus("Cancelled");
                bookingRepository.save(b);
            }
        } else if (nextStatus == PaymentStatus.REFUNDED) {
            payment.setRefundedAmount(expectedAmount);
            payment.setRefundReason(!statusMessage.isBlank() ? statusMessage : "PayHere Chargeback / Refund");
            payment.setRefundedBy("PAYHERE_IPN");
            payment.setRefundedAt(LocalDateTime.now());
            for (Order b : allOrderLines) {
                b.setPaymentStatus(PaymentStatus.REFUNDED.name());
                b.setStatus("REFUNDED");
                bookingRepository.save(b);
            }
        } else {
            for (Order b : allOrderLines) {
                b.setPaymentStatus(PaymentStatus.PENDING.name());
                bookingRepository.save(b);
            }
        }

        paymentRepository.save(payment);

        recordTransaction(payment, primaryBooking, orderId, "ONLINE", "PAYHERE_CARD", "PAYHERE",
                "PAYHERE_CALLBACK", currentStatus.name(), nextStatus.name(),
                expectedAmount, payherePaymentId, cardMethod, null, statusCode, true,
                callbackKey, "PAYHERE_IPN", payment.getFailureReason(),
                "Verified PayHere IPN status_code=" + statusCode + (!statusMessage.isBlank() ? " (" + statusMessage + ")" : ""));

        result.put("accepted", true);
        result.put("duplicate", false);
        result.put("paymentStatus", nextStatus.name());
        result.put("orderReference", orderId);
        return result;
    }

    /**
     * Marks a still-PENDING PayHere order as CANCELLED when the customer clicks Cancel on PayHere.
     * NEVER alters an already PAID or REFUNDED order.
     */
    public Payment markOrderCancelledByCustomer(String orderRef, String actor) {
        List<Payment> payments = paymentRepository.findByOrderReferenceWithBooking(orderRef);
        if (payments.isEmpty()) return null;
        Payment payment = payments.get(0);
        PaymentStatus current = PaymentStatus.normalize(payment.getPaymentStatus());
        if (current != PaymentStatus.PENDING) {
            return payment; // Already paid/failed/cancelled/refunded: idempotent no-op
        }

        payment.setPaymentStatus(PaymentStatus.CANCELLED.name());
        payment.setFailureReason("Customer cancelled payment before completion.");
        payment.setUpdatedAt(LocalDateTime.now());
        paymentRepository.save(payment);

        List<Order> lines = bookingRepository.findByTrackingNumberWithEvent(orderRef);
        if (lines.isEmpty() && payment.getBooking() != null) lines = List.of(payment.getBooking());
        for (Order b : lines) {
            if (inventoryAuditService != null) {
                inventoryAuditService.restoreStock(
                        b.getEvent(), resolveVariant(b), b.getNumberOfSeats() != null ? b.getNumberOfSeats() : 1,
                        "PAYMENT_CANCELLED", "ONLINE", orderRef,
                        actor != null ? actor : "Customer", "Stock released after cancelled online payment"
                );
            }
            b.setPaymentStatus(PaymentStatus.CANCELLED.name());
            b.setStatus("CANCELLED");
            b.setDeliveryStatus("Cancelled");
            bookingRepository.save(b);
        }

        recordTransaction(payment, payment.getBooking(), orderRef, "ONLINE", payment.getPaymentMethod(),
                payment.getProvider(), "CUSTOMER_CANCELLED", current.name(), PaymentStatus.CANCELLED.name(),
                payment.getAmount(), payment.getGatewayPaymentId(), payment.getExternalReference(),
                payment.getReceiptFileUrl(), "-1", null, "CANCEL-" + orderRef,
                actor != null ? actor : "Customer", payment.getFailureReason(), "Customer returned via PayHere cancel URL");
        return payment;
    }

    /**
     * Admin-authorized payment verification, settlement confirmation, failure marking, or refund processing.
     * Keeps payment status separate from order fulfillment while synchronizing stock & loyalty safely.
     */
    public Payment verifyPaymentStatus(Long paymentId, String newStatus) {
        return verifyPaymentStatus(paymentId, newStatus, "Admin", null, true);
    }

    public Payment verifyPaymentStatus(Long paymentId, String rawNewStatus, String actor, String reason, boolean restoreStockOnRefund) {
        Payment payment = paymentRepository.findByIdWithBookingAndEvent(paymentId);
        if (payment == null) {
            payment = paymentRepository.findById(paymentId)
                    .orElseThrow(() -> new IllegalArgumentException("Payment record not found: " + paymentId));
        }

        PaymentStatus prev = PaymentStatus.normalize(payment.getPaymentStatus());
        PaymentStatus next = PaymentStatus.normalize(rawNewStatus);

        if (prev == PaymentStatus.REFUNDED && next == PaymentStatus.REFUNDED) {
            throw new IllegalArgumentException("Payment #" + paymentId + " has already been refunded.");
        }

        String safeActor = (actor != null && !actor.isBlank()) ? actor.trim() : "Admin";
        payment.setPaymentStatus(next.name());
        payment.setUpdatedAt(LocalDateTime.now());

        if (next == PaymentStatus.PAID) {
            payment.setVerifiedBy(safeActor);
            payment.setVerifiedAt(LocalDateTime.now());
            payment.setFailureReason(null);
        } else if (next == PaymentStatus.REFUNDED) {
            payment.setRefundedAmount(payment.getAmount());
            payment.setRefundReason(reason != null && !reason.isBlank() ? reason.trim() : "Admin-authorized refund");
            payment.setRefundedBy(safeActor);
            payment.setRefundedAt(LocalDateTime.now());
        } else if (next == PaymentStatus.FAILED || next == PaymentStatus.CANCELLED) {
            payment.setFailureReason(reason != null && !reason.isBlank() ? reason.trim() : "Marked " + next.name() + " by " + safeActor);
        }

        Payment saved = paymentRepository.save(payment);

        Order primary = payment.getBooking();
        if (primary != null) {
            String orderRef = primary.getTrackingNumber() != null ? primary.getTrackingNumber() : ("ORD-" + primary.getId());
            List<Order> lines = primary.getTrackingNumber() != null
                    ? bookingRepository.findByTrackingNumberWithEvent(primary.getTrackingNumber())
                    : List.of(primary);
            if (lines.isEmpty()) lines = List.of(primary);

            boolean releaseStock = restoreStockOnRefund
                    && (next == PaymentStatus.REFUNDED || next == PaymentStatus.FAILED || next == PaymentStatus.CANCELLED)
                    && !PaymentStatus.isTerminalNonRevenue(prev.name());

            for (Order b : lines) {
                b.setPaymentStatus(next.name());
                if (next == PaymentStatus.PAID) {
                    if ("AWAITING_VERIFICATION".equalsIgnoreCase(b.getStatus()) || "PENDING".equalsIgnoreCase(b.getStatus())) {
                        b.setStatus("CONFIRMED");
                    }
                } else if (next == PaymentStatus.REFUNDED) {
                    b.setStatus("REFUNDED");
                    b.setReturnStatus("REFUNDED");
                } else if (next == PaymentStatus.CANCELLED || next == PaymentStatus.FAILED) {
                    b.setStatus("CANCELLED");
                    b.setDeliveryStatus("Cancelled");
                }
                if (releaseStock && inventoryAuditService != null) {
                    inventoryAuditService.restoreStock(
                            b.getEvent(), resolveVariant(b), b.getNumberOfSeats() != null ? b.getNumberOfSeats() : 1,
                            "ADMIN_" + next.name(), b.getOrderChannel(), orderRef,
                            safeActor, reason != null && !reason.isBlank() ? reason : "Stock restored on payment " + next.name()
                    );
                }
                bookingRepository.save(b);
            }

            if (next == PaymentStatus.PAID) {
                creditLoyaltyIfEligible(primary, payment.getAmount() != null ? payment.getAmount() : 0.0);
                if (deliveryService != null && prev != PaymentStatus.PAID) {
                    deliveryService.recordStatusChange(primary,
                            primary.getDeliveryStatus() != null && !"Pending".equalsIgnoreCase(primary.getDeliveryStatus())
                                    ? primary.getDeliveryStatus() : "Confirmed",
                            "LUNVA Accounts & Verification Desk",
                            "Payment verified and marked PAID by " + safeActor + ".", safeActor);
                }
            }

            recordTransaction(saved, primary, orderRef, saved.getPaymentChannel(), saved.getPaymentMethod(),
                    saved.getProvider(),
                    next == PaymentStatus.REFUNDED ? "ADMIN_REFUNDED" : "ADMIN_VERIFIED",
                    prev.name(), next.name(), saved.getAmount(),
                    saved.getGatewayPaymentId(), saved.getExternalReference(), saved.getReceiptFileUrl(),
                    null, null, null, safeActor, saved.getFailureReason(),
                    reason != null && !reason.isBlank() ? reason : ("Status updated " + prev.name() + " -> " + next.name()));
        }
        return saved;
    }

    private void creditLoyaltyIfEligible(Order booking, double amount) {
        if (booking == null || userRepository == null || booking.getLoyaltyPointsAwarded() != null) return;
        if (booking.getCustomerEmail() == null || booking.getCustomerEmail().isBlank()) return;
        int pts = (int) Math.floor(Math.max(0.0, amount) / 100.0);
        if (pts <= 0) return;
        userRepository.findByEmail(booking.getCustomerEmail().trim().toLowerCase()).ifPresent(u -> {
            u.setLoyaltyPoints((u.getLoyaltyPoints() != null ? u.getLoyaltyPoints() : 0) + pts);
            userRepository.save(u);
            booking.setLoyaltyPointsAwarded(pts);
            bookingRepository.save(booking);
        });
    }

    @Transactional(readOnly = true)
    public Optional<Payment> getPaymentByOrderReference(String orderRef) {
        if (orderRef == null || orderRef.isBlank()) return Optional.empty();
        List<Payment> list = paymentRepository.findByOrderReferenceWithBooking(orderRef.trim());
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Transactional(readOnly = true)
    public List<PaymentTransaction> getPaymentHistoryByPaymentId(Long paymentId) {
        if (transactionRepository == null || paymentId == null) return List.of();
        return transactionRepository.findByPaymentIdOrderByCreatedAtDescIdDesc(paymentId);
    }

    @Transactional(readOnly = true)
    public List<PaymentTransaction> getPaymentHistoryByOrderRef(String orderRef) {
        if (transactionRepository == null || orderRef == null || orderRef.isBlank()) return List.of();
        return transactionRepository.findByOrderReferenceIgnoreCaseOrderByCreatedAtDescIdDesc(orderRef.trim());
    }

    /**
     * Real-database Admin Payment Analytics: KPIs, filtered transactions, pending queue,
     * failed payment details, method splits, and daily payment summaries.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getAdminPaymentDashboardData(String channelFilter, String statusFilter, String methodFilter, String query) {
        List<Payment> all = paymentRepository.findAllWithBookingAndEvent();

        double totalPaidRevenue = 0.0;
        double onlinePaidRevenue = 0.0;
        double posPaidRevenue = 0.0;
        double pendingCodTotal = 0.0;
        double pendingVerificationTotal = 0.0;
        double refundedTotal = 0.0;
        long paidCount = 0, pendingCount = 0, pendingVerifCount = 0, failedCount = 0, cancelledCount = 0, refundedCount = 0;

        Map<LocalDate, Map<String, Object>> dailyMap = new TreeMap<>(Comparator.reverseOrder());

        for (Payment p : all) {
            double amt = p.getAmount() != null ? p.getAmount() : 0.0;
            PaymentStatus st = PaymentStatus.normalize(p.getPaymentStatus());
            boolean isPos = "POS".equalsIgnoreCase(p.getPaymentChannel());

            switch (st) {
                case PAID -> {
                    paidCount++;
                    totalPaidRevenue += amt;
                    if (isPos) posPaidRevenue += amt; else onlinePaidRevenue += amt;
                }
                case PENDING -> {
                    pendingCount++;
                    pendingCodTotal += amt;
                }
                case PENDING_VERIFICATION -> {
                    pendingVerifCount++;
                    pendingVerificationTotal += amt;
                }
                case FAILED -> failedCount++;
                case CANCELLED -> cancelledCount++;
                case REFUNDED -> {
                    refundedCount++;
                    refundedTotal += (p.getRefundedAmount() != null ? p.getRefundedAmount() : amt);
                }
            }

            if (p.getPaymentDate() != null) {
                LocalDate day = p.getPaymentDate().toLocalDate();
                Map<String, Object> d = dailyMap.computeIfAbsent(day, k -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("date", k.toString());
                    row.put("onlinePaid", 0.0);
                    row.put("posPaid", 0.0);
                    row.put("pending", 0.0);
                    row.put("refunded", 0.0);
                    row.put("count", 0);
                    return row;
                });
                d.put("count", ((Integer) d.get("count")) + 1);
                if (st == PaymentStatus.PAID) {
                    if (isPos) d.put("posPaid", ((Double) d.get("posPaid")) + amt);
                    else d.put("onlinePaid", ((Double) d.get("onlinePaid")) + amt);
                } else if (st == PaymentStatus.PENDING || st == PaymentStatus.PENDING_VERIFICATION) {
                    d.put("pending", ((Double) d.get("pending")) + amt);
                } else if (st == PaymentStatus.REFUNDED) {
                    d.put("refunded", ((Double) d.get("refunded")) + amt);
                }
            }
        }

        String ch = channelFilter != null ? channelFilter.trim().toUpperCase() : "ALL";
        String sf = statusFilter != null ? statusFilter.trim().toUpperCase() : "ALL";
        String mf = methodFilter != null ? methodFilter.trim().toUpperCase() : "ALL";
        String q = query != null ? query.trim().toLowerCase() : "";

        List<Payment> filtered = all.stream().filter(p -> {
            if (!"ALL".equals(ch) && !ch.equalsIgnoreCase(p.getPaymentChannel())) return false;
            if (!"ALL".equals(sf) && !sf.equalsIgnoreCase(p.getNormalizedStatus())) return false;
            if (!"ALL".equals(mf)) {
                String pm = p.getPaymentMethod() != null ? p.getPaymentMethod().toUpperCase() : "";
                if ("CARD".equals(mf) || "PAYHERE_CARD".equals(mf)) {
                    if (!pm.contains("PAYHERE") && !pm.equals("CARD") && !pm.equals("GATEWAY")) return false;
                } else if ("POS_CARD_TERMINAL".equals(mf)) {
                    if (!pm.contains("TERMINAL") && !(pm.equals("CARD") && "POS".equalsIgnoreCase(p.getPaymentChannel()))) return false;
                } else if (!pm.equalsIgnoreCase(mf)) {
                    return false;
                }
            }
            if (!q.isEmpty()) {
                String haystack = String.join(" ",
                        String.valueOf(p.getId()),
                        p.getTransactionId() != null ? p.getTransactionId() : "",
                        p.getPaymentReference() != null ? p.getPaymentReference() : "",
                        p.getCardHolderName() != null ? p.getCardHolderName() : "",
                        p.getExternalReference() != null ? p.getExternalReference() : "",
                        p.getGatewayPaymentId() != null ? p.getGatewayPaymentId() : "",
                        p.getBooking() != null && p.getBooking().getTrackingNumber() != null ? p.getBooking().getTrackingNumber() : "",
                        p.getBooking() != null && p.getBooking().getBookingName() != null ? p.getBooking().getBookingName() : ""
                ).toLowerCase();
                if (!haystack.contains(q)) return false;
            }
            return true;
        }).toList();

        List<Payment> pendingVerificationQueue = all.stream()
                .filter(p -> PaymentStatus.normalize(p.getPaymentStatus()) == PaymentStatus.PENDING_VERIFICATION)
                .toList();
        List<Payment> failedPayments = all.stream()
                .filter(p -> {
                    PaymentStatus st = PaymentStatus.normalize(p.getPaymentStatus());
                    return st == PaymentStatus.FAILED || st == PaymentStatus.CANCELLED;
                })
                .toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("payments", filtered);
        out.put("allCount", all.size());
        out.put("pendingVerificationQueue", pendingVerificationQueue);
        out.put("failedPayments", failedPayments);
        out.put("dailySummaries", dailyMap.values().stream().limit(14).toList());
        out.put("totalPaidRevenue", totalPaidRevenue);
        out.put("onlinePaidRevenue", onlinePaidRevenue);
        out.put("posPaidRevenue", posPaidRevenue);
        out.put("pendingCodTotal", pendingCodTotal);
        out.put("pendingVerificationTotal", pendingVerificationTotal);
        out.put("refundedTotal", refundedTotal);
        out.put("paidCount", paidCount);
        out.put("pendingCount", pendingCount);
        out.put("pendingVerifCount", pendingVerifCount);
        out.put("failedCount", failedCount);
        out.put("cancelledCount", cancelledCount);
        out.put("refundedCount", refundedCount);
        return out;
    }

    private OrderSummaryDto convertToBookingSummaryDto(Order booking) {
        Double totalPrice = booking.getTotalAmount();
        if (totalPrice == null || totalPrice <= 0) {
            Double eventPrice = (booking.getEvent() != null && booking.getEvent().getPrice() != null) ? booking.getEvent().getPrice() : 0.0;
            int seats = booking.getNumberOfSeats() != null ? booking.getNumberOfSeats() : 0;
            totalPrice = seats * eventPrice;
        }

        return new OrderSummaryDto(
                booking.getId(),
                booking.getEvent() != null ? booking.getEvent().getEventName() : "Atelier Garment",
                booking.getEvent() != null ? booking.getEvent().getVenue() : "LUNVA Colombo Atelier",
                booking.getEvent() != null ? booking.getEvent().getEventDate() : null,
                booking.getNumberOfSeats(),
                totalPrice,
                booking.getBookingName(),
                booking.getCustomerEmail(),
                booking.getStatus(),
                booking.getBookingDate()
        );
    }

    private String generateTransactionId() {
        return "TXN-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    public List<Payment> getAllPayments() {
        return paymentRepository.findAllWithBookingAndEvent();
    }

    public Payment getPaymentById(Long paymentId) {
        return paymentRepository.findByIdWithBookingAndEvent(paymentId);
    }
}
