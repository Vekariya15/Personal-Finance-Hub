package com.personalfinancehub.investment.holding.entity;

import com.personalfinancehub.investment.asset.entity.InvestmentAsset;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;

/**
 * A stock position recorded as part of a dated holdings snapshot.
 */
@Entity
@Table(name = "investment_holdings", uniqueConstraints = {
        @UniqueConstraint(
                name = "uq_investment_holding_snapshot_asset",
                columnNames = {"snapshot_id", "asset_id"})
})
public class InvestmentHolding {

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
    @JoinColumn(name = "snapshot_id", nullable = false)
    private InvestmentHoldingSnapshot snapshot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private InvestmentAsset asset;

    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal quantity;

    @Column(name = "average_price", precision = 20, scale = 8)
    private BigDecimal averagePrice;

    @Column(name = "invested_amount", precision = 20, scale = 2)
    private BigDecimal investedAmount;

    @Column(name = "market_value", precision = 20, scale = 2)
    private BigDecimal marketValue;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "source_row_number", nullable = false)
    private int sourceRowNumber;

    protected InvestmentHolding() {
    }

    public InvestmentHolding(
            InvestmentHoldingSnapshot snapshot,
            InvestmentAsset asset,
            BigDecimal quantity,
            BigDecimal averagePrice,
            BigDecimal investedAmount,
            BigDecimal marketValue,
            String currencyCode,
            int sourceRowNumber) {
        this.snapshot = snapshot;
        this.asset = asset;
        this.quantity = quantity;
        this.averagePrice = averagePrice;
        this.investedAmount = investedAmount;
        this.marketValue = marketValue;
        this.currencyCode = currencyCode;
        this.sourceRowNumber = sourceRowNumber;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public Long getId() {
        return id;
    }

    public InvestmentHoldingSnapshot getSnapshot() {
        return snapshot;
    }

    public InvestmentAsset getAsset() {
        return asset;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getAveragePrice() {
        return averagePrice;
    }

    public BigDecimal getInvestedAmount() {
        return investedAmount;
    }

    public BigDecimal getMarketValue() {
        return marketValue;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public int getSourceRowNumber() {
        return sourceRowNumber;
    }

    public void update(
            InvestmentAsset asset,
            BigDecimal quantity,
            BigDecimal averagePrice,
            BigDecimal investedAmount,
            BigDecimal marketValue,
            String currencyCode) {
        this.asset = asset;
        this.quantity = quantity;
        this.averagePrice = averagePrice;
        this.investedAmount = investedAmount;
        this.marketValue = marketValue;
        this.currencyCode = currencyCode;
    }
}
