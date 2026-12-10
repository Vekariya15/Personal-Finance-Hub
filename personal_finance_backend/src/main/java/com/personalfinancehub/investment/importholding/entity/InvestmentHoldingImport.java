package com.personalfinancehub.investment.importholding.entity;

import com.personalfinancehub.investment.account.entity.InvestmentAccount;
import com.personalfinancehub.investment.holding.entity.InvestmentHoldingSnapshot;
import com.personalfinancehub.investment.importholding.domain.ImportStatus;
import com.personalfinancehub.investment.platform.domain.BrokerCode;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Persisted preview metadata so a user can review and confirm an import later.
 */
@Entity
@Table(name = "investment_holding_imports")
public class InvestmentHoldingImport {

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

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "file_fingerprint", nullable = false, length = 64)
    private String fileFingerprint;

    @Enumerated(EnumType.STRING)
    @Column(name = "parser_code", nullable = false, length = 30)
    private BrokerCode parserCode;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(name = "header_row_number", nullable = false)
    private int headerRowNumber;

    @Column(name = "total_rows", nullable = false)
    private int totalRows;

    @Column(name = "valid_rows", nullable = false)
    private int validRows;

    @Column(name = "error_rows", nullable = false)
    private int errorRows;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ImportStatus status = ImportStatus.PREVIEW;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "snapshot_id")
    private InvestmentHoldingSnapshot snapshot;

    protected InvestmentHoldingImport() {
    }

    public InvestmentHoldingImport(
            InvestmentAccount account,
            String fileName,
            String fileFingerprint,
            BrokerCode parserCode,
            LocalDate snapshotDate,
            int headerRowNumber,
            int totalRows,
            int validRows,
            int errorRows) {
        this.account = account;
        this.fileName = fileName;
        this.fileFingerprint = fileFingerprint;
        this.parserCode = parserCode;
        this.snapshotDate = snapshotDate;
        this.headerRowNumber = headerRowNumber;
        this.totalRows = totalRows;
        this.validRows = validRows;
        this.errorRows = errorRows;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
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

    public String getFileName() {
        return fileName;
    }

    public String getFileFingerprint() {
        return fileFingerprint;
    }

    public BrokerCode getParserCode() {
        return parserCode;
    }

    public LocalDate getSnapshotDate() {
        return snapshotDate;
    }

    public int getHeaderRowNumber() {
        return headerRowNumber;
    }

    public int getTotalRows() {
        return totalRows;
    }

    public int getValidRows() {
        return validRows;
    }

    public int getErrorRows() {
        return errorRows;
    }

    public ImportStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public InvestmentHoldingSnapshot getSnapshot() {
        return snapshot;
    }

    public void confirm(InvestmentHoldingSnapshot snapshot) {
        this.snapshot = snapshot;
        this.status = ImportStatus.CONFIRMED;
        this.confirmedAt = Instant.now();
    }

    public void updateValidationCounts(int validRows, int errorRows) {
        this.validRows = validRows;
        this.errorRows = errorRows;
    }
}
