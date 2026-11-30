package com.personalfinancehub.marketdata.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "market_prices")
public class MarketPrice {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "asset_id", nullable = false)
    private UUID assetId;

    @Column(name = "as_of", nullable = false)
    private Instant asOf;

    @Column(nullable = false, precision = 20, scale = 8)
    private BigDecimal price;

    @Column(nullable = false, length = 8)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PriceSource source;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected MarketPrice() {}

    public MarketPrice(
            UUID userId,
            UUID assetId,
            Instant asOf,
            BigDecimal price,
            String currency,
            PriceSource source) {
        this.userId = userId;
        this.assetId = assetId;
        this.asOf = asOf;
        this.price = price;
        this.currency = currency;
        this.source = source;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        createdAt = Instant.now();
    }

    public void updatePrice(BigDecimal price, String currency) {
        this.price = price;
        this.currency = currency;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getAssetId() {
        return assetId;
    }

    public Instant getAsOf() {
        return asOf;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public String getCurrency() {
        return currency;
    }

    public PriceSource getSource() {
        return source;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
