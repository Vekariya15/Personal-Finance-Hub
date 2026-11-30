package com.personalfinancehub.account.domain;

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
@Table(name = "accounts")
public class InvestmentAccount {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "platform_id", nullable = false)
    private UUID platformId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "native_currency", nullable = false, length = 8)
    private String nativeCurrency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AccountStatus status = AccountStatus.OPEN;

    @Column(name = "history_incomplete", nullable = false)
    private boolean historyIncomplete;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InvestmentAccount() {}

    public InvestmentAccount(
            UUID userId,
            UUID platformId,
            String name,
            String nativeCurrency,
            boolean historyIncomplete,
            String notes) {
        this.userId = userId;
        this.platformId = platformId;
        this.name = name;
        this.nativeCurrency = nativeCurrency;
        this.status = AccountStatus.OPEN;
        this.historyIncomplete = historyIncomplete;
        this.notes = notes;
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

    public void update(String name, AccountStatus status, Boolean historyIncomplete, String notes) {
        if (name != null) {
            this.name = name;
        }
        if (status != null) {
            this.status = status;
        }
        if (historyIncomplete != null) {
            this.historyIncomplete = historyIncomplete;
        }
        if (notes != null) {
            this.notes = notes;
        }
    }

    public void markHistoryIncomplete() {
        this.historyIncomplete = true;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getPlatformId() {
        return platformId;
    }

    public String getName() {
        return name;
    }

    public String getNativeCurrency() {
        return nativeCurrency;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public boolean isHistoryIncomplete() {
        return historyIncomplete;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
