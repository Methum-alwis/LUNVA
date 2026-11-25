package com.lunva.service;

import com.lunva.entity.*;
import com.lunva.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PosService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String ALPHANUM = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Map<String, Map<String, Object>> RECENT_POS_SALES = new ConcurrentHashMap<>();

    @Autowired
    private ProductRepository eventRepository;

    @Autowired
    private GarmentVariantRepository garmentVariantRepository;

    @Autowired
    private OrderRepository bookingRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private CashierShiftRepository shiftRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CouponService couponService;

    @Autowired
    private DeliveryService deliveryService;

    @Autowired
    private InventoryAuditService inventoryAuditService;

    @Autowired
    private PaymentGatewayVerifier gatewayVerifier;

    @Autowired(required = false)
    private PaymentService paymentService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static String randomCode(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(ALPHANUM.charAt(SECURE_RANDOM.nextInt(ALPHANUM.length())));
        }
        return sb.toString();
    }

    /**
     * Verifies Admin / Manager credentials server-side for POS refunds or special discounts above cashier limit.
     */
    public User verifyManagerAuthorization(User currentUser, String managerEmail, String managerPassword) {
        if (currentUser != null && isAdminRole(currentUser.getRole())) {
            return currentUser;
        }
        if (managerEmail == null || managerEmail.trim().isEmpty()
                || managerPassword == null || managerPassword.isEmpty()) {
            throw new IllegalArgumentException("Manager authorization required. Please enter an active Admin email and password.");
        }
        Optional<User> mgrOpt = userRepository.findByEmailAndIsActive(managerEmail.trim().toLowerCase(), true);
        if (mgrOpt.isEmpty() || !isAdminRole(mgrOpt.get().getRole())
                || !passwordEncoder.matches(managerPassword, mgrOpt.get().getPassword())) {
            throw new IllegalArgumentException("Invalid manager authorization credentials. Only an active ADMIN can approve this action.");
        }
        return mgrOpt.get();
    }

    public static boolean isAdminRole(String role) {
        return "ROLE_ADMIN".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role);
    }

    public static boolean isCashierRole(String role) {
        return "ROLE_CASHIER".equalsIgnoreCase(role) || "CASHIER".equalsIgnoreCase(role);
    }

    public Optional<CashierShift> getActiveShift(Long cashierId) {
        if (cashierId == null) return Optional.empty();
        return shiftRepository.findFirstByCashierIdAndStatusOrderByOpenedAtDesc(cashierId, "OPEN");
    }

    @Transactional
    public CashierShift openShift(User cashier, Double openingCash, String registerName, String notes) {
        if (cashier == null || cashier.getId() == null) {
            throw new IllegalArgumentException("Authenticated staff session required to open a shift.");
        }
        Optional<CashierShift> existing = getActiveShift(cashier.getId());
        if (existing.isPresent()) {
            return existing.get();
        }
        double floatCash = openingCash != null && openingCash >= 0 ? openingCash : 0.0;
        CashierShift shift = new CashierShift();
        shift.setCashierId(cashier.getId());
        shift.setCashierName(cashier.getFullName());
        shift.setCashierEmail(cashier.getEmail());
        shift.setRegisterName(registerName != null && !registerName.trim().isEmpty() ? registerName.trim() : "LUNVA Main POS Terminal 01");
        shift.setOpeningCash(floatCash);
        shift.setExpectedCash(floatCash);
        shift.setTotalSalesAmount(0.0);
        shift.setCashSalesAmount(0.0);
        shift.setCardSalesAmount(0.0);
        shift.setRefundsAmount(0.0);
        shift.setTransactionCount(0);
        shift.setStatus("OPEN");
        shift.setOpenedAt(LocalDateTime.now());
        shift.setNotes(notes);
        return shiftRepository.save(shift);
    }

    @Transactional
    public CashierShift closeShift(User cashier, Double countedClosingCash, String notes) {
        if (cashier == null || cashier.getId() == null) {
            throw new IllegalArgumentException("Authenticated staff session required to close a shift.");
        }
        CashierShift shift = getActiveShift(cashier.getId())
                .orElseThrow(() -> new IllegalArgumentException("No open shift found to close."));
        double expected = shift.getOpeningCash() + shift.getCashSalesAmount() - shift.getRefundsAmount();
        double counted = countedClosingCash != null && countedClosingCash >= 0 ? countedClosingCash : expected;
        shift.setExpectedCash(expected);
        shift.setClosingCash(counted);
        shift.setCashVariance(counted - expected);
        shift.setStatus("CLOSED");
        shift.setClosedAt(LocalDateTime.now());
        if (notes != null && !notes.trim().isEmpty()) {
            shift.setNotes(notes.trim());
        }
        return shiftRepository.save(shift);
    }

    /**
     * Fast POS product search by Name, SKU, or Barcode + MEN/WOMEN/ALL & Category filters.
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchPosCatalog(String q, String gender, String category) {
        String term = q != null ? q.trim().toLowerCase() : "";
        String gFilter = gender != null ? gender.trim().toUpperCase() : "ALL";
        String cFilter = category != null ? category.trim() : "ALL";

        List<Product> events = eventRepository.findAll();
        Map<Long, List<GarmentVariant>> variantsByEvent = new HashMap<>();
        for (GarmentVariant v : garmentVariantRepository.findAll()) {
            if (v.getEvent() != null && v.getEvent().getId() != null) {
                variantsByEvent.computeIfAbsent(v.getEvent().getId(), k -> new ArrayList<>()).add(v);
            }
        }

        List<Map<String, Object>> results = new ArrayList<>();
        for (Product e : events) {
            if (e.isDraft() || e.isNeedsImage()) continue; // Only verified published stock with verified imagery can be sold at POS

            String itemGender = e.getGender();
            if (!"ALL".equals(gFilter)) {
                if ("MEN".equals(gFilter) && !"MEN".equals(itemGender) && !"UNISEX".equals(itemGender)) continue;
                if ("WOMEN".equals(gFilter) && !"WOMEN".equals(itemGender) && !"UNISEX".equals(itemGender)) continue;
                if ("UNISEX".equals(gFilter) && !"UNISEX".equals(itemGender)) continue;
            }
            if (!"ALL".equalsIgnoreCase(cFilter) && !cFilter.isEmpty()) {
                if (!com.lunva.controller.ProductController.matchesCategory(e, cFilter)) continue;
            }

            if (!term.isEmpty()) {
                String name = e.getEventName() != null ? e.getEventName().toLowerCase() : "";
                String sku = e.getSku().toLowerCase();
                String barcode = e.getBarcode() != null ? e.getBarcode().toLowerCase() : "";
                String cat = e.getEventType() != null ? e.getEventType().toLowerCase() : "";
                String idStr = String.valueOf(e.getId());
                boolean match = name.contains(term) || sku.contains(term) || barcode.contains(term)
                        || cat.contains(term) || idStr.equals(term);
                if (!match) continue;
            }

            List<GarmentVariant> variants = variantsByEvent.getOrDefault(e.getId(), List.of());
            List<GarmentVariant> verifiedVariants = variants.stream().filter(GarmentVariant::hasMatchingImages).toList();
            List<GarmentVariant> effectiveVariants = verifiedVariants.isEmpty() ? variants : verifiedVariants;
            List<Map<String, Object>> variantDtos = new ArrayList<>();
            for (GarmentVariant v : effectiveVariants) {
                Map<String, Object> vm = new LinkedHashMap<>();
                vm.put("id", v.getId());
                vm.put("colorName", v.getColorName());
                vm.put("colorHex", v.getColorHex());
                vm.put("price", v.getPrice() != null ? v.getPrice() : e.getPrice());
                vm.put("stockUnits", v.getStockUnits() != null ? v.getStockUnits() : e.getAvailableSeats());
                vm.put("imageUrl", v.hasMatchingImages() ? v.getFrontImageUrl() : e.getDisplayImageUrl());
                vm.put("isDefault", v.getIsDefault());
                variantDtos.add(vm);
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", e.getId());
            item.put("name", e.getEventName());
            item.put("sku", e.getSku());
            item.put("barcode", e.getBarcode());
            item.put("category", e.getEventType());
            item.put("gender", itemGender);
            item.put("price", e.getPrice() != null ? e.getPrice() : 0.0);
            item.put("availableStock", e.getAvailableSeats() != null ? e.getAvailableSeats() : 0);
            item.put("lowStockThreshold", e.getLowStockThreshold());
            item.put("isLowStock", e.isLowStock());
            item.put("sizes", e.getSizeList());
            item.put("image", e.getDisplayImageUrl());
            item.put("variants", variantDtos);
            item.put("exactBarcodeMatch", !term.isEmpty() && (term.equalsIgnoreCase(e.getBarcode()) || term.equalsIgnoreCase(e.getSku())));
            results.add(item);
        }

        // Exact SKU/barcode matches first, then in-stock, then alphabetical
        results.sort((a, b) -> {
            boolean ea = Boolean.TRUE.equals(a.get("exactBarcodeMatch"));
            boolean eb = Boolean.TRUE.equals(b.get("exactBarcodeMatch"));
            if (ea != eb) return ea ? -1 : 1;
            int sa = ((Number) a.get("availableStock")).intValue();
            int sb = ((Number) b.get("availableStock")).intValue();
            if ((sa > 0) != (sb > 0)) return sa > 0 ? -1 : 1;
            return String.valueOf(a.get("name")).compareToIgnoreCase(String.valueOf(b.get("name")));
        });
        return results;
    }

    /**
     * Completes an in-store POS checkout with full server-side price, discount, payment, and atomic stock validation.
     */
    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> completePosSale(User cashier, Map<String, Object> payload) {
        if (cashier == null || cashier.getId() == null) {
            throw new IllegalArgumentException("Staff login required.");
        }

        String idempotencyKey = payload.get("clientRequestId") != null ? String.valueOf(payload.get("clientRequestId")).trim() : "";
        if (!idempotencyKey.isEmpty()) {
            if (RECENT_POS_SALES.containsKey(idempotencyKey)) {
                return RECENT_POS_SALES.get(idempotencyKey);
            }
            Optional<Payment> dbDup = paymentRepository.findFirstByIdempotencyKey(idempotencyKey);
            if (dbDup.isPresent()) {
                Payment ep = dbDup.get();
                Order eb = ep.getBooking();
                Map<String, Object> dupRes = new LinkedHashMap<>();
                dupRes.put("success", true);
                dupRes.put("duplicate", true);
                dupRes.put("paymentId", ep.getId());
                dupRes.put("receiptNumber", eb != null ? eb.getTrackingNumber() : ep.getTransactionId());
                dupRes.put("transactionId", ep.getTransactionId());
                dupRes.put("primaryBookingId", eb != null ? eb.getId() : null);
                dupRes.put("grandTotal", ep.getAmount());
                dupRes.put("paymentMethod", ep.getPaymentMethod());
                dupRes.put("paymentStatus", ep.getNormalizedStatus());
                dupRes.put("terminalReference", ep.getExternalReference());
                dupRes.put("message", "Duplicate POS sale prevented safely.");
                return dupRes;
            }
        }

        CashierShift shift = getActiveShift(cashier.getId())
                .orElseThrow(() -> new IllegalArgumentException("Please open your cashier shift before processing sales."));

        List<Map<String, Object>> rawItems = (List<Map<String, Object>>) payload.get("items");
        if (rawItems == null || rawItems.isEmpty()) {
            throw new IllegalArgumentException("Billing cart is empty. Scan or select at least one garment.");
        }
        if (rawItems.size() > 50) {
            throw new IllegalArgumentException("Maximum 50 line items per POS receipt.");
        }

        String paymentMethod = payload.get("paymentMethod") != null
                ? String.valueOf(payload.get("paymentMethod")).trim().toUpperCase()
                : "CASH";
        if ("POS_CARD_TERMINAL".equals(paymentMethod)) {
            paymentMethod = "TERMINAL";
        }
        if (!List.of("CASH", "CARD", "TERMINAL").contains(paymentMethod)) {
            throw new IllegalArgumentException("Unsupported POS payment method: " + paymentMethod);
        }

        String customerName = payload.get("customerName") != null && !String.valueOf(payload.get("customerName")).trim().isEmpty()
                ? String.valueOf(payload.get("customerName")).trim()
                : "Walk-In Client";
        String customerPhone = payload.get("customerPhone") != null ? String.valueOf(payload.get("customerPhone")).trim() : "";
        String customerEmail = payload.get("customerEmail") != null ? String.valueOf(payload.get("customerEmail")).trim().toLowerCase() : "";
        String couponCode = payload.get("couponCode") != null ? String.valueOf(payload.get("couponCode")).trim().toUpperCase() : "";
        double manualDiscountPercent = payload.get("manualDiscountPercent") instanceof Number n ? n.doubleValue() : 0.0;
        if (manualDiscountPercent < 0 || manualDiscountPercent > 90) {
            throw new IllegalArgumentException("Manual discount must be between 0% and 90%.");
        }

        // Pass 1: Authoritative server-side catalog & stock verification
        List<Product> events = new ArrayList<>();
        List<GarmentVariant> variants = new ArrayList<>();
        List<Integer> quantities = new ArrayList<>();
        List<Double> unitPrices = new ArrayList<>();
        List<String> sizes = new ArrayList<>();
        List<String> colors = new ArrayList<>();

        double subtotal = 0.0;
        for (Map<String, Object> raw : rawItems) {
            Long eventId = raw.get("productId") instanceof Number n ? n.longValue() : null;
            if (eventId == null) throw new IllegalArgumentException("Invalid product ID in POS cart.");
            Product ev = eventRepository.findById(eventId)
                    .orElseThrow(() -> new IllegalArgumentException("Product #" + eventId + " no longer exists."));
            if (ev.isDraft()) {
                throw new IllegalArgumentException("'" + ev.getEventName() + "' is a Draft item and cannot be sold until published by Admin.");
            }
            int qty = raw.get("quantity") instanceof Number n ? n.intValue() : 1;
            if (qty <= 0 || qty > 25) {
                throw new IllegalArgumentException("Invalid quantity for '" + ev.getEventName() + "'.");
            }
            if (!ev.canBookSeats(qty)) {
                throw new IllegalArgumentException("Insufficient stock for '" + ev.getEventName() + "'. Available: " + ev.getAvailableSeats());
            }

            GarmentVariant matchedVariant = null;
            Long variantId = raw.get("variantId") instanceof Number n ? n.longValue() : null;
            String reqColor = raw.get("color") != null ? String.valueOf(raw.get("color")).trim() : "";
            if (variantId != null) {
                matchedVariant = garmentVariantRepository.findById(variantId)
                        .filter(v -> v.getEvent() != null && eventId.equals(v.getEvent().getId()))
                        .orElse(null);
            }
            if (matchedVariant == null && !reqColor.isEmpty()) {
                matchedVariant = garmentVariantRepository.findByEventIdAndColorNameIgnoreCase(eventId, reqColor).orElse(null);
            }
            if (matchedVariant != null && matchedVariant.getStockUnits() != null && matchedVariant.getStockUnits() < qty) {
                throw new IllegalArgumentException("Insufficient stock for '" + ev.getEventName() + "' (" + matchedVariant.getColorName()
                        + "). Only " + matchedVariant.getStockUnits() + " left.");
            }

            double unitPrice = (matchedVariant != null && matchedVariant.getPrice() != null && matchedVariant.getPrice() > 0)
                    ? matchedVariant.getPrice()
                    : (ev.getPrice() != null ? ev.getPrice() : 0.0);

            subtotal += unitPrice * qty;
            events.add(ev);
            variants.add(matchedVariant);
            quantities.add(qty);
            unitPrices.add(unitPrice);
            sizes.add(raw.get("size") != null && !String.valueOf(raw.get("size")).trim().isEmpty() ? String.valueOf(raw.get("size")).trim() : "M");
            colors.add(matchedVariant != null ? matchedVariant.getColorName() : (!reqColor.isEmpty() ? reqColor : "Signature"));
        }

        // Discount validation + manager authorization rule
        DeliverySetting settings = deliveryService.getSettings();
        double discountAmount = 0.0;
        String discountAuthorizedBy = null;

        if (!couponCode.isEmpty()) {
            Map<String, Object> cRes = couponService.validateAndCalculate(couponCode, subtotal);
            if (!Boolean.TRUE.equals(cRes.get("valid"))) {
                throw new IllegalArgumentException(String.valueOf(cRes.getOrDefault("message", "Invalid coupon code.")));
            }
            discountAmount += ((Number) cRes.get("discountAmount")).doubleValue();
        }
        if (manualDiscountPercent > 0) {
            if (manualDiscountPercent > settings.getCashierMaxDiscountPercent() && !isAdminRole(cashier.getRole())) {
                String mgrEmail = payload.get("managerEmail") != null ? String.valueOf(payload.get("managerEmail")) : null;
                String mgrPass = payload.get("managerPassword") != null ? String.valueOf(payload.get("managerPassword")) : null;
                User manager = verifyManagerAuthorization(cashier, mgrEmail, mgrPass);
                discountAuthorizedBy = manager.getFullName() + " (" + manager.getEmail() + ")";
            } else {
                discountAuthorizedBy = cashier.getFullName();
            }
            discountAmount += Math.round((subtotal * manualDiscountPercent / 100.0) * 100.0) / 100.0;
        }
        if (discountAmount > subtotal) discountAmount = subtotal;

        double taxableBase = Math.max(0.0, subtotal - discountAmount);
        double taxRate = settings.getTaxRatePercent();
        double taxAmount = taxRate > 0 ? Math.round((taxableBase * taxRate / 100.0) * 100.0) / 100.0 : 0.0;
        double grandTotal = Math.round((taxableBase + taxAmount) * 100.0) / 100.0;

        // Payment verification (NEVER stores raw card numbers/CVVs; NEVER simulates electronic card payments)
        String storedPaymentRef;
        String storedMethod;
        String provider;
        String gatewayPaymentId = null;
        String externalReference = null;
        String cardSummary = null;
        Double cashTendered = null;
        Double changeGiven = null;

        if ("CASH".equals(paymentMethod)) {
            double tendered = payload.get("cashTendered") instanceof Number n ? n.doubleValue() : grandTotal;
            if (tendered + 0.009 < grandTotal) {
                throw new IllegalArgumentException(String.format("Cash tendered (LKR %,.2f) is less than grand total (LKR %,.2f).", tendered, grandTotal));
            }
            cashTendered = tendered;
            changeGiven = Math.max(0.0, Math.round((tendered - grandTotal) * 100.0) / 100.0);
            storedPaymentRef = "POS_CASH";
            storedMethod = "POS_CASH";
            provider = "INTERNAL";
        } else if ("TERMINAL".equals(paymentMethod)) {
            if (Boolean.FALSE.equals(settings.getPosCardTerminalEnabled())) {
                throw new IllegalArgumentException("External POS Card Terminal acceptance is currently disabled in Admin Settings.");
            }
            String rawRef = payload.get("terminalReference") != null
                    ? String.valueOf(payload.get("terminalReference")).trim()
                    : (payload.get("paymentReference") != null ? String.valueOf(payload.get("paymentReference")).trim() : "");
            if (rawRef.length() < 6 || rawRef.length() > 64 || !rawRef.matches("^[A-Za-z0-9\\-_/:.]+$")) {
                throw new IllegalArgumentException("A valid external card-terminal approval/RRN reference (at least 6 alphanumeric characters, e.g. EDC-482910) is required.");
            }
            // Strict PCI guard: reject raw 12–19 digit card PANs entered into the terminal reference field
            String digitsOnly = rawRef.replaceAll("\\D", "");
            if (digitsOnly.length() >= 12 && digitsOnly.length() <= 19) {
                throw new IllegalArgumentException("Security rejection: Never enter a full card number into the terminal reference field. Enter only the EDC approval/RRN code.");
            }
            // Duplicate terminal reference guard
            if (paymentRepository.existsByExternalReferenceIgnoreCaseAndProviderIgnoreCase(rawRef, "POS_TERMINAL")) {
                throw new IllegalArgumentException("Terminal transaction reference '" + rawRef + "' has already been used on a previous sale. Duplicate card-terminal payments are blocked.");
            }
            String network = payload.get("cardNetwork") != null ? String.valueOf(payload.get("cardNetwork")).trim().toUpperCase() : "";
            if (!List.of("VISA", "MASTERCARD", "AMEX", "LANKAQR", "DEBIT", "").contains(network)) {
                network = "";
            }
            String last4 = payload.get("cardLast4") != null ? String.valueOf(payload.get("cardLast4")).trim() : "";
            if (!last4.isEmpty() && !last4.matches("^\\d{4}$")) {
                throw new IllegalArgumentException("Card last-4 digits must be exactly 4 numeric digits (or leave blank). Never enter full card numbers or CVV.");
            }
            externalReference = rawRef.toUpperCase();
            cardSummary = (!network.isEmpty() ? network : "CARD") + (!last4.isEmpty() ? " •••• " + last4 : "");
            storedMethod = "POS_CARD_TERMINAL";
            provider = "POS_TERMINAL";
            storedPaymentRef = "POS_TERMINAL:" + externalReference + " (" + cardSummary + ")";
        } else {
            if (!gatewayVerifier.isConfigured()) {
                throw new IllegalArgumentException(
                        "Direct integrated card gateway is not configured on this server. LUNVA never simulates card payments or stores card numbers. Use Cash or External Card Terminal (EDC) with a verified approval reference.");
            }
            String token = payload.get("paymentReference") != null ? String.valueOf(payload.get("paymentReference")).trim() : "";
            String verifiedTxn = gatewayVerifier.verify(token, grandTotal);
            if (verifiedTxn == null) {
                throw new IllegalArgumentException("Card payment could not be verified: terminal confirmation signature is missing or invalid.");
            }
            gatewayPaymentId = verifiedTxn;
            storedMethod = "POS_CARD_GATEWAY";
            provider = "GATEWAY";
            storedPaymentRef = "TERMINAL_TXN:" + verifiedTxn;
        }

        // Pass 2: Atomic stock deduction + persist bookings, payment, audit logs, and shift totals
        String receiptNumber = "POS-" + randomCode(8);
        String txnId = "POSTXN-" + System.currentTimeMillis() + "-" + randomCode(4);
        LocalDateTime saleTime = LocalDateTime.now();

        Order primaryBooking = null;
        List<Map<String, Object>> receiptItems = new ArrayList<>();

        for (int i = 0; i < events.size(); i++) {
            Product ev = events.get(i);
            GarmentVariant variant = variants.get(i);
            int qty = quantities.get(i);
            double unitPrice = unitPrices.get(i);

            inventoryAuditService.deductStock(
                    ev, variant, qty,
                    "POS_SALE", "POS", receiptNumber,
                    cashier.getFullName() + " (" + cashier.getEmail() + ")",
                    "In-store POS sale — " + sizes.get(i) + " / " + colors.get(i)
            );

            Order booking = new Order();
            booking.setBookingName(customerName);
            booking.setNumberOfSeats(qty);
            booking.setEvent(ev);
            booking.setBookingDate(saleTime);
            booking.setStatus("PAID");
            booking.setPaymentStatus(PaymentStatus.PAID.name());
            booking.setCustomerEmail(customerEmail);
            booking.setCustomerPhone(customerPhone);
            booking.setShippingAddress(settings.getStoreName() + " — In-Store Pickup");
            booking.setCity("Colombo 07");
            booking.setDistrict("Colombo");
            booking.setProvince("Western Province");
            booking.setSelectedSize(sizes.get(i));
            booking.setSelectedColor(colors.get(i));
            booking.setDeliveryStatus("Completed (In-Store)");
            booking.setEstimatedDeliveryDate("Handed Over at Counter");
            booking.setTrackingNumber(receiptNumber);
            booking.setPaymentMethod(storedMethod);
            booking.setCouponCode(!couponCode.isEmpty() ? couponCode : (manualDiscountPercent > 0 ? ("MANUAL-" + (int) manualDiscountPercent + "%") : null));
            booking.setTotalAmount(unitPrice * qty);
            booking.setOrderChannel("POS");
            booking.setCashierId(cashier.getId());
            booking.setCashierName(cashier.getFullName());
            booking.setShiftId(shift.getId());
            booking.setCashTendered(cashTendered);
            booking.setChangeGiven(changeGiven);
            booking.setDiscountAuthorizedBy(discountAuthorizedBy);

            Order saved = bookingRepository.save(booking);
            if (primaryBooking == null) {
                primaryBooking = saved;
            }

            Map<String, Object> lineMap = new LinkedHashMap<>();
            lineMap.put("bookingId", saved.getId());
            lineMap.put("productId", ev.getId());
            lineMap.put("sku", ev.getSku());
            lineMap.put("name", ev.getEventName());
            lineMap.put("size", sizes.get(i));
            lineMap.put("color", colors.get(i));
            lineMap.put("quantity", qty);
            lineMap.put("unitPrice", unitPrice);
            lineMap.put("lineTotal", unitPrice * qty);
            receiptItems.add(lineMap);
        }

        primaryBooking.setDiscountAmount(discountAmount);
        primaryBooking.setDeliveryFee(taxAmount);
        primaryBooking.setTotalAmount(grandTotal);
        bookingRepository.save(primaryBooking);

        Payment payment = new Payment();
        payment.setAmount(grandTotal);
        payment.setBooking(primaryBooking);
        payment.setPaymentDate(saleTime);
        payment.setUpdatedAt(saleTime);
        payment.setPaymentStatus(PaymentStatus.PAID.name());
        payment.setPaymentMethod(storedMethod);
        payment.setPaymentChannel("POS");
        payment.setProvider(provider);
        payment.setCurrency("LKR");
        payment.setTransactionId(txnId);
        payment.setGatewayPaymentId(gatewayPaymentId);
        payment.setExternalReference(externalReference);
        payment.setVerifiedBy(cashier.getEmail());
        payment.setVerifiedAt(saleTime);
        payment.setIdempotencyKey(!idempotencyKey.isEmpty() ? idempotencyKey : ("POS-" + receiptNumber));
        payment.setPaymentReference(storedPaymentRef);
        payment.setCardHolderName(customerName.toUpperCase());
        Payment savedPayment = paymentRepository.save(payment);

        if (paymentService != null) {
            paymentService.recordTransaction(
                    savedPayment, primaryBooking, receiptNumber, "POS", storedMethod, provider,
                    "POS_SETTLED", null, PaymentStatus.PAID.name(), grandTotal,
                    gatewayPaymentId, externalReference, null, null,
                    "GATEWAY".equals(provider) ? Boolean.TRUE : null,
                    savedPayment.getIdempotencyKey() + ":POS",
                    cashier.getFullName() + " (" + cashier.getEmail() + ")", null,
                    "CASH".equals(paymentMethod)
                            ? String.format("Cash tendered LKR %,.2f, change LKR %,.2f", cashTendered, changeGiven)
                            : ("Verified EDC Terminal Ref: " + (externalReference != null ? externalReference : gatewayPaymentId) + (cardSummary != null ? " [" + cardSummary + "]" : ""))
            );
        }

        // Update shift running totals
        shift.setTotalSalesAmount(shift.getTotalSalesAmount() + grandTotal);
        if ("CASH".equals(paymentMethod)) {
            shift.setCashSalesAmount(shift.getCashSalesAmount() + grandTotal);
        } else {
            shift.setCardSalesAmount(shift.getCardSalesAmount() + grandTotal);
        }
        shift.setExpectedCash(shift.getOpeningCash() + shift.getCashSalesAmount() - shift.getRefundsAmount());
        shift.setTransactionCount(shift.getTransactionCount() + 1);
        shiftRepository.save(shift);

        Map<String, Object> receipt = new LinkedHashMap<>();
        receipt.put("success", true);
        receipt.put("paymentId", savedPayment.getId());
        receipt.put("receiptNumber", receiptNumber);
        receipt.put("transactionId", txnId);
        receipt.put("primaryBookingId", primaryBooking.getId());
        receipt.put("shiftId", shift.getId());
        receipt.put("cashierName", cashier.getFullName());
        receipt.put("customerName", customerName);
        receipt.put("customerPhone", customerPhone);
        receipt.put("customerEmail", customerEmail);
        receipt.put("paymentMethod", storedMethod);
        receipt.put("paymentStatus", PaymentStatus.PAID.name());
        receipt.put("terminalReference", externalReference);
        receipt.put("cardSummary", cardSummary);
        receipt.put("subtotal", subtotal);
        receipt.put("discountAmount", discountAmount);
        receipt.put("taxAmount", taxAmount);
        receipt.put("grandTotal", grandTotal);
        receipt.put("cashTendered", cashTendered);
        receipt.put("changeGiven", changeGiven);
        receipt.put("discountAuthorizedBy", discountAuthorizedBy);
        receipt.put("saleTimestamp", saleTime.toString());
        receipt.put("storeName", settings.getStoreName());
        receipt.put("storeAddress", settings.getStoreAddress());
        receipt.put("storePhone", settings.getStorePhone());
        receipt.put("receiptFooter", settings.getPosReceiptFooter());
        receipt.put("items", receiptItems);

        if (!idempotencyKey.isEmpty()) {
            RECENT_POS_SALES.put(idempotencyKey, receipt);
        }
        return receipt;
    }

    /**
     * Retrieves completed POS sales for the cashier's active shift (or all recent POS sales for Admin).
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getShiftTransactions(User staff) {
        List<Order> rawBookings;
        Optional<CashierShift> activeShift = getActiveShift(staff.getId());
        if (activeShift.isPresent()) {
            rawBookings = bookingRepository.findByShiftIdWithEvent(activeShift.get().getId());
        } else if (isAdminRole(staff.getRole())) {
            rawBookings = bookingRepository.findAllWithEvent().stream()
                    .filter(b -> "POS".equalsIgnoreCase(b.getOrderChannel()))
                    .limit(100)
                    .toList();
        } else {
            rawBookings = bookingRepository.findByCashierIdWithEvent(staff.getId());
        }

        // Group sibling lines by receipt/trackingNumber
        Map<String, List<Order>> grouped = new LinkedHashMap<>();
        for (Order b : rawBookings) {
            String key = b.getTrackingNumber() != null ? b.getTrackingNumber() : ("POS-" + b.getId());
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(b);
        }

        DeliverySetting settings = deliveryService.getSettings();
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map.Entry<String, List<Order>> entry : grouped.entrySet()) {
            List<Order> lines = entry.getValue();
            lines.sort(Comparator.comparing(Order::getId));
            Order primary = lines.get(0);

            double subtotal = 0.0;
            List<Map<String, Object>> itemMaps = new ArrayList<>();
            for (Order l : lines) {
                double unitPrice = l.getEvent() != null && l.getEvent().getPrice() != null ? l.getEvent().getPrice() : 0.0;
                int qty = l.getNumberOfSeats() != null ? l.getNumberOfSeats() : 1;
                double lineAmt = unitPrice * qty;
                subtotal += lineAmt;
                Map<String, Object> im = new LinkedHashMap<>();
                im.put("bookingId", l.getId());
                im.put("productId", l.getEvent() != null ? l.getEvent().getId() : null);
                im.put("sku", l.getEvent() != null ? l.getEvent().getSku() : "—");
                im.put("name", l.getEvent() != null ? l.getEvent().getEventName() : "LUNVA Garment");
                im.put("size", l.getSelectedSize());
                im.put("color", l.getSelectedColor());
                im.put("quantity", qty);
                im.put("unitPrice", unitPrice);
                im.put("lineTotal", lineAmt);
                itemMaps.add(im);
            }

            Optional<Payment> payOpt = paymentRepository.findByBooking(primary);
            double grandTotal = payOpt.map(Payment::getAmount)
                    .orElse(primary.getTotalAmount() != null ? primary.getTotalAmount() : subtotal);

            Map<String, Object> tx = new LinkedHashMap<>();
            tx.put("receiptNumber", entry.getKey());
            tx.put("transactionId", payOpt.map(Payment::getTransactionId).orElse("—"));
            tx.put("primaryBookingId", primary.getId());
            tx.put("shiftId", primary.getShiftId());
            tx.put("cashierName", primary.getCashierName() != null ? primary.getCashierName() : "Store Cashier");
            tx.put("customerName", primary.getBookingName());
            tx.put("customerPhone", primary.getCustomerPhone());
            tx.put("customerEmail", primary.getCustomerEmail());
            tx.put("paymentMethod", primary.getPaymentMethod());
            tx.put("terminalReference", payOpt.map(Payment::getExternalReference).orElse(null));
            tx.put("status", primary.getStatus());
            tx.put("refunded", "REFUNDED".equalsIgnoreCase(primary.getStatus()) || "REFUNDED".equalsIgnoreCase(primary.getReturnStatus()));
            tx.put("subtotal", subtotal);
            tx.put("discountAmount", primary.getDiscountAmount() != null ? primary.getDiscountAmount() : 0.0);
            tx.put("taxAmount", primary.getDeliveryFee() != null ? primary.getDeliveryFee() : 0.0);
            tx.put("grandTotal", grandTotal);
            tx.put("cashTendered", primary.getCashTendered());
            tx.put("changeGiven", primary.getChangeGiven());
            tx.put("saleTimestamp", primary.getBookingDate() != null ? primary.getBookingDate().toString() : "");
            tx.put("storeName", settings.getStoreName());
            tx.put("storeAddress", settings.getStoreAddress());
            tx.put("storePhone", settings.getStorePhone());
            tx.put("receiptFooter", settings.getPosReceiptFooter());
            tx.put("items", itemMaps);
            list.add(tx);
        }
        return list;
    }

    /**
     * Processes an authorized POS return & refund, restoring MySQL stock atomically and updating the shift ledger.
     */
    @Transactional
    public Map<String, Object> processAuthorizedRefund(User currentUser, String receiptNumber,
                                                       String reason, String managerEmail, String managerPassword) {
        if (receiptNumber == null || receiptNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Receipt number is required.");
        }
        User authorizer = verifyManagerAuthorization(currentUser, managerEmail, managerPassword);

        List<Order> lines = bookingRepository.findByTrackingNumberWithEvent(receiptNumber.trim());
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("Receipt '" + receiptNumber + "' not found.");
        }

        // Prevent double refunds & double stock restoration
        boolean alreadyRefunded = lines.stream().anyMatch(b ->
                "REFUNDED".equalsIgnoreCase(b.getStatus()) || "REFUNDED".equalsIgnoreCase(b.getReturnStatus()));
        if (alreadyRefunded) {
            throw new IllegalArgumentException("Receipt '" + receiptNumber + "' has already been refunded.");
        }

        // Cashiers may only refund receipts from their own shift unless Admin
        Order primary = lines.get(0);
        if (!isAdminRole(currentUser.getRole()) && primary.getCashierId() != null
                && !primary.getCashierId().equals(currentUser.getId())) {
            throw new IllegalArgumentException("Cashiers can only process returns for their own shift sales.");
        }

        for (Order b : lines) {
            Product ev = b.getEvent();
            GarmentVariant variant = null;
            if (ev != null && b.getSelectedColor() != null) {
                variant = garmentVariantRepository
                        .findByEventIdAndColorNameIgnoreCase(ev.getId(), b.getSelectedColor())
                        .orElse(null);
            }
            inventoryAuditService.restoreStock(
                    ev, variant, b.getNumberOfSeats() != null ? b.getNumberOfSeats() : 1,
                    "POS_REFUND", "POS", receiptNumber.trim(),
                    authorizer.getFullName() + " (" + authorizer.getEmail() + ")",
                    "Authorized POS refund: " + (reason != null && !reason.isBlank() ? reason.trim() : "Customer return")
            );
            b.setStatus("REFUNDED");
            b.setPaymentStatus(PaymentStatus.REFUNDED.name());
            b.setReturnStatus("REFUNDED");
            b.setDeliveryStatus("Returned");
            b.setDeliveryNotes("Refunded & approved by " + authorizer.getFullName()
                    + (reason != null && !reason.isBlank() ? " — " + reason.trim() : ""));
            bookingRepository.save(b);
        }

        double refundAmount = primary.getTotalAmount() != null ? primary.getTotalAmount() : 0.0;
        Optional<Payment> payOpt = paymentRepository.findByBooking(primary);
        if (payOpt.isPresent()) {
            Payment p = payOpt.get();
            refundAmount = p.getAmount() != null ? p.getAmount() : refundAmount;
            String prevStatus = p.getNormalizedStatus();
            p.setPaymentStatus(PaymentStatus.REFUNDED.name());
            p.setRefundedAmount(refundAmount);
            p.setRefundReason(reason != null && !reason.isBlank() ? reason.trim() : "Authorized POS return");
            p.setRefundedBy(authorizer.getEmail());
            p.setRefundedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());
            paymentRepository.save(p);
            if (paymentService != null) {
                paymentService.recordTransaction(
                        p, primary, receiptNumber.trim(), "POS", p.getPaymentMethod(), p.getProvider(),
                        "POS_REFUNDED", prevStatus, PaymentStatus.REFUNDED.name(), refundAmount,
                        p.getGatewayPaymentId(), p.getExternalReference(), null, null, null,
                        "POS-REFUND-" + receiptNumber.trim(),
                        authorizer.getFullName() + " (" + authorizer.getEmail() + ")",
                        p.getRefundReason(), "Authorized POS return & stock restored"
                );
            }
        }

        // Adjust open shift ledger if refund occurs during an active shift
        final double finalRefundAmt = refundAmount;
        if (primary.getShiftId() != null) {
            shiftRepository.findById(primary.getShiftId()).ifPresent(shift -> {
                shift.setRefundsAmount(shift.getRefundsAmount() + finalRefundAmt);
                shift.setExpectedCash(shift.getOpeningCash() + shift.getCashSalesAmount() - shift.getRefundsAmount());
                shiftRepository.save(shift);
            });
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("receiptNumber", receiptNumber.trim());
        res.put("refundAmount", refundAmount);
        res.put("authorizedBy", authorizer.getFullName());
        res.put("message", String.format("Refund of LKR %,.2f processed & stock restored (Approved by %s).", refundAmount, authorizer.getFullName()));
        return res;
    }

    public List<CashierShift> getAllShifts() {
        return shiftRepository.findAllByOrderByOpenedAtDesc();
    }

    public List<CashierShift> getCashierShifts(Long cashierId) {
        return shiftRepository.findByCashierIdOrderByOpenedAtDesc(cashierId);
    }
}
