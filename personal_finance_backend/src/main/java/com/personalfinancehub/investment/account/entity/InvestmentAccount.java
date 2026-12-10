package com.personalfinancehub.investment.account.entity;

import com.personalfinancehub.investment.platform.entity.BrokerPlatform;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

/**
 * A user-managed investment account held at a brokerage platform.
 */
@Entity
@Table(name = "investment_accounts", uniqueConstraints = {
        @UniqueConstraint(
                name = "uq_investment_account_owner_platform_name",
                columnNames = {"owner_id", "platform_id", "account_name"})
})
public class InvestmentAccount {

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
    @JoinColumn(name = "platform_id", nullable = false)
    private BrokerPlatform platform;

    @Column(name = "account_name", nullable = false, length = 120)
    private String accountName;

    @Column(name = "other_broker_name", length = 120)
    private String otherBrokerName;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InvestmentAccount() {
    }

    public InvestmentAccount(
            BrokerPlatform platform,
            String accountName,
            String otherBrokerName) {
        this.platform = platform;
        this.accountName = accountName;
        this.otherBrokerName = otherBrokerName;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public Long getId() {
        return id;
    }

    public BrokerPlatform getPlatform() {
        return platform;
    }

    public String getAccountName() {
        return accountName;
    }

    public String getOtherBrokerName() {
        return otherBrokerName;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void update(
            BrokerPlatform platform,
            String accountName,
            String otherBrokerName) {
        this.platform = platform;
        this.accountName = accountName;
        this.otherBrokerName = otherBrokerName;
    }

    public void deactivate() {
        active = false;
    }
}
