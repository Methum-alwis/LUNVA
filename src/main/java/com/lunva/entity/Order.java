package com.lunva.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

@Entity(name = "CustomerOrder")
@Table(name = "bookings")
public class Order {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @NotBlank(message = "Order name is required")
    @Column(nullable = false)
    private String bookingName;
    
    @NotNull(message = "Number of items is required")
    @Positive(message = "Number of items must be positive")
    @Column(nullable = false)
    private Integer numberOfSeats = 1;
    
    @NotNull(message = "Product/Product is required")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private Product event;
    
    @Column(nullable = false)
    private LocalDateTime bookingDate;
    
    @Column
    private String status = "CONFIRMED";

    @Column(name = "customer_email")
    private String customerEmail;

    @Column(name = "customer_phone")
    private String customerPhone;

    @Column(name = "shipping_address", columnDefinition = "TEXT")
    private String shippingAddress;

    @Column(name = "city")
    private String city;

    @Column(name = "district")
    private String district;

    @Column(name = "postal_code")
    private String postalCode;

    @Column(name = "selected_size")
    private String selectedSize = "M";

    @Column(name = "selected_color")
    private String selectedColor = "Noir";

    @Column(name = "total_amount")
    private Double totalAmount;

    @Column(name = "discount_amount")
    private Double discountAmount = 0.0;

    @Column(name = "delivery_fee")
    private Double deliveryFee = 0.0;

    @Column(name = "coupon_code")
    private String couponCode;

    @Column(name = "delivery_status")
    private String deliveryStatus = "Processing";

    @Column(name = "tracking_number")
    private String trackingNumber;

    @Column(name = "payment_method")
    private String paymentMethod = "CARD";

    /** Payment lifecycle state kept strictly separate from order fulfillment/delivery status. */
    @Column(name = "payment_status", length = 32)
    private String paymentStatus = "PENDING";

    @Column(name = "province")
    private String province = "Western Province";

    @Column(name = "courier_name")
    private String courierName;

    @Column(name = "courier_tracking_url")
    private String courierTrackingUrl;

    @Column(name = "estimated_delivery_date")
    private String estimatedDeliveryDate;

    @Column(name = "delivery_notes", columnDefinition = "TEXT")
    private String deliveryNotes;

    @Column(name = "return_status")
    private String returnStatus = "NONE";

    @Column(name = "order_channel", length = 20)
    private String orderChannel = "ONLINE"; // ONLINE | POS

    @Column(name = "cashier_id")
    private Long cashierId;

    @Column(name = "cashier_name", length = 120)
    private String cashierName;

    @Column(name = "shift_id")
    private Long shiftId;

    @Column(name = "cash_tendered")
    private Double cashTendered;

    @Column(name = "change_given")
    private Double changeGiven;

    @Column(name = "discount_authorized_by", length = 120)
    private String discountAuthorizedBy;
    
    // Constructors
    public Order() {
        this.bookingDate = LocalDateTime.now();
        this.status = "CONFIRMED";
        this.deliveryStatus = "Processing";
    }
    
    public Order(String bookingName, Integer numberOfSeats, Product event) {
        this();
        this.bookingName = bookingName;
        this.numberOfSeats = numberOfSeats;
        this.event = event;
    }
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getBookingName() {
        return bookingName;
    }
    
    public void setBookingName(String bookingName) {
        this.bookingName = bookingName;
    }
    
    public Integer getNumberOfSeats() {
        return numberOfSeats;
    }
    
    public void setNumberOfSeats(Integer numberOfSeats) {
        this.numberOfSeats = numberOfSeats;
    }
    
    public Product getEvent() {
        return event;
    }
    
    public void setEvent(Product event) {
        this.event = event;
    }

    @Transient
    public Product getProduct() {
        return event;
    }

    @Transient
    public void setProduct(Product product) {
        this.event = product;
    }
    
    public LocalDateTime getBookingDate() {
        return bookingDate;
    }
    
    public void setBookingDate(LocalDateTime bookingDate) {
        this.bookingDate = bookingDate;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }

    public void setShippingAddress(String shippingAddress) {
        this.shippingAddress = shippingAddress;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getDistrict() {
        return district;
    }

    public void setDistrict(String district) {
        this.district = district;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public void setPostalCode(String postalCode) {
        this.postalCode = postalCode;
    }

    public String getSelectedSize() {
        return selectedSize;
    }

    public void setSelectedSize(String selectedSize) {
        this.selectedSize = selectedSize;
    }

    public String getSelectedColor() {
        return selectedColor;
    }

    public void setSelectedColor(String selectedColor) {
        this.selectedColor = selectedColor;
    }

    public Double getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(Double totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Double getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(Double discountAmount) {
        this.discountAmount = discountAmount;
    }

    public Double getDeliveryFee() {
        return deliveryFee;
    }

    public void setDeliveryFee(Double deliveryFee) {
        this.deliveryFee = deliveryFee;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public void setCouponCode(String couponCode) {
        this.couponCode = couponCode;
    }

    public String getDeliveryStatus() {
        return deliveryStatus;
    }

    public void setDeliveryStatus(String deliveryStatus) {
        this.deliveryStatus = deliveryStatus;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public void setTrackingNumber(String trackingNumber) {
        this.trackingNumber = trackingNumber;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentStatus() {
        if (paymentStatus != null && !paymentStatus.isBlank()) {
            return PaymentStatus.normalize(paymentStatus).name();
        }
        if ("PAID".equalsIgnoreCase(status)) return PaymentStatus.PAID.name();
        if ("REFUNDED".equalsIgnoreCase(status)) return PaymentStatus.REFUNDED.name();
        if ("CANCELLED".equalsIgnoreCase(status)) return PaymentStatus.CANCELLED.name();
        if ("AWAITING_VERIFICATION".equalsIgnoreCase(status)) return PaymentStatus.PENDING_VERIFICATION.name();
        return PaymentStatus.PENDING.name();
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus != null ? PaymentStatus.normalize(paymentStatus).name() : PaymentStatus.PENDING.name();
    }

    public Long getEventId() {
        return event != null ? event.getId() : null;
    }

    /** Privilege points credited for this order (null = not yet credited). Prevents double-awarding. */
    @Column(name = "loyalty_points_awarded")
    private Integer loyaltyPointsAwarded;

    public Integer getLoyaltyPointsAwarded() {
        return loyaltyPointsAwarded;
    }

    public void setLoyaltyPointsAwarded(Integer loyaltyPointsAwarded) {
        this.loyaltyPointsAwarded = loyaltyPointsAwarded;
    }

    public String getEventName() {
        return event != null ? event.getEventName() : "";
    }

    public String getProvince() {
        return province != null ? province : "Western Province";
    }

    public void setProvince(String province) {
        this.province = province;
    }

    public String getCourierName() {
        return courierName;
    }

    public void setCourierName(String courierName) {
        this.courierName = courierName;
    }

    public String getCourierTrackingUrl() {
        return courierTrackingUrl;
    }

    public void setCourierTrackingUrl(String courierTrackingUrl) {
        this.courierTrackingUrl = courierTrackingUrl;
    }

    public String getEstimatedDeliveryDate() {
        return estimatedDeliveryDate;
    }

    public void setEstimatedDeliveryDate(String estimatedDeliveryDate) {
        this.estimatedDeliveryDate = estimatedDeliveryDate;
    }

    public String getDeliveryNotes() {
        return deliveryNotes;
    }

    public void setDeliveryNotes(String deliveryNotes) {
        this.deliveryNotes = deliveryNotes;
    }

    public String getReturnStatus() {
        return returnStatus != null ? returnStatus : "NONE";
    }

    public void setReturnStatus(String returnStatus) {
        this.returnStatus = returnStatus;
    }

    public String getOrderChannel() {
        return (orderChannel != null && !orderChannel.isBlank()) ? orderChannel.trim().toUpperCase() : "ONLINE";
    }

    public void setOrderChannel(String orderChannel) {
        this.orderChannel = (orderChannel != null && !orderChannel.isBlank()) ? orderChannel.trim().toUpperCase() : "ONLINE";
    }

    public Long getCashierId() { return cashierId; }
    public void setCashierId(Long cashierId) { this.cashierId = cashierId; }

    public String getCashierName() { return cashierName; }
    public void setCashierName(String cashierName) { this.cashierName = cashierName; }

    public Long getShiftId() { return shiftId; }
    public void setShiftId(Long shiftId) { this.shiftId = shiftId; }

    public Double getCashTendered() { return cashTendered; }
    public void setCashTendered(Double cashTendered) { this.cashTendered = cashTendered; }

    public Double getChangeGiven() { return changeGiven; }
    public void setChangeGiven(Double changeGiven) { this.changeGiven = changeGiven; }

    public String getDiscountAuthorizedBy() { return discountAuthorizedBy; }
    public void setDiscountAuthorizedBy(String discountAuthorizedBy) { this.discountAuthorizedBy = discountAuthorizedBy; }
}
