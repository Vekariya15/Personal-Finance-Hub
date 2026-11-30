package com.personalfinancehub.asset.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "assets")
public class Asset {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "category_id")
    private UUID categoryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "asset_class", nullable = false, length = 32)
    private AssetClass assetClass;

    @Column(nullable = false, length = 64)
    private String symbol;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "quote_currency", nullable = false, length = 8)
    private String quoteCurrency;

    @Column(length = 12)
    private String isin;

    @Column(length = 32)
    private String exchange;

    @Column(length = 64)
    private String country;

    @Column(length = 64)
    private String network;

    @Column(name = "quantity_precision", nullable = false)
    private short quantityPrecision = 8;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Asset() {}

    public Asset(
            UUID userId,
            UUID categoryId,
            AssetClass assetClass,
            String symbol,
            String name,
            String quoteCurrency,
            String isin,
            String exchange,
            String country,
            String network,
            short quantityPrecision) {
        this.userId = userId;
        this.categoryId = categoryId;
        this.assetClass = assetClass;
        this.symbol = symbol;
        this.name = name;
        this.quoteCurrency = quoteCurrency;
        this.isin = isin;
        this.exchange = exchange;
        this.country = country;
        this.network = network;
        this.quantityPrecision = quantityPrecision;
        this.active = true;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void update(
            UUID categoryId,
            String name,
            String isin,
            String exchange,
            String country,
            String network,
            Short quantityPrecision,
            Boolean active) {
        if (categoryId != null) {
            this.categoryId = categoryId;
        }
        if (name != null) {
            this.name = name;
        }
        if (isin != null) {
            this.isin = isin.isBlank() ? null : isin;
        }
        if (exchange != null) {
            this.exchange = exchange.isBlank() ? null : exchange;
        }
        if (country != null) {
            this.country = country.isBlank() ? null : country;
        }
        if (network != null) {
            this.network = network.isBlank() ? null : network;
        }
        if (quantityPrecision != null) {
            this.quantityPrecision = quantityPrecision;
        }
        if (active != null) {
            this.active = active;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public AssetClass getAssetClass() {
        return assetClass;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getName() {
        return name;
    }

    public String getQuoteCurrency() {
        return quoteCurrency;
    }

    public String getIsin() {
        return isin;
    }

    public String getExchange() {
        return exchange;
    }

    public String getCountry() {
        return country;
    }

    public String getNetwork() {
        return network;
    }

    public short getQuantityPrecision() {
        return quantityPrecision;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
