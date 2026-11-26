package com.lunva.service;

import com.lunva.dto.PaymentTrendData;
import com.lunva.dto.ReportData;
import com.lunva.entity.*;
import com.lunva.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.WeekFields;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReportService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository eventRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private OrderRepository bookingRepository;

    @Autowired(required = false)
    private CashierShiftRepository shiftRepository;

    @Autowired(required = false)
    private StockAuditLogRepository stockAuditLogRepository;

    public ReportData generateReport() {
        Long totalUsers = userRepository.countAllUsers();
        Long totalEvents = eventRepository.countAllEvents();
        Long totalPayments = paymentRepository.countAllPayments();
        Long totalOrders = bookingRepository.count();

        Double verifiedRevenue = paymentRepository.getTotalRevenue();
        if (verifiedRevenue == null) verifiedRevenue = 0.0;

        Double pendingRevenue = paymentRepository.getPendingReceivables();
        if (pendingRevenue == null) pendingRevenue = 0.0;

        Double averageTransaction = paymentRepository.getAverageTransaction();
        if (averageTransaction == null) {
            List<Payment> commercial = paymentRepository.findAllCommercialPayments();
            if (commercial != null && !commercial.isEmpty()) {
                averageTransaction = commercial.stream()
                        .filter(p -> p.getAmount() != null)
                        .mapToDouble(Payment::getAmount)
                        .average()
                        .orElse(0.0);
            } else {
                averageTransaction = 0.0;
            }
        }

        List<Payment> verifiedList = paymentRepository.findSuccessfulPayments();
        long verifiedCount = verifiedList != null ? verifiedList.size() : 0L;

        List<Product> allEvents = eventRepository.findAll();
        long inStock = allEvents.stream().filter(Product::isAvailable).count();
        long lowStock = allEvents.stream()
                .filter(e -> e.getAvailableSeats() != null && e.getAvailableSeats() > 0 && e.getAvailableSeats() <= e.getLowStockThreshold())
                .count();
        long needsImage = allEvents.stream().filter(Product::isNeedsImage).count();
        int inStockPct = allEvents.isEmpty() ? 0 : (int) Math.round((inStock * 100.0) / allEvents.size());
        int imageReadyPct = allEvents.isEmpty() ? 0 : (int) Math.round(((allEvents.size() - needsImage) * 100.0) / allEvents.size());

        Map<String, Long> categoryBreakdown = new LinkedHashMap<>();
        allEvents.stream()
                .collect(Collectors.groupingBy(
                        e -> (e.getEventType() != null && !e.getEventType().isBlank()) ? e.getEventType().trim() : "Atelier",
                        Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(entry -> categoryBreakdown.put(entry.getKey(), entry.getValue()));

        List<PaymentTrendData> paymentTrends = getPaymentTrends();

        ReportData report = new ReportData(totalUsers, totalEvents, totalPayments,
                verifiedRevenue, averageTransaction, paymentTrends);
        report.setTotalOrders(totalOrders);
        report.setVerifiedPaymentsCount(verifiedCount);
        report.setPendingRevenue(pendingRevenue);
        report.setInStockPercentage(inStockPct);
        report.setImageVerifiedPercentage(imageReadyPct);
        report.setLowStockCount(lowStock);
        report.setNeedsImageCount(needsImage);
        report.setCategoryBreakdown(categoryBreakdown);
        return report;
    }

    public List<PaymentTrendData> getPaymentTrends() {
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        List<Payment> recentPayments = paymentRepository.getSuccessfulPaymentsFromDate(thirtyDaysAgo);
        if (recentPayments == null || recentPayments.isEmpty()) {
            recentPayments = paymentRepository.findAllCommercialPayments();
        }
        if (recentPayments == null) {
            return new ArrayList<>();
        }

        Map<String, Double> dailyPayments = recentPayments.stream()
                .filter(p -> p.getPaymentDate() != null && p.getAmount() != null)
                .collect(Collectors.groupingBy(
                        payment -> payment.getPaymentDate().toLocalDate().toString(),
                        Collectors.summingDouble(Payment::getAmount)
                ));

        List<PaymentTrendData> paymentTrends = new ArrayList<>();
        for (Map.Entry<String, Double> entry : dailyPayments.entrySet()) {
            LocalDateTime date = LocalDateTime.parse(entry.getKey() + "T00:00:00");
            paymentTrends.add(new PaymentTrendData(date, entry.getValue()));
        }

        paymentTrends.sort(Comparator.comparing(PaymentTrendData::getDate));
        return paymentTrends;
    }

    /**
     * Daily, Weekly, or Monthly revenue & order series split by Online vs POS (In-Store) from live MySQL data.
     */
    public Map<String, Object> getSalesTimeSeries(String period) {
        String mode = period != null ? period.trim().toLowerCase() : "daily";
        List<Payment> allPayments = paymentRepository.findAllWithBookingAndEvent().stream()
                .filter(p -> p.getPaymentDate() != null && p.getAmount() != null
                        && PaymentStatus.normalize(p.getPaymentStatus()) == PaymentStatus.PAID)
                .toList();

        List<String> labels = new ArrayList<>();
        Map<String, Double> onlineMap = new LinkedHashMap<>();
        Map<String, Double> posMap = new LinkedHashMap<>();
        Map<String, Integer> countMap = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();

        if ("monthly".equals(mode)) {
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM yyyy");
            for (int i = 5; i >= 0; i--) {
                YearMonth ym = YearMonth.from(today).minusMonths(i);
                String key = ym.format(fmt);
                labels.add(key);
                onlineMap.put(key, 0.0);
                posMap.put(key, 0.0);
                countMap.put(key, 0);
            }
            for (Payment p : allPayments) {
                String key = YearMonth.from(p.getPaymentDate().toLocalDate()).format(fmt);
                if (!onlineMap.containsKey(key)) continue;
                boolean isPos = p.getBooking() != null && "POS".equalsIgnoreCase(p.getBooking().getOrderChannel());
                if (isPos) posMap.put(key, posMap.get(key) + p.getAmount());
                else onlineMap.put(key, onlineMap.get(key) + p.getAmount());
                countMap.put(key, countMap.get(key) + 1);
            }
        } else if ("weekly".equals(mode)) {
            WeekFields wf = WeekFields.ISO;
            for (int i = 7; i >= 0; i--) {
                LocalDate weekStart = today.minusWeeks(i).with(wf.dayOfWeek(), 1);
                String key = "Wk " + weekStart.format(DateTimeFormatter.ofPattern("dd MMM"));
                labels.add(key);
                onlineMap.put(key, 0.0);
                posMap.put(key, 0.0);
                countMap.put(key, 0);
            }
            for (Payment p : allPayments) {
                LocalDate weekStart = p.getPaymentDate().toLocalDate().with(wf.dayOfWeek(), 1);
                String key = "Wk " + weekStart.format(DateTimeFormatter.ofPattern("dd MMM"));
                if (!onlineMap.containsKey(key)) continue;
                boolean isPos = p.getBooking() != null && "POS".equalsIgnoreCase(p.getBooking().getOrderChannel());
                if (isPos) posMap.put(key, posMap.get(key) + p.getAmount());
                else onlineMap.put(key, onlineMap.get(key) + p.getAmount());
                countMap.put(key, countMap.get(key) + 1);
            }
        } else {
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd MMM");
            for (int i = 13; i >= 0; i--) {
                LocalDate d = today.minusDays(i);
                String key = d.format(fmt);
                labels.add(key);
                onlineMap.put(key, 0.0);
                posMap.put(key, 0.0);
                countMap.put(key, 0);
            }
            for (Payment p : allPayments) {
                String key = p.getPaymentDate().toLocalDate().format(fmt);
                if (!onlineMap.containsKey(key)) continue;
                boolean isPos = p.getBooking() != null && "POS".equalsIgnoreCase(p.getBooking().getOrderChannel());
                if (isPos) posMap.put(key, posMap.get(key) + p.getAmount());
                else onlineMap.put(key, onlineMap.get(key) + p.getAmount());
                countMap.put(key, countMap.get(key) + 1);
            }
        }

        List<Double> onlineSeries = new ArrayList<>();
        List<Double> posSeries = new ArrayList<>();
        List<Double> totalSeries = new ArrayList<>();
        List<Integer> orderCounts = new ArrayList<>();
        for (String lbl : labels) {
            double o = onlineMap.getOrDefault(lbl, 0.0);
            double ps = posMap.getOrDefault(lbl, 0.0);
            onlineSeries.add(o);
            posSeries.add(ps);
            totalSeries.add(o + ps);
            orderCounts.add(countMap.getOrDefault(lbl, 0));
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("period", mode);
        out.put("labels", labels);
        out.put("onlineRevenue", onlineSeries);
        out.put("posRevenue", posSeries);
        out.put("totalRevenue", totalSeries);
        out.put("orderCounts", orderCounts);
        return out;
    }

    /**
     * Full Executive Admin Overview payload built 100% from real MySQL records.
     */
    public Map<String, Object> getExecutiveOverview() {
        List<Payment> allPayments = paymentRepository.findAllWithBookingAndEvent();
        List<Order> allBookings = bookingRepository.findAllWithEvent();
        List<Product> allEvents = eventRepository.findAll();
        List<User> allUsers = userRepository.findAll();

        double onlineRevenue = 0.0;
        double posRevenue = 0.0;
        double refundedTotal = 0.0;
        double pendingRevenue = 0.0;
        int paidCount = 0;

        Map<Long, PaymentStatus> paymentStatusByBookingId = new HashMap<>();
        Map<String, PaymentStatus> paymentStatusByOrderRef = new HashMap<>();
        Map<Long, Double> paymentAmountByBookingId = new HashMap<>();

        for (Payment p : allPayments) {
            double amt = p.getAmount() != null ? p.getAmount() : 0.0;
            PaymentStatus st = PaymentStatus.normalize(p.getPaymentStatus());
            if (p.getBooking() != null) {
                if (p.getBooking().getId() != null) {
                    paymentStatusByBookingId.put(p.getBooking().getId(), st);
                    paymentAmountByBookingId.put(p.getBooking().getId(), amt);
                }
                if (p.getBooking().getTrackingNumber() != null && !p.getBooking().getTrackingNumber().isBlank()) {
                    paymentStatusByOrderRef.put(p.getBooking().getTrackingNumber(), st);
                }
            }
            boolean isPos = p.getBooking() != null && "POS".equalsIgnoreCase(p.getBooking().getOrderChannel());
            if (st == PaymentStatus.REFUNDED) {
                refundedTotal += amt;
            } else if (st == PaymentStatus.PENDING || st == PaymentStatus.PENDING_VERIFICATION) {
                pendingRevenue += amt;
            } else if (st == PaymentStatus.PAID) {
                paidCount++;
                if (isPos) posRevenue += amt;
                else onlineRevenue += amt;
            }
        }

        // Count unique orders by trackingNumber/id + real MEN vs WOMEN & Best-Selling Product analytics
        Set<String> onlineOrderKeys = new HashSet<>();
        Set<String> posOrderKeys = new HashSet<>();
        int totalUnitsSold = 0;
        double womenSalesRevenue = 0.0;
        double menSalesRevenue = 0.0;
        double unisexSalesRevenue = 0.0;
        int womenUnitsSold = 0;
        int menUnitsSold = 0;
        int unisexUnitsSold = 0;
        Map<Long, Integer> unitsByEventId = new HashMap<>();
        Map<Long, Double> revenueByEventId = new HashMap<>();

        for (Order b : allBookings) {
            String key = b.getTrackingNumber() != null ? b.getTrackingNumber() : ("ORD-" + b.getId());
            if ("POS".equalsIgnoreCase(b.getOrderChannel())) posOrderKeys.add(key);
            else onlineOrderKeys.add(key);

            String bStatus = b.getStatus() != null ? b.getStatus().toUpperCase() : "";
            PaymentStatus pStatus = b.getId() != null ? paymentStatusByBookingId.get(b.getId()) : null;
            if (pStatus == null && b.getTrackingNumber() != null) {
                pStatus = paymentStatusByOrderRef.get(b.getTrackingNumber());
            }
            if (pStatus == null && b.getPaymentStatus() != null && !b.getPaymentStatus().isBlank()) {
                pStatus = PaymentStatus.normalize(b.getPaymentStatus());
            }
            if (bStatus.contains("REFUND") || bStatus.contains("CANCEL") || bStatus.contains("REJECT")
                    || pStatus != PaymentStatus.PAID) {
                continue;
            }
            int qty = b.getNumberOfSeats() != null && b.getNumberOfSeats() > 0 ? b.getNumberOfSeats() : 1;
            double amt = (b.getTotalAmount() != null && b.getTotalAmount() > 0)
                    ? b.getTotalAmount()
                    : (b.getId() != null ? paymentAmountByBookingId.getOrDefault(b.getId(), 0.0) : 0.0);
            totalUnitsSold += qty;

            Product ev = b.getEvent();
            if (ev != null) {
                if (ev.getId() != null) {
                    unitsByEventId.merge(ev.getId(), qty, Integer::sum);
                    revenueByEventId.merge(ev.getId(), amt, Double::sum);
                }
                String g = ev.getGender() != null ? ev.getGender().toUpperCase() : "WOMEN";
                if ("MEN".equals(g)) {
                    menSalesRevenue += amt;
                    menUnitsSold += qty;
                } else if ("UNISEX".equals(g)) {
                    unisexSalesRevenue += amt;
                    unisexUnitsSold += qty;
                } else {
                    womenSalesRevenue += amt;
                    womenUnitsSold += qty;
                }
            }
        }

        List<Map<String, Object>> bestSellers = allEvents.stream()
                .filter(Product::isPublished)
                .sorted(Comparator
                        .comparingInt((Product e) -> unitsByEventId.getOrDefault(e.getId(), 0)
                                + (e.getBookedSeats() != null ? e.getBookedSeats() : 0))
                        .reversed()
                        .thenComparing(Comparator.comparingDouble((Product e) -> revenueByEventId.getOrDefault(e.getId(), 0.0)).reversed()))
                .limit(6)
                .map(e -> {
                    int bookedUnits = unitsByEventId.getOrDefault(e.getId(), 0);
                    int displayUnits = Math.max(bookedUnits, e.getBookedSeats() != null ? e.getBookedSeats() : 0);
                    double rev = revenueByEventId.getOrDefault(e.getId(),
                            displayUnits * (e.getPrice() != null ? e.getPrice() : 0.0));
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", e.getId());
                    m.put("sku", e.getSku());
                    m.put("name", e.getEventName());
                    m.put("category", e.getEventType());
                    m.put("gender", e.getGender());
                    m.put("image", e.getDisplayImageUrl());
                    m.put("price", e.getPrice());
                    m.put("unitsSold", displayUnits);
                    m.put("revenue", rev);
                    m.put("availableStock", e.getAvailableSeats());
                    m.put("featured", e.isFeatured());
                    return m;
                })
                .toList();

        Map<String, Object> monthlySeries = getSalesTimeSeries("monthly");
        List<Map<String, Object>> monthlyOverview = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<String> mLabels = (List<String>) monthlySeries.getOrDefault("labels", List.of());
        @SuppressWarnings("unchecked")
        List<Double> mOnline = (List<Double>) monthlySeries.getOrDefault("onlineRevenue", List.of());
        @SuppressWarnings("unchecked")
        List<Double> mPos = (List<Double>) monthlySeries.getOrDefault("posRevenue", List.of());
        @SuppressWarnings("unchecked")
        List<Double> mTotal = (List<Double>) monthlySeries.getOrDefault("totalRevenue", List.of());
        @SuppressWarnings("unchecked")
        List<Integer> mOrders = (List<Integer>) monthlySeries.getOrDefault("orderCounts", List.of());
        for (int i = 0; i < mLabels.size(); i++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", mLabels.get(i));
            row.put("onlineRevenue", i < mOnline.size() ? mOnline.get(i) : 0.0);
            row.put("posRevenue", i < mPos.size() ? mPos.get(i) : 0.0);
            row.put("totalRevenue", i < mTotal.size() ? mTotal.get(i) : 0.0);
            row.put("orders", i < mOrders.size() ? mOrders.get(i) : 0);
            monthlyOverview.add(row);
        }
        double currentMonthRevenue = !mTotal.isEmpty() ? mTotal.get(mTotal.size() - 1) : 0.0;
        double previousMonthRevenue = mTotal.size() >= 2 ? mTotal.get(mTotal.size() - 2) : 0.0;

        long customerCount = allUsers.stream().filter(u -> "ROLE_CUSTOMER".equalsIgnoreCase(u.getRole())).count();
        long cashierCount = allUsers.stream().filter(u -> "ROLE_CASHIER".equalsIgnoreCase(u.getRole())).count();
        long adminCount = allUsers.stream().filter(u -> "ROLE_ADMIN".equalsIgnoreCase(u.getRole())).count();

        List<Product> lowStockProducts = allEvents.stream()
                .filter(e -> e.isPublished() && e.getAvailableSeats() != null && e.getAvailableSeats() <= e.getLowStockThreshold())
                .sorted(Comparator.comparing(Product::getAvailableSeats, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        long publishedCount = allEvents.stream().filter(Product::isPublished).count();
        long draftCount = allEvents.stream().filter(Product::isDraft).count();
        long menCount = allEvents.stream().filter(e -> e.isPublished() && "MEN".equalsIgnoreCase(e.getGender())).count();
        long womenCount = allEvents.stream().filter(e -> e.isPublished() && "WOMEN".equalsIgnoreCase(e.getGender())).count();
        long unisexCount = allEvents.stream().filter(e -> e.isPublished() && "UNISEX".equalsIgnoreCase(e.getGender())).count();

        List<CashierShift> shifts = shiftRepository != null ? shiftRepository.findAllByOrderByOpenedAtDesc() : List.of();
        long openShiftsCount = shifts.stream().filter(s -> "OPEN".equalsIgnoreCase(s.getStatus())).count();

        List<StockAuditLog> recentAudits = stockAuditLogRepository != null ? stockAuditLogRepository.findTop100ByOrderByCreatedAtDesc() : List.of();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalRevenue", onlineRevenue + posRevenue);
        out.put("onlineRevenue", onlineRevenue);
        out.put("posRevenue", posRevenue);
        out.put("pendingRevenue", pendingRevenue);
        out.put("refundedTotal", refundedTotal);
        out.put("averageTransaction", paidCount > 0 ? (onlineRevenue + posRevenue) / paidCount : 0.0);
        out.put("totalOrders", onlineOrderKeys.size() + posOrderKeys.size());
        out.put("totalUnitsSold", totalUnitsSold);
        out.put("onlineOrders", onlineOrderKeys.size());
        out.put("posOrders", posOrderKeys.size());
        out.put("womenSalesRevenue", womenSalesRevenue);
        out.put("menSalesRevenue", menSalesRevenue);
        out.put("unisexSalesRevenue", unisexSalesRevenue);
        out.put("womenUnitsSold", womenUnitsSold);
        out.put("menUnitsSold", menUnitsSold);
        out.put("unisexUnitsSold", unisexUnitsSold);
        out.put("bestSellers", bestSellers);
        out.put("monthlyOverview", monthlyOverview);
        out.put("currentMonthRevenue", currentMonthRevenue);
        out.put("previousMonthRevenue", previousMonthRevenue);
        out.put("totalUsers", allUsers.size());
        out.put("customerCount", customerCount);
        out.put("cashierCount", cashierCount);
        out.put("adminCount", adminCount);
        out.put("totalProducts", allEvents.size());
        out.put("publishedProducts", publishedCount);
        out.put("draftProducts", draftCount);
        out.put("menProducts", menCount);
        out.put("womenProducts", womenCount);
        out.put("unisexProducts", unisexCount);
        out.put("lowStockCount", lowStockProducts.size());
        out.put("lowStockProducts", lowStockProducts.stream().limit(15).map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("sku", e.getSku());
            m.put("name", e.getEventName());
            m.put("category", e.getEventType());
            m.put("gender", e.getGender());
            m.put("available", e.getAvailableSeats());
            m.put("threshold", e.getLowStockThreshold());
            m.put("price", e.getPrice());
            return m;
        }).toList());
        out.put("openShiftsCount", openShiftsCount);
        out.put("recentShifts", shifts.stream().limit(10).toList());
        out.put("recentStockAudits", recentAudits.stream().limit(25).toList());
        out.put("dailySeries", getSalesTimeSeries("daily"));
        return out;
    }

    /**
     * Generates clean RFC-4180 CSV content for Sales, Inventory, or Cashier Shifts exports.
     */
    public String generateCsvExport(String type) {
        String kind = type != null ? type.trim().toLowerCase() : "sales";
        StringBuilder sb = new StringBuilder();
        if ("inventory".equals(kind)) {
            sb.append("ID,SKU,Barcode,Product Name,Category,Gender,Status,Price (LKR),Max Capacity,Booked/Sold,Available Stock,Low Stock Alert\n");
            for (Product e : eventRepository.findAll()) {
                sb.append(e.getId()).append(',')
                  .append(csv(e.getSku())).append(',')
                  .append(csv(e.getBarcode())).append(',')
                  .append(csv(e.getEventName())).append(',')
                  .append(csv(e.getEventType())).append(',')
                  .append(csv(e.getGender())).append(',')
                  .append(csv(e.getPublicationStatus())).append(',')
                  .append(String.format(Locale.US, "%.2f", e.getPrice() != null ? e.getPrice() : 0.0)).append(',')
                  .append(e.getMaxCapacity() != null ? e.getMaxCapacity() : 0).append(',')
                  .append(e.getBookedSeats() != null ? e.getBookedSeats() : 0).append(',')
                  .append(e.getAvailableSeats() != null ? e.getAvailableSeats() : 0).append(',')
                  .append(e.isLowStock() ? "LOW_STOCK" : (e.isAvailable() ? "OK" : "OUT_OF_STOCK"))
                  .append('\n');
            }
        } else if ("shifts".equals(kind) && shiftRepository != null) {
            sb.append("Shift ID,Cashier Name,Email,Register,Status,Opened At,Closed At,Transactions,Opening Cash,Cash Sales,Card Sales,Refunds,Total Sales,Expected Cash,Closing Cash,Variance\n");
            for (CashierShift s : shiftRepository.findAllByOrderByOpenedAtDesc()) {
                sb.append(s.getId()).append(',')
                  .append(csv(s.getCashierName())).append(',')
                  .append(csv(s.getCashierEmail())).append(',')
                  .append(csv(s.getRegisterName())).append(',')
                  .append(csv(s.getStatus())).append(',')
                  .append(csv(s.getOpenedAt() != null ? s.getOpenedAt().toString() : "")).append(',')
                  .append(csv(s.getClosedAt() != null ? s.getClosedAt().toString() : "")).append(',')
                  .append(s.getTransactionCount()).append(',')
                  .append(String.format(Locale.US, "%.2f", s.getOpeningCash())).append(',')
                  .append(String.format(Locale.US, "%.2f", s.getCashSalesAmount())).append(',')
                  .append(String.format(Locale.US, "%.2f", s.getCardSalesAmount())).append(',')
                  .append(String.format(Locale.US, "%.2f", s.getRefundsAmount())).append(',')
                  .append(String.format(Locale.US, "%.2f", s.getTotalSalesAmount())).append(',')
                  .append(String.format(Locale.US, "%.2f", s.getExpectedCash())).append(',')
                  .append(s.getClosingCash() != null ? String.format(Locale.US, "%.2f", s.getClosingCash()) : "").append(',')
                  .append(s.getCashVariance() != null ? String.format(Locale.US, "%.2f", s.getCashVariance()) : "")
                  .append('\n');
            }
        } else {
            sb.append("Payment ID,Transaction ID,Order Reference,Channel,Date,Customer,Garment,Method,Status,Amount (LKR),Cashier\n");
            for (Payment p : paymentRepository.findAllWithBookingAndEvent()) {
                Order b = p.getBooking();
                sb.append(p.getId()).append(',')
                  .append(csv(p.getTransactionId())).append(',')
                  .append(csv(b != null && b.getTrackingNumber() != null ? b.getTrackingNumber() : (b != null ? "ORD-" + b.getId() : ""))).append(',')
                  .append(csv(b != null ? b.getOrderChannel() : "ONLINE")).append(',')
                  .append(csv(p.getPaymentDate() != null ? p.getPaymentDate().toString() : "")).append(',')
                  .append(csv(b != null ? b.getBookingName() : p.getCardHolderName())).append(',')
                  .append(csv(b != null && b.getEvent() != null ? b.getEvent().getEventName() : "")).append(',')
                  .append(csv(p.getPaymentMethod())).append(',')
                  .append(csv(p.getPaymentStatus())).append(',')
                  .append(String.format(Locale.US, "%.2f", p.getAmount() != null ? p.getAmount() : 0.0)).append(',')
                  .append(csv(b != null && b.getCashierName() != null ? b.getCashierName() : "Online Store"))
                  .append('\n');
            }
        }
        return sb.toString();
    }

    private static String csv(String raw) {
        if (raw == null) return "\"\"";
        String clean = raw.replace("\"", "\"\"");
        // Neutralize Excel formula injection if leading character is =, +, -, @
        if (!clean.isEmpty() && "=+-@".indexOf(clean.charAt(0)) >= 0) {
            clean = "'" + clean;
        }
        return "\"" + clean + "\"";
    }
}
