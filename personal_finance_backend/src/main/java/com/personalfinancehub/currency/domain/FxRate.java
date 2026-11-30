package com.personalfinancehub.currency.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "fx_rates")
public class FxRate {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "base_ccy", nullable = false, length = 8)
    private String baseCurrency;

    @Column(name = "quote_ccy", nullable = false, length = 8)
    private String quoteCurrency;

    @Column(name = "as_of_date", nullable = false)
    private LocalDate asOfDate;

    @Column(nullable = false, precision = 20, scale = 8)
    private BigDecimal rate;

    @Column(nullable = false, length = 32)
    private String source;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected FxRate() {}

    public FxRate(
            UUID userId,
            String baseCurrency,
            String quoteCurrency,
            LocalDate asOfDate,
            BigDecimal rate,
            String source) {
        this.userId = userId;
        this.baseCurrency = baseCurrency;
        this.quoteCurrency = quoteCurrency;
        this.asOfDate = asOfDate;
        this.rate = rate;
        this.source = source;
    }

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        createdAt = Instant.now();
    }

    public void updateRate(BigDecimal rate) {
        this.rate = rate;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getBaseCurrency() {
        return baseCurrency;
    }

    public String getQuoteCurrency() {
        return quoteCurrency;
    }

    public LocalDate getAsOfDate() {
        return asOfDate;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public String getSource() {
        return source;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
