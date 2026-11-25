package com.lunva.service;

import com.lunva.entity.*;
import com.lunva.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@Transactional
public class DeliveryService {

    @Autowired
    private DeliverySettingRepository settingRepository;

    @Autowired
    private OrderStatusHistoryRepository historyRepository;

    @Autowired
    private NotificationLogRepository notificationRepository;

    @Autowired
    private ReturnExchangeRequestRepository returnRepository;

    @Autowired
    private OrderRepository bookingRepository;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("EEEE, d MMMM");

    public static final List<String> ALL_STATUSES = List.of(
            "Pending", "Confirmed", "Processing", "Packed",
            "Shipped", "Out for Delivery", "Delivered",
            "Failed Delivery", "Returned", "Cancelled"
    );

    /**
     * Get active delivery settings (seeded if not present)
     */
    public DeliverySetting getSettings() {
        List<DeliverySetting> all = settingRepository.findAll();
        if (!all.isEmpty()) {
            return all.get(0);
        }
        DeliverySetting def = new DeliverySetting();
        return settingRepository.save(def);
    }

    /**
     * Update delivery settings
     */
    public DeliverySetting updateSettings(DeliverySetting updated) {
        DeliverySetting current = getSettings();
        if (updated.getWesternProvinceFee() != null) current.setWesternProvinceFee(updated.getWesternProvinceFee());
        if (updated.getOutstationFee() != null) current.setOutstationFee(updated.getOutstationFee());
        if (updated.getFreeDeliveryThreshold() != null) current.setFreeDeliveryThreshold(updated.getFreeDeliveryThreshold());
        if (updated.getColomboDeliveryDays() != null && !updated.getColomboDeliveryDays().isBlank()) current.setColomboDeliveryDays(updated.getColomboDeliveryDays().trim());
        if (updated.getOutstationDeliveryDays() != null && !updated.getOutstationDeliveryDays().isBlank()) current.setOutstationDeliveryDays(updated.getOutstationDeliveryDays().trim());
        if (updated.getSupportedCouriers() != null && !updated.getSupportedCouriers().isBlank()) current.setSupportedCouriers(updated.getSupportedCouriers().trim());
        if (updated.getCodEnabled() != null) current.setCodEnabled(updated.getCodEnabled());
        if (updated.getBankTransferEnabled() != null) current.setBankTransferEnabled(updated.getBankTransferEnabled());
        if (updated.getBankName() != null && !updated.getBankName().isBlank()) current.setBankName(updated.getBankName().trim());
        if (updated.getBankAccountName() != null && !updated.getBankAccountName().isBlank()) current.setBankAccountName(updated.getBankAccountName().trim());
        if (updated.getBankAccountNumber() != null && !updated.getBankAccountNumber().isBlank()) current.setBankAccountNumber(updated.getBankAccountNumber().trim());
        if (updated.getBankBranch() != null && !updated.getBankBranch().isBlank()) current.setBankBranch(updated.getBankBranch().trim());
        if (updated.getStoreName() != null && !updated.getStoreName().isBlank()) current.setStoreName(updated.getStoreName().trim());
        if (updated.getStoreAddress() != null && !updated.getStoreAddress().isBlank()) current.setStoreAddress(updated.getStoreAddress().trim());
        if (updated.getStorePhone() != null && !updated.getStorePhone().isBlank()) current.setStorePhone(updated.getStorePhone().trim());
        if (updated.getStoreEmail() != null && !updated.getStoreEmail().isBlank()) current.setStoreEmail(updated.getStoreEmail().trim());
        if (updated.getTaxRatePercent() != null) current.setTaxRatePercent(updated.getTaxRatePercent());
        if (updated.getLowStockAlertThreshold() != null) current.setLowStockAlertThreshold(updated.getLowStockAlertThreshold());
        if (updated.getCashierMaxDiscountPercent() != null) current.setCashierMaxDiscountPercent(updated.getCashierMaxDiscountPercent());
        if (updated.getPosReceiptFooter() != null && !updated.getPosReceiptFooter().isBlank()) current.setPosReceiptFooter(updated.getPosReceiptFooter().trim());
        if (updated.getPayhereEnabled() != null) current.setPayhereEnabled(updated.getPayhereEnabled());
        if (updated.getPayhereMode() != null && !updated.getPayhereMode().isBlank()) current.setPayhereMode(updated.getPayhereMode().trim());
        if (updated.getPayhereBaseUrl() != null && !updated.getPayhereBaseUrl().isBlank()) current.setPayhereBaseUrl(updated.getPayhereBaseUrl().trim());
        if (updated.getPosCardTerminalEnabled() != null) current.setPosCardTerminalEnabled(updated.getPosCardTerminalEnabled());
        return settingRepository.save(current);
    }

    /**
     * Check if a province/district qualifies for Western Province flat rate
     */
    public boolean isWesternProvince(String province, String district) {
        if (province != null && province.toLowerCase().contains("western")) {
            return true;
        }
        if (district != null) {
            String d = district.trim().toLowerCase();
            return d.contains("colombo") || d.contains("gampaha") || d.contains("kalutara");
        }
        return false;
    }

    /**
     * Calculate delivery fee dynamically based on location and subtotal
     */
    public double calculateDeliveryFee(String province, String district, double subtotal) {
        DeliverySetting settings = getSettings();
        if (subtotal >= settings.getFreeDeliveryThreshold()) {
            return 0.0;
        }
        if (isWesternProvince(province, district)) {
            return settings.getWesternProvinceFee();
        }
        return settings.getOutstationFee();
    }

    /**
     * Compute estimated delivery date string
     */
    public String calculateEstimatedDeliveryDate(String province, String district) {
        boolean western = isWesternProvince(province, district);
        LocalDate start = addBusinessDays(LocalDate.now(), western ? 1 : 2);
        LocalDate end = addBusinessDays(LocalDate.now(), western ? 2 : 4);
        return start.format(DATE_FMT) + " – " + end.format(DATE_FMT);
    }

    private LocalDate addBusinessDays(LocalDate date, int days) {
        LocalDate result = date;
        int added = 0;
        while (added < days) {
            result = result.plusDays(1);
            if (result.getDayOfWeek() != DayOfWeek.SUNDAY) {
                added++;
            }
        }
        return result;
    }

    /**
     * Auto-generate or resolve genuine courier tracking link
     */
    public String resolveCourierTrackingUrl(String courierName, String trackingNumber) {
        if (trackingNumber == null || trackingNumber.trim().isEmpty()) {
            return null;
        }
        String cleanTracking = trackingNumber.trim();
        if (courierName == null) return null;
        String c = courierName.trim().toLowerCase();

        if (c.contains("domex")) {
            return "https://domex.lk/tracking.php?waybill=" + cleanTracking;
        } else if (c.contains("prompt")) {
            return "https://promptxpress.lk/tracking?awb=" + cleanTracking;
        } else if (c.contains("koombiyo")) {
            return "https://koombiyodelivery.lk/track?id=" + cleanTracking;
        } else if (c.contains("pronto")) {
            return "https://prontolanka.lk/track/" + cleanTracking;
        } else if (c.contains("pickme")) {
            return "https://pickme.lk/flash/track/" + cleanTracking;
        } else if (c.contains("dhl")) {
            return "https://www.dhl.com/lk-en/home/tracking/tracking-express.html?submit=1&tracking-id=" + cleanTracking;
        }
        return null;
    }

    /**
     * Record a new order status update with audit history and notification dispatch
     */
    public void recordStatusChange(Order booking, String newStatus, String location, String notes, String updatedBy) {
        if (booking == null || newStatus == null) return;

        String oldStatus = booking.getDeliveryStatus() != null ? booking.getDeliveryStatus() : "Pending";
        booking.setDeliveryStatus(newStatus);
        
        // Also map order-level status if completed or cancelled
        if ("Delivered".equalsIgnoreCase(newStatus)) {
            booking.setStatus("DELIVERED");
        } else if ("Cancelled".equalsIgnoreCase(newStatus)) {
            booking.setStatus("CANCELLED");
        } else if ("Confirmed".equalsIgnoreCase(newStatus)) {
            booking.setStatus("CONFIRMED");
        }
        bookingRepository.save(booking);

        // Generate status description
        String title = switch (newStatus) {
            case "Pending" -> "Order Placed & Awaiting Verification";
            case "Confirmed" -> "Acquisition Confirmed by Concierge";
            case "Processing" -> "In Atelier Tailoring & Quality Inspection";
            case "Packed" -> "Archival Luxury Packaging Sealed";
            case "Shipped" -> "Handed to Courier Partner";
            case "Out for Delivery" -> "Courier Dispatch Rider En Route";
            case "Delivered" -> "Successfully Delivered to Recipient";
            case "Failed Delivery" -> "Delivery Attempt Unsuccessful (Rescheduling)";
            case "Returned" -> "Item Returned to Maison Atelier";
            case "Cancelled" -> "Order Cancelled";
            default -> "Order Status: " + newStatus;
        };

        String desc = (notes != null && !notes.trim().isEmpty()) ? notes : switch (newStatus) {
            case "Pending" -> "Your garment reservation has been recorded in our secure atelier system.";
            case "Confirmed" -> "Order verified and confirmed. Atelier master tailors have been assigned.";
            case "Processing" -> "Garment is undergoing precision tailoring, pressing, and silk-lining inspection.";
            case "Packed" -> "Sealed in protective archival box with embossed ribbon, dust bag, and wax seal.";
            case "Shipped" -> "Consigned to " + (booking.getCourierName() != null ? booking.getCourierName() : "Express Courier") + ". AWB: " + (booking.getTrackingNumber() != null ? booking.getTrackingNumber() : "Assigned");
            case "Out for Delivery" -> "Courier dispatch rider is out for final delivery to your specified Sri Lankan address.";
            case "Delivered" -> "Delivered and signed for at " + (booking.getCity() != null ? booking.getCity() : "destination") + ". Thank you for choosing LUNVA.";
            case "Failed Delivery" -> "Delivery could not be completed on this attempt. Courier will re-attempt or contact recipient.";
            case "Returned" -> "Garment received back at the LUNVA Colombo Atelier.";
            case "Cancelled" -> "Order has been cancelled and inventory released.";
            default -> "Status updated to " + newStatus;
        };

        OrderStatusHistory history = new OrderStatusHistory(
                booking.getId(),
                newStatus,
                title,
                desc,
                location != null ? location : "LUNVA Colombo Atelier",
                updatedBy != null ? updatedBy : "System"
        );
        historyRepository.save(history);

        // Dispatch notifications (Email, SMS, WhatsApp)
        dispatchOrderNotification(booking, newStatus, title, desc);
    }

    /**
     * Dispatch structured notification to customer across configured channels
     */
    public void dispatchOrderNotification(Order booking, String status, String title, String description) {
        if (booking == null) return;
        String trackingRef = booking.getTrackingNumber() != null ? booking.getTrackingNumber() : ("LNV-" + booking.getId());
        String customerName = booking.getBookingName();
        String phone = booking.getCustomerPhone();
        String email = booking.getCustomerEmail();

        String notificationBody = String.format(
                "LUNVA Maison Notification:\nDear %s, your order #%s status has been updated to '%s'.\n%s\nTrack your shipment live: http://localhost:8080/track?ref=%s",
                customerName, trackingRef, status, description, trackingRef
        );

        // 1. Email notification log
        if (email != null && !email.trim().isEmpty()) {
            NotificationLog emailLog = new NotificationLog(
                    booking.getId(),
                    email,
                    "EMAIL",
                    "LUNVA Order #" + trackingRef + " — " + title,
                    notificationBody,
                    "SENT"
            );
            notificationRepository.save(emailLog);
        }

        // 2. SMS notification log (Sri Lanka mobile)
        if (phone != null && !phone.trim().isEmpty()) {
            NotificationLog smsLog = new NotificationLog(
                    booking.getId(),
                    phone,
                    "SMS",
                    "LUNVA SMS Update",
                    "LUNVA: Order " + trackingRef + " is now " + status + ". Estimated: " + (booking.getEstimatedDeliveryDate() != null ? booking.getEstimatedDeliveryDate() : "Soon") + ". Track at lunva.lk/track?ref=" + trackingRef,
                    "SENT"
            );
            notificationRepository.save(smsLog);
        }

        // 3. WhatsApp notification log
        if (phone != null && !phone.trim().isEmpty()) {
            NotificationLog waLog = new NotificationLog(
                    booking.getId(),
                    phone,
                    "WHATSAPP",
                    "LUNVA Concierge WhatsApp",
                    "✨ *LUNVA Haute Couture*\nDear " + customerName + ",\nYour order *" + trackingRef + "* is *" + status + "*.\n" + description + "\n📍 Courier: " + (booking.getCourierName() != null ? booking.getCourierName() : "LUNVA Priority") + "\nNeed concierge assistance? Reply to this message.",
                    "SENT"
            );
            notificationRepository.save(waLog);
        }
    }

    /**
     * Get order tracking history
     */
    public List<OrderStatusHistory> getOrderHistory(Long bookingId) {
        return historyRepository.findByBookingIdOrderByTimestampAsc(bookingId);
    }

    /**
     * Get order notification history
     */
    public List<NotificationLog> getOrderNotifications(Long bookingId) {
        return notificationRepository.findByBookingIdOrderByCreatedAtDesc(bookingId);
    }

    /**
     * Submit Return or Exchange request
     */
    public ReturnExchangeRequest submitReturnExchange(Long bookingId, String trackingNumber, String email, String type, String reason, String preferredItem, String comments) {
        ReturnExchangeRequest req = new ReturnExchangeRequest(bookingId, trackingNumber, email, type, reason, preferredItem, comments);
        ReturnExchangeRequest saved = returnRepository.save(req);

        // Update booking's return status
        Optional<Order> bOpt = bookingRepository.findById(bookingId);
        if (bOpt.isPresent()) {
            Order b = bOpt.get();
            b.setReturnStatus("EXCHANGE".equalsIgnoreCase(type) ? "EXCHANGE_REQUESTED" : "RETURN_REQUESTED");
            bookingRepository.save(b);
        }

        // Log history milestone
        recordStatusChange(bOpt.orElse(null), bOpt.map(Order::getDeliveryStatus).orElse("Processing"),
                "Maison Returns Desk",
                (type.toUpperCase() + " requested by client: " + reason + " - " + comments),
                "Customer");

        return saved;
    }

    /**
     * Admin review return/exchange
     */
    public ReturnExchangeRequest updateReturnStatus(Long requestId, String status, String adminNotes) {
        Optional<ReturnExchangeRequest> reqOpt = returnRepository.findById(requestId);
        if (reqOpt.isPresent()) {
            ReturnExchangeRequest req = reqOpt.get();
            req.setStatus(status);
            req.setAdminNotes(adminNotes);
            ReturnExchangeRequest saved = returnRepository.save(req);

            Optional<Order> bOpt = bookingRepository.findById(req.getBookingId());
            if (bOpt.isPresent()) {
                Order b = bOpt.get();
                if ("APPROVED".equalsIgnoreCase(status)) {
                    b.setReturnStatus("APPROVED");
                } else if ("REJECTED".equalsIgnoreCase(status)) {
                    b.setReturnStatus("REJECTED");
                } else if ("COMPLETED".equalsIgnoreCase(status)) {
                    b.setReturnStatus("COMPLETED");
                    recordStatusChange(b, "Returned", "LUNVA Colombo Atelier", "Return finalized and processed.", "Admin");
                }
                bookingRepository.save(b);
            }
            return saved;
        }
        throw new IllegalArgumentException("Return request not found");
    }

    public List<ReturnExchangeRequest> getAllReturnRequests() {
        return returnRepository.findAllByOrderByCreatedAtDesc();
    }
}
