package com.personalfinancehub.investment.transaction.entity;

import com.personalfinancehub.investment.account.entity.InvestmentAccount;
import com.personalfinancehub.investment.asset.entity.InvestmentAsset;
import com.personalfinancehub.investment.transaction.domain.StockTransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "investment_stock_transactions")
public class InvestmentStockTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Owning user. Hibernate fills it from the signed-in user on insert and adds
     * {@code owner_id = <current user>} to every query, so users only see their own rows.
     * Rows that existed before sign-in get -1 (unclaimed) until the first user registers.
     */
    @org.hibernate.annotations.TenantId
    @org.hibernate.annotations.ColumnDefault("-1")
    @jakarta.persistence.Column(name = "owner_id", updatable = false)
    private Long ownerId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private InvestmentAccount account;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private InvestmentAsset asset;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StockTransactionType type;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal quantity;

    @Column(name = "price_per_share", nullable = false, precision = 20, scale = 8)
    private BigDecimal pricePerShare;

    protected InvestmentStockTransaction() {
    }

    public InvestmentStockTransaction(
            InvestmentAccount account,
            InvestmentAsset asset,
            StockTransactionType type,
            LocalDate transactionDate,
            BigDecimal quantity,
            BigDecimal pricePerShare) {
        update(type, transactionDate, quantity, pricePerShare);
        this.account = account;
        this.asset = asset;
    }

    public void update(
            StockTransactionType type,
            LocalDate transactionDate,
            BigDecimal quantity,
            BigDecimal pricePerShare) {
        this.type = type;
        this.transactionDate = transactionDate;
        this.quantity = quantity;
        this.pricePerShare = pricePerShare;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public Long getId() {
        return id;
    }

    public InvestmentAccount getAccount() {
        return account;
    }

    public InvestmentAsset getAsset() {
        return asset;
    }

    public StockTransactionType getType() {
        return type;
    }

    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getPricePerShare() {
        return pricePerShare;
    }

    public BigDecimal getTotalAmount() {
        return quantity.multiply(pricePerShare);
    }
}
