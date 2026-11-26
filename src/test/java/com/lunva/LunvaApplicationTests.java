package com.lunva;

import com.lunva.entity.Order;
import com.lunva.entity.Category;
import com.lunva.entity.Coupon;
import com.lunva.entity.Product;
import com.lunva.entity.Payment;
import com.lunva.entity.User;
import com.lunva.repository.CategoryRepository;
import com.lunva.repository.CouponRepository;
import com.lunva.service.CategoryService;
import com.lunva.service.CouponService;
import com.lunva.service.PaymentGatewayVerifier;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LunvaApplicationTests {

    @Test
    void userFullNameAndRoleDefaultsWork() {
        User user = new User("Amaya", "Perera", "amaya@lunva.lk", "Secret@123");
        assertEquals("Amaya Perera", user.getFullName());
        assertEquals("ROLE_CUSTOMER", user.getRole());
    }

    @Test
    void paymentMethodInferenceAndNoRawCardFieldsPresent() {
        Order cardOrder = new Order();
        cardOrder.setPaymentMethod("CARD");
        Payment cardPayment = new Payment();
        cardPayment.setBooking(cardOrder);
        cardPayment.setPaymentReference("PAYHERE_MASKED_4242");
        assertEquals("CARD", cardPayment.getPaymentMethod());

        Payment fallbackPayment = new Payment();
        assertEquals("COD", fallbackPayment.getPaymentMethod());

        // Security regression guard: raw card number / CVV / expiry fields must never exist on Payment or request DTOs
        for (Class<?> cls : java.util.List.of(Payment.class, com.lunva.dto.CheckoutRequestDto.class, com.lunva.dto.PaymentRequestDto.class)) {
            java.util.List<String> fieldNames = java.util.Arrays.stream(cls.getDeclaredFields()).map(java.lang.reflect.Field::getName).toList();
            assertFalse(fieldNames.contains("cardNumber"), cls.getSimpleName() + " must not declare cardNumber");
            assertFalse(fieldNames.contains("cvv"), cls.getSimpleName() + " must not declare cvv");
            assertFalse(fieldNames.contains("expiryDate"), cls.getSimpleName() + " must not declare expiryDate");
        }
    }

    @Test
    void paymentGatewayVerifierRejectsForgedTokensAndUnconfiguredSecrets() {
        PaymentGatewayVerifier verifier = new PaymentGatewayVerifier();
        ReflectionTestUtils.setField(verifier, "gatewaySecret", "");
        assertFalse(verifier.isConfigured());
        assertNull(verifier.verify("tok_verified_12345", 48500.0));

        ReflectionTestUtils.setField(verifier, "gatewaySecret", "test-gateway-hmac-secret");
        assertTrue(verifier.isConfigured());
        assertNull(verifier.verify("tok_verified_forged", 48500.0), "Forged prefix token without valid HMAC must be rejected");
        assertNull(verifier.verify("gw_txn_001:deadbeef", 48500.0), "Invalid HMAC signature must be rejected");
    }

    @Test
    void collectionFilteringAndHoverImagesWorkAccurately() {
        Product dress = new Product();
        dress.setId(10L);
        dress.setEventName("Ethereal Pleated Silk Maxi Dress");
        dress.setEventType("Dresses");
        dress.setPrice(48500.0);
        dress.setImageUrl("https://images.unsplash.com/photo-1595777457583-95e059d581b8?auto=format&fit=crop&w=1000&q=85");
        dress.setMaxCapacity(20);
        dress.setBookedSeats(15);

        Product shorts = new Product();
        shorts.setId(11L);
        shorts.setEventName("Selvedge Denim Summer Shorts");
        shorts.setEventType("Shorts");
        shorts.setPrice(11500.0);
        shorts.setImageUrl("https://images.unsplash.com/photo-1565084888279-aca607ecce0c?auto=format&fit=crop&w=1000&q=85");
        shorts.setMaxCapacity(30);
        shorts.setBookedSeats(8);

        assertTrue(com.lunva.controller.ProductController.matchesCategory(dress, "Dresses"));
        assertFalse(com.lunva.controller.ProductController.matchesCategory(shorts, "Dresses"));
        assertTrue(com.lunva.controller.ProductController.matchesCategory(shorts, "Shorts"));
        assertFalse(com.lunva.controller.ProductController.matchesCategory(shorts, "Denim"), "Denim shorts must stay in Shorts, not leak into Denim jeans");
        assertTrue(com.lunva.controller.ProductController.matchesCategory(dress, "Best Sellers"));
        assertTrue(com.lunva.controller.ProductController.matchesCategory(shorts, "Sale"));

        var counts = com.lunva.controller.ProductController.computeCategoryCounts(java.util.List.of(dress, shorts));
        assertEquals(2L, counts.get("All"));
        assertEquals(1L, counts.get("Dresses"));
        assertEquals(1L, counts.get("Shorts"));

        com.lunva.dto.GarmentVariantDto variant = new com.lunva.dto.GarmentVariantDto();
        variant.setEventId(10L);
        variant.setIsDefault(true);
        variant.setFrontImageUrl(dress.getImageUrl());
        variant.setBackImageUrl("https://images.unsplash.com/photo-1566174053879-31528523f8ae?auto=format&fit=crop&w=1200&q=85");
        var hoverMap = com.lunva.controller.ProductController.buildHoverImageMap(
                java.util.List.of(dress, shorts),
                java.util.Map.of(10L, java.util.List.of(variant))
        );
        assertEquals(variant.getBackImageUrl(), hoverMap.get(10L));
        assertNull(hoverMap.get(11L));
    }

    @Test
    void couponServiceValidatesPercentageFixedAndMinSpend() {
        CouponRepository repo = mock(CouponRepository.class);
        Coupon pctCoupon = new Coupon("LUXE10", "10% off over 10k", 10.0, null, 10000.0, true);
        when(repo.findByCodeIgnoreCaseAndIsActiveTrue("LUXE10")).thenReturn(Optional.of(pctCoupon));

        CouponService service = new CouponService();
        ReflectionTestUtils.setField(service, "couponRepository", repo);

        var belowMin = service.validateAndCalculate("LUXE10", 5000.0);
        assertEquals(false, belowMin.get("valid"));

        var valid = service.validateAndCalculate("LUXE10", 20000.0);
        assertEquals(true, valid.get("valid"));
        assertEquals(2000.0, (Double) valid.get("discountAmount"), 0.01);
        assertEquals(18000.0, (Double) valid.get("newSubtotal"), 0.01);
    }

    @Test
    void categoryServiceTogglesVisibilityCleanly() {
        CategoryRepository repo = mock(CategoryRepository.class);
        Category cat = new Category("Dresses", "dresses", "Evening & day dresses", "", 1, true, null);
        cat.setId(5L);
        when(repo.findById(5L)).thenReturn(Optional.of(cat));
        when(repo.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        CategoryService service = new CategoryService();
        ReflectionTestUtils.setField(service, "categoryRepository", repo);

        Category toggled = service.toggleCategory(5L);
        assertFalse(toggled.getIsActive());
    }

    @Test
    void reportServiceIsNullSafeAndComputesLiveInventoryHealth() {
        var userRepo = mock(com.lunva.repository.UserRepository.class);
        var eventRepo = mock(com.lunva.repository.ProductRepository.class);
        var payRepo = mock(com.lunva.repository.PaymentRepository.class);
        var bookRepo = mock(com.lunva.repository.OrderRepository.class);

        Product e1 = new Product();
        e1.setId(1L);
        e1.setEventType("Dresses");
        e1.setMaxCapacity(10);
        e1.setBookedSeats(2);
        e1.setImageUrl("https://images.unsplash.com/photo-1595777457583-95e059d581b8?auto=format&fit=crop&w=1000&q=85");
        e1.setImageStatus("VERIFIED");

        Product e2 = new Product();
        e2.setId(2L);
        e2.setEventType("Accessories");
        e2.setMaxCapacity(5);
        e2.setBookedSeats(2);
        e2.setImageStatus("NEEDS_IMAGE");

        Payment pNullDate = new Payment();
        pNullDate.setAmount(18500.0);
        pNullDate.setPaymentStatus("VERIFIED_PAID");
        pNullDate.setPaymentDate(null);

        Payment pValid = new Payment();
        pValid.setAmount(48500.0);
        pValid.setPaymentStatus("VERIFIED_PAID");
        pValid.setPaymentDate(java.time.LocalDateTime.now());

        when(userRepo.countAllUsers()).thenReturn(3L);
        when(eventRepo.countAllEvents()).thenReturn(2L);
        when(payRepo.countAllPayments()).thenReturn(2L);
        when(bookRepo.count()).thenReturn(2L);
        when(payRepo.getTotalRevenue()).thenReturn(67000.0);
        when(payRepo.getPendingReceivables()).thenReturn(15000.0);
        when(payRepo.getAverageTransaction()).thenReturn(33500.0);
        when(payRepo.findSuccessfulPayments()).thenReturn(java.util.List.of(pNullDate, pValid));
        when(payRepo.getSuccessfulPaymentsFromDate(any())).thenReturn(java.util.List.of(pNullDate, pValid));
        when(eventRepo.findAll()).thenReturn(java.util.List.of(e1, e2));

        var reportService = new com.lunva.service.ReportService();
        ReflectionTestUtils.setField(reportService, "userRepository", userRepo);
        ReflectionTestUtils.setField(reportService, "eventRepository", eventRepo);
        ReflectionTestUtils.setField(reportService, "paymentRepository", payRepo);
        ReflectionTestUtils.setField(reportService, "bookingRepository", bookRepo);

        var data = reportService.generateReport();
        assertEquals(67000.0, data.getTotalRevenue());
        assertEquals(15000.0, data.getPendingRevenue());
        assertEquals(100, data.getInStockPercentage());
        assertEquals(50, data.getImageVerifiedPercentage());
        assertEquals(1L, data.getLowStockCount());
        assertEquals(1L, data.getNeedsImageCount());
        assertEquals(1, data.getPaymentTrends().size(), "Null payment dates must be skipped cleanly without NPE");
    }

    @Test
    void canonicalCategoriesNormalizeAliasesAndEnforceDraftNonPurchasability() {
        assertEquals(10, CategoryService.CANONICAL_CATEGORIES.size());
        assertEquals("Dresses", CategoryService.CANONICAL_CATEGORIES.get(0));
        assertEquals("Tops & Blouses", CategoryService.CANONICAL_CATEGORIES.get(1));
        assertEquals("Trousers & Pants", CategoryService.CANONICAL_CATEGORIES.get(2));
        assertEquals("Denim & Jeans", CategoryService.CANONICAL_CATEGORIES.get(3));
        assertEquals("Co-ord Sets", CategoryService.CANONICAL_CATEGORIES.get(4));
        assertEquals("Skirts", CategoryService.CANONICAL_CATEGORIES.get(5));
        assertEquals("Shorts", CategoryService.CANONICAL_CATEGORIES.get(6));
        assertEquals("Menswear", CategoryService.CANONICAL_CATEGORIES.get(7));
        assertEquals("Basics", CategoryService.CANONICAL_CATEGORIES.get(8));
        assertEquals("Accessories", CategoryService.CANONICAL_CATEGORIES.get(9));

        assertEquals("Tops & Blouses", CategoryService.normalizeCategoryName("Tops"));
        assertEquals("Trousers & Pants", CategoryService.normalizeCategoryName("Trousers"));
        assertEquals("Denim & Jeans", CategoryService.normalizeCategoryName("Denim"));
        assertTrue(CategoryService.isDynamicCollection("New Arrivals"));
        assertTrue(CategoryService.isDynamicCollection("Best Sellers"));
        assertTrue(CategoryService.isDynamicCollection("Sale"));

        Product draftShirt = new Product();
        draftShirt.setId(99L);
        draftShirt.setEventName("Colombo Linen Resort Dress Shirt");
        draftShirt.setEventType("Menswear");
        draftShirt.setPrice(18500.0);
        draftShirt.setMaxCapacity(12);
        draftShirt.setBookedSeats(0);
        draftShirt.setPublicationStatus("DRAFT");

        assertTrue(draftShirt.isDraft());
        assertFalse(draftShirt.isPurchasable(), "Draft products must never be purchasable until admin verifies & publishes");
        assertTrue(com.lunva.controller.ProductController.matchesCategory(draftShirt, "Menswear"));
        assertFalse(com.lunva.controller.ProductController.matchesCategory(draftShirt, "Dresses"), "Menswear dress shirt must never leak into Dresses");
        assertFalse(com.lunva.controller.ProductController.matchesCategory(draftShirt, "Sale"), "Draft previews must not appear in live dynamic Sale collection");
    }

    @Test
    void eventSkuBarcodeGenderAndLowStockHelpersWork() {
        Product menShirt = new Product();
        menShirt.setId(42L);
        menShirt.setEventType("Menswear");
        menShirt.setMaxCapacity(10);
        menShirt.setBookedSeats(7);
        assertEquals("LNV-0042", menShirt.getSku());
        assertEquals("890100000042", menShirt.getBarcode());
        assertEquals("MEN", menShirt.getGender());
        assertTrue(menShirt.isLowStock(), "3 available units <= default threshold 5 must trigger low-stock alert");

        Product dress = new Product();
        dress.setId(7L);
        dress.setEventType("Dresses");
        dress.setMaxCapacity(20);
        dress.setBookedSeats(2);
        assertEquals("WOMEN", dress.getGender());
        assertFalse(dress.isLowStock());
    }

    @Test
    void inventoryAuditServicePreventsOversellingAndLogsAuditTrail() {
        var eventRepo = mock(com.lunva.repository.ProductRepository.class);
        var variantRepo = mock(com.lunva.repository.GarmentVariantRepository.class);
        var auditRepo = mock(com.lunva.repository.StockAuditLogRepository.class);

        Product item = new Product();
        item.setId(10L);
        item.setEventName("Silk Midi Dress");
        item.setMaxCapacity(5);
        item.setBookedSeats(4); // 1 remaining

        when(eventRepo.reserveStock(10L, 1)).thenReturn(1);
        when(eventRepo.reserveStock(10L, 2)).thenReturn(0); // atomic oversell rejection
        when(auditRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var invService = new com.lunva.service.InventoryAuditService();
        ReflectionTestUtils.setField(invService, "eventRepository", eventRepo);
        ReflectionTestUtils.setField(invService, "garmentVariantRepository", variantRepo);
        ReflectionTestUtils.setField(invService, "stockAuditLogRepository", auditRepo);

        assertDoesNotThrow(() -> invService.deductStock(item, null, 1, "POS_SALE", "POS", "POS-TEST1", "cashier@lunva.lk", "In-store sale"));
        verify(auditRepo, times(1)).save(any());

        assertThrows(IllegalArgumentException.class,
                () -> invService.deductStock(item, null, 2, "POS_SALE", "POS", "POS-TEST2", "cashier@lunva.lk", "Oversell attempt"));
    }

    @Test
    void posServiceEnforcesManagerAuthorizationForCashierActions() {
        var userRepo = mock(com.lunva.repository.UserRepository.class);
        var encoder = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();

        User admin = new User("LUNVA", "Admin", "admin@lunva.lk", encoder.encode("test-admin-fixture-pw"));
        admin.setRole("ROLE_ADMIN");
        admin.setIsActive(true);

        User cashier = new User("Nethmi", "Silva", "cashier@lunva.lk", encoder.encode("test-cashier-fixture-pw"));
        cashier.setRole("ROLE_CASHIER");
        cashier.setIsActive(true);

        when(userRepo.findByEmailAndIsActive("admin@lunva.lk", true)).thenReturn(Optional.of(admin));
        when(userRepo.findByEmailAndIsActive("cashier@lunva.lk", true)).thenReturn(Optional.of(cashier));

        var posService = new com.lunva.service.PosService();
        ReflectionTestUtils.setField(posService, "userRepository", userRepo);
        ReflectionTestUtils.setField(posService, "passwordEncoder", encoder);

        assertEquals(admin, posService.verifyManagerAuthorization(admin, null, null), "Admin can self-authorize");
        assertThrows(IllegalArgumentException.class,
                () -> posService.verifyManagerAuthorization(cashier, null, null), "Cashier cannot self-authorize refunds/overrides");
        assertThrows(IllegalArgumentException.class,
                () -> posService.verifyManagerAuthorization(cashier, "cashier@lunva.lk", "test-cashier-fixture-pw"), "Non-admin cannot authorize");
        assertThrows(IllegalArgumentException.class,
                () -> posService.verifyManagerAuthorization(cashier, "admin@lunva.lk", "WrongPass"), "Wrong admin password rejected");
        assertEquals(admin, posService.verifyManagerAuthorization(cashier, "admin@lunva.lk", "test-admin-fixture-pw"), "Valid admin credentials authorize cleanly");
    }

    @Test
    void productImageServiceBlocksCrossProductSha256HashDuplicates() {
        var piRepo = mock(com.lunva.repository.ProductImageRepository.class);
        var eventRepo = mock(com.lunva.repository.ProductRepository.class);
        var variantRepo = mock(com.lunva.repository.GarmentVariantRepository.class);

        String hashA = com.lunva.service.ProductImageService.computeSha256Hex("unique-garment-photo-bytes".getBytes());
        String hashSame = com.lunva.service.ProductImageService.computeSha256Hex("unique-garment-photo-bytes".getBytes());
        String hashDifferent = com.lunva.service.ProductImageService.computeSha256Hex("another-garment-photo".getBytes());

        assertNotNull(hashA);
        assertEquals(64, hashA.length());
        assertEquals(hashA, hashSame);
        assertNotEquals(hashA, hashDifferent);

        Product owner = new Product();
        owner.setId(7L);
        owner.setEventName("Obsidian Silk Midi Dress");
        com.lunva.entity.ProductImage existing = new com.lunva.entity.ProductImage();
        existing.setEvent(owner);
        existing.setFileHash(hashA);

        when(piRepo.findCrossProductHashDuplicates(hashA, 14L)).thenReturn(java.util.List.of(existing));
        when(piRepo.findCrossProductHashDuplicates(hashA, 7L)).thenReturn(java.util.List.of());

        var imgService = new com.lunva.service.ProductImageService();
        ReflectionTestUtils.setField(imgService, "productImageRepository", piRepo);
        ReflectionTestUtils.setField(imgService, "eventRepository", eventRepo);
        ReflectionTestUtils.setField(imgService, "variantRepository", variantRepo);

        assertDoesNotThrow(() -> imgService.assertNoCrossProductHashDuplicate(7L, hashA),
                "Same product may hold multiple angles without cross-product hash rejection");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> imgService.assertNoCrossProductHashDuplicate(14L, hashA),
                "Identical image bytes uploaded to a different product must be rejected by SHA-256 guard");
        assertTrue(ex.getMessage().contains("SHA-256"));
    }

    @Test
    void imageRequiredProductsAreAutoUnpublishedAndNonPurchasable() {
        var piRepo = mock(com.lunva.repository.ProductImageRepository.class);
        var eventRepo = mock(com.lunva.repository.ProductRepository.class);
        var variantRepo = mock(com.lunva.repository.GarmentVariantRepository.class);

        Product product = new Product();
        product.setId(15L);
        product.setEventName("Wide-Leg Relaxed Ecru Jeans");
        product.setEventType("Denim & Jeans");
        product.setMaxCapacity(12);
        product.setBookedSeats(0);
        product.setPublicationStatus("PUBLISHED");
        product.setImageStatus("VERIFIED");
        product.setImageUrl("https://example.com/wrong-blue-jeans.jpg");

        when(eventRepo.findById(15L)).thenReturn(Optional.of(product));
        when(variantRepo.findByEventIdOrderByIdAsc(15L)).thenReturn(java.util.List.of());
        when(eventRepo.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        var imgService = new com.lunva.service.ProductImageService();
        ReflectionTestUtils.setField(imgService, "productImageRepository", piRepo);
        ReflectionTestUtils.setField(imgService, "eventRepository", eventRepo);
        ReflectionTestUtils.setField(imgService, "variantRepository", variantRepo);

        Product updated = imgService.markProductNeedsImage(15L, "Mismatch: awaiting wide-leg ecru jeans photo.");
        assertEquals("IMAGE_REQUIRED", updated.getImageStatus());
        assertEquals("DRAFT", updated.getPublicationStatus(), "Image Required products must automatically move to unpublished DRAFT");
        assertTrue(updated.isNeedsImage());
        assertFalse(updated.isPurchasable());
        assertEquals("/images/lunva-image-required.svg", updated.getDisplayImageUrl());
        verify(piRepo, times(1)).deleteByEventId(15L);
    }

    @Test
    void payHereCheckoutHashAndNotificationSignatureVerificationWorks() {
        var payHere = new com.lunva.service.PayHereService();
        ReflectionTestUtils.setField(payHere, "merchantId", "1221149");
        ReflectionTestUtils.setField(payHere, "merchantSecret", "lunva-secret-key-2026");
        ReflectionTestUtils.setField(payHere, "envMode", "SANDBOX");
        ReflectionTestUtils.setField(payHere, "envPublicBaseUrl", "https://lunva.lk");

        assertTrue(payHere.hasCredentials());
        assertTrue(payHere.isEnabledAndConfigured());
        assertTrue(payHere.isSandbox());
        assertEquals("https://sandbox.payhere.lk/pay/checkout", payHere.getCheckoutEndpoint());
        assertEquals("12****49", payHere.getMaskedMerchantId());

        String expectedHash = com.lunva.service.PayHereService.md5Upper(
                "1221149" + "LNV-TEST001" + "24500.00" + "LKR"
                        + com.lunva.service.PayHereService.md5Upper("lunva-secret-key-2026"));
        assertEquals(expectedHash, payHere.generateCheckoutHash("LNV-TEST001", 24500.0, "LKR"));

        String validIpnSig = com.lunva.service.PayHereService.md5Upper(
                "1221149" + "LNV-TEST001" + "24500.00" + "LKR" + "2"
                        + com.lunva.service.PayHereService.md5Upper("lunva-secret-key-2026"));
        assertTrue(payHere.verifyNotificationSignature("1221149", "LNV-TEST001", "24500.00", "LKR", "2", validIpnSig));
        assertFalse(payHere.verifyNotificationSignature("9999999", "LNV-TEST001", "24500.00", "LKR", "2", validIpnSig), "Wrong merchant ID must fail");
        assertFalse(payHere.verifyNotificationSignature("1221149", "LNV-TEST001", "1.00", "LKR", "2", validIpnSig), "Tampered amount must fail");
        assertFalse(payHere.verifyNotificationSignature("1221149", "LNV-TEST001", "24500.00", "LKR", "2", "DEADBEEF"), "Forged md5sig must fail");

        Order b = new Order();
        b.setBookingName("Amaya Perera");
        b.setCustomerEmail("amaya@lunva.lk");
        b.setCustomerPhone("+94771234567");
        b.setShippingAddress("42 Horton Place");
        b.setCity("Colombo 07");
        var payload = payHere.buildCheckoutFormPayload(b, "LNV-TEST001", 24500.0, "Silk Evening Gown");
        assertEquals("1221149", payload.get("merchant_id"));
        assertEquals("24500.00", payload.get("amount"));
        assertEquals("LKR", payload.get("currency"));
        assertEquals(expectedHash, payload.get("hash"));
        assertFalse(payload.containsKey("merchant_secret"), "Merchant secret must NEVER be included in browser checkout payload");
        assertFalse(payload.values().stream().anyMatch(v -> v != null && v.contains("lunva-secret-key-2026")));
    }

    @Test
    void paymentServicePayHereIpnHandlesPaidDuplicateFailedAndTampering() {
        var payRepo = mock(com.lunva.repository.PaymentRepository.class);
        var bookRepo = mock(com.lunva.repository.OrderRepository.class);
        var txRepo = mock(com.lunva.repository.PaymentTransactionRepository.class);
        var invAudit = mock(com.lunva.service.InventoryAuditService.class);

        var payHere = new com.lunva.service.PayHereService();
        ReflectionTestUtils.setField(payHere, "merchantId", "1221149");
        ReflectionTestUtils.setField(payHere, "merchantSecret", "lunva-secret-key-2026");

        var paymentService = new com.lunva.service.PaymentService();
        ReflectionTestUtils.setField(paymentService, "paymentRepository", payRepo);
        ReflectionTestUtils.setField(paymentService, "bookingRepository", bookRepo);
        ReflectionTestUtils.setField(paymentService, "transactionRepository", txRepo);
        ReflectionTestUtils.setField(paymentService, "payHereService", payHere);
        ReflectionTestUtils.setField(paymentService, "inventoryAuditService", invAudit);

        Product ev = new Product();
        ev.setId(5L);
        ev.setEventName("Obsidian Silk Dress");

        Order booking = new Order();
        booking.setId(101L);
        booking.setTrackingNumber("LNV-PH101");
        booking.setEvent(ev);
        booking.setNumberOfSeats(2);
        booking.setStatus("PENDING");
        booking.setPaymentStatus("PENDING");
        booking.setDeliveryStatus("Pending");

        Payment payment = new Payment();
        payment.setId(501L);
        payment.setBooking(booking);
        payment.setAmount(18500.0);
        payment.setPaymentStatus("PENDING");
        payment.setPaymentMethod("PAYHERE_CARD");
        payment.setProvider("PAYHERE");

        when(payRepo.findByOrderReferenceWithBooking("LNV-PH101")).thenReturn(java.util.List.of(payment));
        when(bookRepo.findByTrackingNumberWithEvent("LNV-PH101")).thenReturn(java.util.List.of(booking));
        when(payRepo.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookRepo.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(txRepo.save(any(com.lunva.entity.PaymentTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        String secretHash = com.lunva.service.PayHereService.md5Upper("lunva-secret-key-2026");

        // 1. Forged signature rejected
        var forgedRes = paymentService.processPayHereNotification(java.util.Map.of(
                "merchant_id", "1221149", "order_id", "LNV-PH101", "payment_id", "PH-999",
                "payhere_amount", "18500.00", "payhere_currency", "LKR", "status_code", "2", "md5sig", "BADSIG"));
        assertEquals(false, forgedRes.get("accepted"));
        assertEquals("PENDING", payment.getPaymentStatus());

        // 2. Amount tampering rejected (even if signed for 1.00)
        String tamperedSig = com.lunva.service.PayHereService.md5Upper("1221149LNV-PH1011.00LKR2" + secretHash);
        var tamperRes = paymentService.processPayHereNotification(java.util.Map.of(
                "merchant_id", "1221149", "order_id", "LNV-PH101", "payment_id", "PH-999",
                "payhere_amount", "1.00", "payhere_currency", "LKR", "status_code", "2", "md5sig", tamperedSig));
        assertEquals(false, tamperRes.get("accepted"));
        assertEquals("PENDING", payment.getPaymentStatus());

        // 3. Valid PAID IPN succeeds
        String paidSig = com.lunva.service.PayHereService.md5Upper("1221149LNV-PH10118500.00LKR2" + secretHash);
        var paidRes = paymentService.processPayHereNotification(java.util.Map.of(
                "merchant_id", "1221149", "order_id", "LNV-PH101", "payment_id", "PH-778899",
                "payhere_amount", "18500.00", "payhere_currency", "LKR", "status_code", "2", "md5sig", paidSig));
        assertEquals(true, paidRes.get("accepted"));
        assertEquals("PAID", payment.getPaymentStatus());
        assertEquals("PAID", booking.getPaymentStatus());
        assertEquals("PH-778899", payment.getGatewayPaymentId());

        // 4. Duplicate PAID callback is idempotently ignored
        var dupRes = paymentService.processPayHereNotification(java.util.Map.of(
                "merchant_id", "1221149", "order_id", "LNV-PH101", "payment_id", "PH-778899",
                "payhere_amount", "18500.00", "payhere_currency", "LKR", "status_code", "2", "md5sig", paidSig));
        assertEquals(true, dupRes.get("accepted"));
        assertEquals(true, dupRes.get("duplicate"));

        // 5. Failed IPN on a fresh PENDING payment marks FAILED and restores stock atomically
        payment.setPaymentStatus("PENDING");
        booking.setPaymentStatus("PENDING");
        String failSig = com.lunva.service.PayHereService.md5Upper("1221149LNV-PH10118500.00LKR-2" + secretHash);
        var failRes = paymentService.processPayHereNotification(java.util.Map.of(
                "merchant_id", "1221149", "order_id", "LNV-PH101", "payment_id", "PH-FAIL1",
                "payhere_amount", "18500.00", "payhere_currency", "LKR", "status_code", "-2",
                "status_message", "Insufficient funds", "md5sig", failSig));
        assertEquals(true, failRes.get("accepted"));
        assertEquals("FAILED", payment.getPaymentStatus());
        assertEquals("FAILED", booking.getPaymentStatus());
        verify(invAudit, times(1)).restoreStock(eq(ev), isNull(), eq(2), eq("PAYMENT_FAILED"), eq("ONLINE"), eq("LNV-PH101"), eq("PAYHERE_IPN"), anyString());
    }

    @Test
    void paymentStatusCanonicalNormalizationAndPosTerminalGuardsWork() {
        assertEquals(com.lunva.entity.PaymentStatus.PENDING, com.lunva.entity.PaymentStatus.normalize("PENDING_COD"));
        assertEquals(com.lunva.entity.PaymentStatus.PENDING_VERIFICATION, com.lunva.entity.PaymentStatus.normalize("PENDING_BANK_VERIFICATION"));
        assertEquals(com.lunva.entity.PaymentStatus.PAID, com.lunva.entity.PaymentStatus.normalize("VERIFIED_PAID"));
        assertEquals(com.lunva.entity.PaymentStatus.FAILED, com.lunva.entity.PaymentStatus.normalize("REJECTED"));
        assertEquals(com.lunva.entity.PaymentStatus.CANCELLED, com.lunva.entity.PaymentStatus.normalize("CANCELLED"));
        assertEquals(com.lunva.entity.PaymentStatus.REFUNDED, com.lunva.entity.PaymentStatus.normalize("REFUNDED"));

        // Verify POS external card terminal blocks raw PANs and duplicate terminal references
        var eventRepo = mock(com.lunva.repository.ProductRepository.class);
        var variantRepo = mock(com.lunva.repository.GarmentVariantRepository.class);
        var bookingRepo = mock(com.lunva.repository.OrderRepository.class);
        var payRepo = mock(com.lunva.repository.PaymentRepository.class);
        var shiftRepo = mock(com.lunva.repository.CashierShiftRepository.class);
        var deliveryService = mock(com.lunva.service.DeliveryService.class);
        var invAudit = mock(com.lunva.service.InventoryAuditService.class);

        var posService = new com.lunva.service.PosService();
        ReflectionTestUtils.setField(posService, "eventRepository", eventRepo);
        ReflectionTestUtils.setField(posService, "garmentVariantRepository", variantRepo);
        ReflectionTestUtils.setField(posService, "bookingRepository", bookingRepo);
        ReflectionTestUtils.setField(posService, "paymentRepository", payRepo);
        ReflectionTestUtils.setField(posService, "shiftRepository", shiftRepo);
        ReflectionTestUtils.setField(posService, "deliveryService", deliveryService);
        ReflectionTestUtils.setField(posService, "inventoryAuditService", invAudit);

        User cashier = new User("Nethmi", "Silva", "cashier@lunva.lk", "pw");
        cashier.setId(2L);
        cashier.setRole("ROLE_CASHIER");

        var shift = new com.lunva.entity.CashierShift();
        shift.setId(10L);
        shift.setCashierId(2L);
        shift.setStatus("OPEN");
        shift.setOpeningCash(10000.0);
        shift.setCashSalesAmount(0.0);
        shift.setCardSalesAmount(0.0);
        shift.setTotalSalesAmount(0.0);
        shift.setRefundsAmount(0.0);
        shift.setTransactionCount(0);

        Product garment = new Product();
        garment.setId(5L);
        garment.setEventName("Structured Blazer");
        garment.setPrice(19500.0);
        garment.setMaxCapacity(10);
        garment.setBookedSeats(0);
        garment.setPublicationStatus("PUBLISHED");

        var settings = new com.lunva.entity.DeliverySetting();
        settings.setPosCardTerminalEnabled(true);
        settings.setTaxRatePercent(0.0);

        when(shiftRepo.findFirstByCashierIdAndStatusOrderByOpenedAtDesc(2L, "OPEN")).thenReturn(Optional.of(shift));
        when(eventRepo.findById(5L)).thenReturn(Optional.of(garment));
        when(deliveryService.getSettings()).thenReturn(settings);
        when(payRepo.existsByExternalReferenceIgnoreCaseAndProviderIgnoreCase("EDC-DUP001", "POS_TERMINAL")).thenReturn(true);
        when(payRepo.existsByExternalReferenceIgnoreCaseAndProviderIgnoreCase("EDC-OK9921", "POS_TERMINAL")).thenReturn(false);
        when(bookingRepo.save(any(Order.class))).thenAnswer(inv -> { Order b = inv.getArgument(0); b.setId(901L); return b; });
        when(payRepo.save(any(Payment.class))).thenAnswer(inv -> { Payment p = inv.getArgument(0); p.setId(902L); return p; });
        when(shiftRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var items = java.util.List.<java.util.Map<String, Object>>of(java.util.Map.of("productId", 5L, "quantity", 1, "size", "M", "color", "Noir"));

        // Raw 16-digit PAN rejected
        var panPayload = new java.util.HashMap<String, Object>();
        panPayload.put("paymentMethod", "TERMINAL");
        panPayload.put("terminalReference", "4111111111111111");
        panPayload.put("items", items);
        assertThrows(IllegalArgumentException.class, () -> posService.completePosSale(cashier, panPayload));

        // Duplicate EDC reference rejected
        var dupPayload = new java.util.HashMap<String, Object>();
        dupPayload.put("paymentMethod", "TERMINAL");
        dupPayload.put("terminalReference", "EDC-DUP001");
        dupPayload.put("items", items);
        assertThrows(IllegalArgumentException.class, () -> posService.completePosSale(cashier, dupPayload));

        // Valid unique EDC reference succeeds cleanly
        var okPayload = new java.util.HashMap<String, Object>();
        okPayload.put("clientRequestId", "POS-EDC-TEST-1");
        okPayload.put("paymentMethod", "TERMINAL");
        okPayload.put("terminalReference", "EDC-OK9921");
        okPayload.put("cardNetwork", "VISA");
        okPayload.put("cardLast4", "4242");
        okPayload.put("items", items);
        var receipt = posService.completePosSale(cashier, okPayload);
        assertEquals(true, receipt.get("success"));
        assertEquals("POS_CARD_TERMINAL", receipt.get("paymentMethod"));
        assertEquals("PAID", receipt.get("paymentStatus"));
        assertEquals("EDC-OK9921", receipt.get("terminalReference"));
        assertEquals(19500.0, shift.getCardSalesAmount());
    }

    @Test
    void savedPaymentMethodTokenizationConsentAndRevocationWork() {
        var cardRepo = mock(com.lunva.repository.SavedPaymentMethodRepository.class);
        var payHere = new com.lunva.service.PayHereService();
        ReflectionTestUtils.setField(payHere, "merchantId", "1221149");
        ReflectionTestUtils.setField(payHere, "merchantSecret", "lunva-secret-key-2026");
        ReflectionTestUtils.setField(payHere, "envMode", "SANDBOX");
        ReflectionTestUtils.setField(payHere, "envPublicBaseUrl", "https://lunva.lk");
        ReflectionTestUtils.setField(payHere, "tokenizationEnabled", false);

        var cardService = new com.lunva.service.SavedPaymentMethodService();
        ReflectionTestUtils.setField(cardService, "savedCardRepository", cardRepo);
        ReflectionTestUtils.setField(cardService, "payHereService", payHere);

        User customer = new User("Amaya", "Perera", "amaya@lunva.lk", "pw");
        customer.setId(42L);

        // 1. Missing explicit consent rejected
        assertThrows(IllegalArgumentException.class,
                () -> cardService.initiatePayHereAddCard(customer, false, "127.0.0.1"));

        // 2. Disabled tokenization rejected honestly
        assertThrows(IllegalStateException.class,
                () -> cardService.initiatePayHereAddCard(customer, true, "127.0.0.1"));

        // 3. Enabled tokenization creates PayHere Preapproval payload without exposing secret
        ReflectionTestUtils.setField(payHere, "tokenizationEnabled", true);
        when(cardRepo.save(any(com.lunva.entity.SavedPaymentMethod.class))).thenAnswer(inv -> {
            com.lunva.entity.SavedPaymentMethod m = inv.getArgument(0);
            if (m.getId() == null) m.setId(77L);
            return m;
        });

        var init = cardService.initiatePayHereAddCard(customer, true, "127.0.0.1");
        assertEquals(true, init.get("success"));
        assertEquals("https://sandbox.payhere.lk/pay/preapprove", init.get("preapproveUrl"));
        String ref = (String) init.get("preapprovalRef");
        assertNotNull(ref);

        // 4. Verified PayHere Preapproval IPN saves ONLY last-4 & token (never full PAN)
        com.lunva.entity.SavedPaymentMethod pending = new com.lunva.entity.SavedPaymentMethod();
        pending.setId(77L);
        pending.setUser(customer);
        pending.setPreapprovalOrderRef(ref);
        pending.setStatus("PENDING");
        when(cardRepo.findByPreapprovalOrderRef(ref)).thenReturn(Optional.of(pending));
        when(cardRepo.findByUserIdAndStatusOrderByIsDefaultDescCreatedAtDesc(42L, "ACTIVE")).thenReturn(java.util.List.of());

        String secretHash = com.lunva.service.PayHereService.md5Upper("lunva-secret-key-2026");
        String validSig = com.lunva.service.PayHereService.md5Upper("1221149" + ref + "0.00" + "LKR" + "2" + secretHash);

        var notifyRes = cardService.handlePayHerePreapprovalNotify(java.util.Map.ofEntries(
                java.util.Map.entry("merchant_id", "1221149"),
                java.util.Map.entry("order_id", ref),
                java.util.Map.entry("payhere_amount", "0.00"),
                java.util.Map.entry("payhere_currency", "LKR"),
                java.util.Map.entry("status_code", "2"),
                java.util.Map.entry("md5sig", validSig),
                java.util.Map.entry("customer_token", "tok_payhere_live_xyz"),
                java.util.Map.entry("method", "VISA"),
                java.util.Map.entry("card_no", "************4242"),
                java.util.Map.entry("card_expiry", "12/28"),
                java.util.Map.entry("card_holder_name", "AMAYA PERERA")
        ));
        assertEquals(true, notifyRes.get("accepted"));
        assertEquals(true, notifyRes.get("saved"));
        assertEquals("ACTIVE", pending.getStatus());
        assertEquals("VISA", pending.getCardBrand());
        assertEquals("4242", pending.getCardLast4());
        assertEquals("\u2022\u2022\u2022\u2022 \u2022\u2022\u2022\u2022 \u2022\u2022\u2022\u2022 4242", pending.getMaskedNumber());
        assertTrue(pending.getIsDefault());

        // Safe DTO must NEVER expose providerToken
        var dto = cardService.toSafeDto(pending);
        assertFalse(dto.containsKey("providerToken"));
        assertEquals("\u2022\u2022\u2022\u2022 \u2022\u2022\u2022\u2022 \u2022\u2022\u2022\u2022 4242", dto.get("maskedNumber"));

        // 5. Removing card revokes token & enforces owner check
        when(cardRepo.findByIdAndUserId(77L, 42L)).thenReturn(Optional.of(pending));
        when(cardRepo.findByIdAndUserId(77L, 999L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> cardService.removeCard(999L, 77L), "Non-owner must be blocked");
        cardService.removeCard(42L, 77L);
        assertEquals("REVOKED", pending.getStatus());
        assertNull(pending.getProviderToken(), "Provider token must be cleared on revocation");
    }

    @Test
    void paymentNormalizesLegacyPublicReceiptUrlToProtectedEndpoint() {
        Payment p = new Payment();
        p.setReceiptFileUrl("/uploads/receipts/slip-12345.png");
        assertEquals("/api/payments/receipts/slip-12345.png", p.getReceiptFileUrl());
    }

    @Test
    void menswearSubcategoriesInferMenGenderCorrectly() {
        Category mensShirts = new Category("Shirts", "mens-shirts", "Men's Shirts", "", 1, true, "Menswear");
        assertEquals("MEN", mensShirts.getGender());

        Category mensTees = new Category("T-Shirts", "mens-t-shirts", "Men's Tees", "", 2, true, "Menswear");
        assertEquals("MEN", mensTees.getGender());

        Category womenDress = new Category("Midi Dresses", "midi-dresses", "Midi Dresses", "", 3, true, "Dresses");
        assertEquals("WOMEN", womenDress.getGender());
    }

    @Test
    void sitemapIncludesPublishedProductsAndExcludesDrafts() {
        var eventService = mock(com.lunva.service.ProductService.class);
        var payHere = new com.lunva.service.PayHereService();
        ReflectionTestUtils.setField(payHere, "envPublicBaseUrl", "https://lunva.lk");

        Product published = new Product();
        published.setId(4L);
        published.setPublicationStatus("PUBLISHED");
        published.setImageStatus("VERIFIED");
        published.setImageUrl("https://images.unsplash.com/photo-1595777457583-95e059d581b8");

        Product draft = new Product();
        draft.setId(99L);
        draft.setPublicationStatus("DRAFT");
        draft.setImageStatus("VERIFIED");
        draft.setImageUrl("https://images.unsplash.com/photo-123");

        when(eventService.getAllEvents()).thenReturn(java.util.List.of(published, draft));

        var seo = new com.lunva.controller.SeoController();
        ReflectionTestUtils.setField(seo, "eventService", eventService);
        ReflectionTestUtils.setField(seo, "payHereService", payHere);

        String xml = seo.sitemapXml().getBody();
        assertNotNull(xml);
        assertTrue(xml.contains("https://lunva.lk/events/4"));
        assertFalse(xml.contains("https://lunva.lk/events/99"), "Draft products must never be indexed in sitemap.xml");
        assertTrue(xml.contains("https://lunva.lk/events?gender=MEN"));
        assertTrue(xml.contains("https://lunva.lk/events?gender=WOMEN"));
    }

    @Test
    void refactoredProductOrderAliasesAndInputSanitizerWork() {
        Product p = new Product();
        p.setEventName("Mulberry Silk Gown");
        p.setEventType("Dresses");
        p.setMaxCapacity(12);
        p.setBookedSeats(4);
        assertEquals("Mulberry Silk Gown", p.getProductName());
        assertEquals("Dresses", p.getCategory());
        assertEquals(8, p.getAvailableStock());

        Order order = new Order();
        order.setProduct(p);
        assertSame(p, order.getProduct());
        assertSame(p, order.getEvent());

        assertTrue(com.lunva.validation.InputSanitizer.isValidEmail("client@lunva.lk"));
        assertFalse(com.lunva.validation.InputSanitizer.isValidEmail("not-an-email"));
        assertTrue(com.lunva.validation.InputSanitizer.isSafeFilename("slip-12345.pdf"));
        assertFalse(com.lunva.validation.InputSanitizer.isSafeFilename("../secret.env"));
        assertTrue(com.lunva.validation.InputSanitizer.looksLikeRawCardPan("4111-1111-1111-1111"));
        assertFalse(com.lunva.validation.InputSanitizer.looksLikeRawCardPan("EDC-482910"));
    }

    @Test
    void staffPasswordPolicyRejectsWeakAndUnsafePasswords() {
        String email = "admin@lunva.lk";
        assertDoesNotThrow(() -> com.lunva.config.StaffPasswordRotationRunner.validateStrength("Kq7!vR2#xLp9Zt", email));
        for (String bad : new String[] {
                "short1!A", "alllowercase-and-long1!", "NoSymbolsHere12345", "NoDigits-Anywhere!!",
                "has space Kq7!vR2#xLp", "Quote'Kq7!vR2#xLp9", "Contains-lunva-Kq7!vR2#9",
                "Admin-Kq7!vR2#xLp9Zt", "A1!" + "a".repeat(80) }) {
            assertThrows(IllegalArgumentException.class,
                    () -> com.lunva.config.StaffPasswordRotationRunner.validateStrength(bad, email),
                    "Weak or unsafe password must be rejected");
        }
    }

    @Test
    void staffPasswordRotationHashesWithBcryptAndNeverStoresPlaintext() {
        var encoder = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();
        String oldAdmin = "Old-Admin-Fixture#1";
        String oldCashier = "Old-Cashier-Fixture#2";
        String newAdmin = "Kq7!vR2#xLp9Zt";
        String newCashier = "Wm4@bN8^eHs6Yc";

        var repo = mock(com.lunva.repository.UserRepository.class);
        User admin = new User("LUNVA", "Executive", "admin@lunva.lk", encoder.encode(oldAdmin));
        User cashier = new User("Nethmi", "Silva", "cashier@lunva.lk", encoder.encode(oldCashier));
        when(repo.findByEmail("admin@lunva.lk")).thenReturn(Optional.of(admin));
        when(repo.findByEmail("cashier@lunva.lk")).thenReturn(Optional.of(cashier));

        var runner = new com.lunva.config.StaffPasswordRotationRunner(repo, encoder, null, newAdmin, newCashier);
        assertEquals(0, runner.rotateAll());
        verify(repo, times(2)).save(any(User.class));
        assertTrue(admin.getPassword().startsWith("$2"), "Admin password must be stored as a BCrypt hash");
        assertTrue(cashier.getPassword().startsWith("$2"), "Cashier password must be stored as a BCrypt hash");
        assertNotEquals(newAdmin, admin.getPassword());
        assertNotEquals(newCashier, cashier.getPassword());
        assertTrue(encoder.matches(newAdmin, admin.getPassword()));
        assertTrue(encoder.matches(newCashier, cashier.getPassword()));
        assertFalse(encoder.matches(oldAdmin, admin.getPassword()), "Old admin password must stop working");
        assertFalse(encoder.matches(oldCashier, cashier.getPassword()), "Old cashier password must stop working");

        // Weak password: nothing is saved for either account (atomic)
        var repo2 = mock(com.lunva.repository.UserRepository.class);
        User admin2 = new User("LUNVA", "Executive", "admin@lunva.lk", encoder.encode(oldAdmin));
        User cashier2 = new User("Nethmi", "Silva", "cashier@lunva.lk", encoder.encode(oldCashier));
        when(repo2.findByEmail("admin@lunva.lk")).thenReturn(Optional.of(admin2));
        when(repo2.findByEmail("cashier@lunva.lk")).thenReturn(Optional.of(cashier2));
        assertEquals(2, new com.lunva.config.StaffPasswordRotationRunner(repo2, encoder, null, "weak", newCashier).rotateAll());
        verify(repo2, never()).save(any(User.class));
        assertTrue(encoder.matches(oldAdmin, admin2.getPassword()));

        // Re-using the current password is rejected
        var repo3 = mock(com.lunva.repository.UserRepository.class);
        User admin3 = new User("LUNVA", "Executive", "admin@lunva.lk", encoder.encode(newAdmin));
        User cashier3 = new User("Nethmi", "Silva", "cashier@lunva.lk", encoder.encode(oldCashier));
        when(repo3.findByEmail("admin@lunva.lk")).thenReturn(Optional.of(admin3));
        when(repo3.findByEmail("cashier@lunva.lk")).thenReturn(Optional.of(cashier3));
        assertEquals(2, new com.lunva.config.StaffPasswordRotationRunner(repo3, encoder, null, newAdmin, newCashier).rotateAll());
        verify(repo3, never()).save(any(User.class));
    }
}
