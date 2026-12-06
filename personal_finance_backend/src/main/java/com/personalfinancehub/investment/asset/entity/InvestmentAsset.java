package com.personalfinancehub.investment.asset.entity;

import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.asset.domain.InvestmentAssetType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

/**
 * A listed Indian or US stock referenced by portfolio holdings.
 */
@Entity
@Table(name = "investment_assets", uniqueConstraints = {
        @UniqueConstraint(
                name = "uq_investment_asset_symbol_exchange",
                columnNames = {"symbol", "exchange"})
})
public class InvestmentAsset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String symbol;

    @Column(name = "asset_name", nullable = false, length = 180)
    private String assetName;

    @Column(nullable = false, length = 30)
    private String exchange;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private InvestmentMarket market;

    @Enumerated(EnumType.STRING)
    @Column(name = "asset_type", length = 24)
    private InvestmentAssetType assetType;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected InvestmentAsset() {
    }

    public InvestmentAsset(
            String symbol,
            String assetName,
            String exchange,
            InvestmentMarket market,
            String currencyCode) {
        this(
                symbol,
                assetName,
                exchange,
                market,
                currencyCode,
                market == InvestmentMarket.INDIA
                        ? InvestmentAssetType.INDIAN_STOCK
                        : InvestmentAssetType.US_STOCK);
    }

    public InvestmentAsset(
            String symbol,
            String assetName,
            String exchange,
            InvestmentMarket market,
            String currencyCode,
            InvestmentAssetType assetType) {
        this.symbol = symbol;
        this.assetName = assetName;
        this.exchange = exchange;
        this.market = market;
        this.assetType = assetType;
        this.currencyCode = currencyCode;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getAssetName() {
        return assetName;
    }

    public String getExchange() {
        return exchange;
    }

    public InvestmentMarket getMarket() {
        return market;
    }

    public InvestmentAssetType getAssetType() {
        if (assetType != null) {
            return assetType;
        }
        return market == InvestmentMarket.INDIA
                ? InvestmentAssetType.INDIAN_STOCK
                : InvestmentAssetType.US_STOCK;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }
}
