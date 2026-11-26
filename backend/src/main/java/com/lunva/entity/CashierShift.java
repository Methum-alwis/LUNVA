package com.lunva.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "cashier_shifts")
public class CashierShift {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cashier_id", nullable = false)
    private Long cashierId;

    @Column(name = "cashier_name", nullable = false, length = 120)
    private String cashierName;

    @Column(name = "cashier_email", nullable = false, length = 150)
    private String cashierEmail;

    @Column(name = "register_name", length = 100)
    private String registerName = "LUNVA Main POS Terminal 01";

    @Column(name = "opening_cash", nullable = false)
    private Double openingCash = 0.0;

    @Column(name = "expected_cash")
    private Double expectedCash = 0.0;

    @Column(name = "closing_cash")
    private Double closingCash;

    @Column(name = "cash_variance")
    private Double cashVariance;

    @Column(name = "total_sales_amount", nullable = false)
    private Double totalSalesAmount = 0.0;

    @Column(name = "cash_sales_amount", nullable = false)
    private Double cashSalesAmount = 0.0;

    @Column(name = "card_sales_amount", nullable = false)
    private Double cardSalesAmount = 0.0;

    @Column(name = "refunds_amount", nullable = false)
    private Double refundsAmount = 0.0;

    @Column(name = "transaction_count", nullable = false)
    private Integer transactionCount = 0;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "OPEN"; // OPEN | CLOSED

    @Column(name = "opened_at", nullable = false)
    private LocalDateTime openedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "notes", length = 500)
    private String notes;

    public CashierShift() {
        this.openedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCashierId() { return cashierId; }
    public void setCashierId(Long cashierId) { this.cashierId = cashierId; }

    public String getCashierName() { return cashierName; }
    public void setCashierName(String cashierName) { this.cashierName = cashierName; }

    public String getCashierEmail() { return cashierEmail; }
    public void setCashierEmail(String cashierEmail) { this.cashierEmail = cashierEmail; }

    public String getRegisterName() { return registerName != null ? registerName : "LUNVA Main POS Terminal 01"; }
    public void setRegisterName(String registerName) { this.registerName = registerName; }

    public Double getOpeningCash() { return openingCash != null ? openingCash : 0.0; }
    public void setOpeningCash(Double openingCash) { this.openingCash = openingCash != null ? openingCash : 0.0; }

    public Double getExpectedCash() { return expectedCash != null ? expectedCash : (getOpeningCash() + getCashSalesAmount() - getRefundsAmount()); }
    public void setExpectedCash(Double expectedCash) { this.expectedCash = expectedCash; }

    public Double getClosingCash() { return closingCash; }
    public void setClosingCash(Double closingCash) { this.closingCash = closingCash; }

    public Double getCashVariance() { return cashVariance; }
    public void setCashVariance(Double cashVariance) { this.cashVariance = cashVariance; }

    public Double getTotalSalesAmount() { return totalSalesAmount != null ? totalSalesAmount : 0.0; }
    public void setTotalSalesAmount(Double totalSalesAmount) { this.totalSalesAmount = totalSalesAmount != null ? totalSalesAmount : 0.0; }

    public Double getCashSalesAmount() { return cashSalesAmount != null ? cashSalesAmount : 0.0; }
    public void setCashSalesAmount(Double cashSalesAmount) { this.cashSalesAmount = cashSalesAmount != null ? cashSalesAmount : 0.0; }

    public Double getCardSalesAmount() { return cardSalesAmount != null ? cardSalesAmount : 0.0; }
    public void setCardSalesAmount(Double cardSalesAmount) { this.cardSalesAmount = cardSalesAmount != null ? cardSalesAmount : 0.0; }

    public Double getRefundsAmount() { return refundsAmount != null ? refundsAmount : 0.0; }
    public void setRefundsAmount(Double refundsAmount) { this.refundsAmount = refundsAmount != null ? refundsAmount : 0.0; }

    public Integer getTransactionCount() { return transactionCount != null ? transactionCount : 0; }
    public void setTransactionCount(Integer transactionCount) { this.transactionCount = transactionCount != null ? transactionCount : 0; }

    public String getStatus() { return status != null ? status : "OPEN"; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getOpenedAt() { return openedAt; }
    public void setOpenedAt(LocalDateTime openedAt) { this.openedAt = openedAt; }

    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
