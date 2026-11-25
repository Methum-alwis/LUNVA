package com.lunva.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "delivery_settings")
public class DeliverySetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Double westernProvinceFee = 350.0;

    @Column(nullable = false)
    private Double outstationFee = 550.0;

    @Column(nullable = false)
    private Double freeDeliveryThreshold = 15000.0;

    @Column(nullable = false)
    private String colomboDeliveryDays = "1-2 Business Days";

    @Column(nullable = false)
    private String outstationDeliveryDays = "2-4 Business Days";

    @Column(length = 500)
    private String supportedCouriers = "Domex,Prompt Xpress,Koombiyo Delivery,Pronto,PickMe Flash,DHL Express";

    @Column(nullable = false)
    private Boolean codEnabled = true;

    @Column(nullable = false)
    private Boolean bankTransferEnabled = true;

    @Column
    private String bankName = "Commercial Bank of Ceylon";

    @Column
    private String bankAccountName = "LUNVA HAUTE COUTURE (PVT) LTD";

    @Column
    private String bankAccountNumber = "800123984501";

    @Column
    private String bankBranch = "Colombo 07 Boutique Branch";

    @Column(name = "store_name", length = 150)
    private String storeName = "LUNVA Flagship Atelier";

    @Column(name = "store_address", length = 300)
    private String storeAddress = "No. 42, Cinnamon Gardens, Colombo 07, Sri Lanka";

    @Column(name = "store_phone", length = 60)
    private String storePhone = "+94 11 268 5500";

    @Column(name = "store_email", length = 120)
    private String storeEmail = "concierge@lunva.lk";

    @Column(name = "tax_rate_percent")
    private Double taxRatePercent = 0.0;

    @Column(name = "low_stock_alert_threshold")
    private Integer lowStockAlertThreshold = 5;

    @Column(name = "cashier_max_discount_percent")
    private Double cashierMaxDiscountPercent = 10.0;

    @Column(name = "pos_receipt_footer", length = 500)
    private String posReceiptFooter = "Thank you for shopping at LUNVA — Defined by Elegance. Exchanges accepted within 14 days with original receipt and tags.";

    @Column(name = "payhere_enabled")
    private Boolean payhereEnabled = true;

    @Column(name = "payhere_mode", length = 16)
    private String payhereMode = "SANDBOX"; // SANDBOX | LIVE

    @Column(name = "payhere_base_url", length = 255)
    private String payhereBaseUrl = "http://localhost:8080";

    @Column(name = "pos_card_terminal_enabled")
    private Boolean posCardTerminalEnabled = true;

    public DeliverySetting() {}

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Double getWesternProvinceFee() {
        return westernProvinceFee != null ? westernProvinceFee : 350.0;
    }

    public void setWesternProvinceFee(Double westernProvinceFee) {
        this.westernProvinceFee = westernProvinceFee;
    }

    public Double getOutstationFee() {
        return outstationFee != null ? outstationFee : 550.0;
    }

    public void setOutstationFee(Double outstationFee) {
        this.outstationFee = outstationFee;
    }

    public Double getFreeDeliveryThreshold() {
        return freeDeliveryThreshold != null ? freeDeliveryThreshold : 15000.0;
    }

    public void setFreeDeliveryThreshold(Double freeDeliveryThreshold) {
        this.freeDeliveryThreshold = freeDeliveryThreshold;
    }

    public String getColomboDeliveryDays() {
        return colomboDeliveryDays != null ? colomboDeliveryDays : "1-2 Business Days";
    }

    public void setColomboDeliveryDays(String colomboDeliveryDays) {
        this.colomboDeliveryDays = colomboDeliveryDays;
    }

    public String getOutstationDeliveryDays() {
        return outstationDeliveryDays != null ? outstationDeliveryDays : "2-4 Business Days";
    }

    public void setOutstationDeliveryDays(String outstationDeliveryDays) {
        this.outstationDeliveryDays = outstationDeliveryDays;
    }

    public String getSupportedCouriers() {
        return supportedCouriers != null ? supportedCouriers : "Domex,Prompt Xpress,Koombiyo Delivery,Pronto";
    }

    public void setSupportedCouriers(String supportedCouriers) {
        this.supportedCouriers = supportedCouriers;
    }

    public Boolean getCodEnabled() {
        return codEnabled == null || codEnabled;
    }

    public void setCodEnabled(Boolean codEnabled) {
        this.codEnabled = codEnabled;
    }

    public Boolean getBankTransferEnabled() {
        return bankTransferEnabled == null || bankTransferEnabled;
    }

    public void setBankTransferEnabled(Boolean bankTransferEnabled) {
        this.bankTransferEnabled = bankTransferEnabled;
    }

    public String getBankName() {
        return bankName;
    }

    public void setBankName(String bankName) {
        this.bankName = bankName;
    }

    public String getBankAccountName() {
        return bankAccountName;
    }

    public void setBankAccountName(String bankAccountName) {
        this.bankAccountName = bankAccountName;
    }

    public String getBankAccountNumber() {
        return bankAccountNumber;
    }

    public void setBankAccountNumber(String bankAccountNumber) {
        this.bankAccountNumber = bankAccountNumber;
    }

    public String getBankBranch() {
        return bankBranch;
    }

    public void setBankBranch(String bankBranch) {
        this.bankBranch = bankBranch;
    }

    public String getStoreName() { return storeName != null && !storeName.isBlank() ? storeName : "LUNVA Flagship Atelier"; }
    public void setStoreName(String storeName) { this.storeName = storeName; }

    public String getStoreAddress() { return storeAddress != null && !storeAddress.isBlank() ? storeAddress : "No. 42, Cinnamon Gardens, Colombo 07, Sri Lanka"; }
    public void setStoreAddress(String storeAddress) { this.storeAddress = storeAddress; }

    public String getStorePhone() { return storePhone != null && !storePhone.isBlank() ? storePhone : "+94 11 268 5500"; }
    public void setStorePhone(String storePhone) { this.storePhone = storePhone; }

    public String getStoreEmail() { return storeEmail != null && !storeEmail.isBlank() ? storeEmail : "concierge@lunva.lk"; }
    public void setStoreEmail(String storeEmail) { this.storeEmail = storeEmail; }

    public Double getTaxRatePercent() { return taxRatePercent != null ? Math.max(0.0, taxRatePercent) : 0.0; }
    public void setTaxRatePercent(Double taxRatePercent) { this.taxRatePercent = taxRatePercent != null ? Math.max(0.0, Math.min(50.0, taxRatePercent)) : 0.0; }

    public Integer getLowStockAlertThreshold() { return lowStockAlertThreshold != null ? lowStockAlertThreshold : 5; }
    public void setLowStockAlertThreshold(Integer lowStockAlertThreshold) { this.lowStockAlertThreshold = lowStockAlertThreshold != null && lowStockAlertThreshold >= 0 ? lowStockAlertThreshold : 5; }

    public Double getCashierMaxDiscountPercent() { return cashierMaxDiscountPercent != null ? cashierMaxDiscountPercent : 10.0; }
    public void setCashierMaxDiscountPercent(Double cashierMaxDiscountPercent) { this.cashierMaxDiscountPercent = cashierMaxDiscountPercent != null ? Math.max(0.0, Math.min(50.0, cashierMaxDiscountPercent)) : 10.0; }

    public String getPosReceiptFooter() { return posReceiptFooter != null && !posReceiptFooter.isBlank() ? posReceiptFooter : "Thank you for shopping at LUNVA — Defined by Elegance."; }
    public void setPosReceiptFooter(String posReceiptFooter) { this.posReceiptFooter = posReceiptFooter; }

    public Boolean getPayhereEnabled() { return payhereEnabled == null || payhereEnabled; }
    public void setPayhereEnabled(Boolean payhereEnabled) { this.payhereEnabled = payhereEnabled; }

    public String getPayhereMode() { return payhereMode != null && "LIVE".equalsIgnoreCase(payhereMode.trim()) ? "LIVE" : "SANDBOX"; }
    public void setPayhereMode(String payhereMode) { this.payhereMode = "LIVE".equalsIgnoreCase(payhereMode != null ? payhereMode.trim() : "") ? "LIVE" : "SANDBOX"; }

    public String getPayhereBaseUrl() { return payhereBaseUrl != null && !payhereBaseUrl.isBlank() ? payhereBaseUrl.trim() : "http://localhost:8080"; }
    public void setPayhereBaseUrl(String payhereBaseUrl) { this.payhereBaseUrl = payhereBaseUrl; }

    public Boolean getPosCardTerminalEnabled() { return posCardTerminalEnabled == null || posCardTerminalEnabled; }
    public void setPosCardTerminalEnabled(Boolean posCardTerminalEnabled) { this.posCardTerminalEnabled = posCardTerminalEnabled; }
}
