package com.personalfinancehub.investment.holding.entity;

import com.personalfinancehub.investment.account.entity.InvestmentAccount;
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
import java.time.Instant;
import java.time.LocalDate;

/**
 * Historical as-of holdings captured from one broker statement.
 */
@Entity
@Table(name = "investment_holding_snapshots", uniqueConstraints = {
        @UniqueConstraint(
                name = "uq_investment_snapshot_account_fingerprint",
                columnNames = {"account_id", "file_fingerprint"})
})
public class InvestmentHoldingSnapshot {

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

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(name = "imported_at", nullable = false, updatable = false)
    private Instant importedAt;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "file_fingerprint", nullable = false, length = 64)
    private String fileFingerprint;

    protected InvestmentHoldingSnapshot() {
    }

    public InvestmentHoldingSnapshot(
            InvestmentAccount account,
            LocalDate snapshotDate,
            String fileName,
            String fileFingerprint) {
        this.account = account;
        this.snapshotDate = snapshotDate;
        this.fileName = fileName;
        this.fileFingerprint = fileFingerprint;
        this.importedAt = Instant.now();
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

    public LocalDate getSnapshotDate() {
        return snapshotDate;
    }

    public Instant getImportedAt() {
        return importedAt;
    }

    public String getFileName() {
        return fileName;
    }
}
