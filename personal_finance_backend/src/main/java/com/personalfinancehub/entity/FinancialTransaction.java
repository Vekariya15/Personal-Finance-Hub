package com.personalfinancehub.entity;

import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.PaymentMethod;
import com.personalfinancehub.enums.TransactionType;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "financial_transactions",
    indexes = {
        @Index(
            name = "idx_financial_transaction_date",
            columnList = "transaction_date"
        ),
        @Index(
            name = "idx_financial_transaction_type_date",
            columnList = "transaction_type, transaction_date"
        ),
        @Index(
            name = "idx_financial_transaction_category",
            columnList = "category"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class FinancialTransaction {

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
    @lombok.Setter(lombok.AccessLevel.NONE)
    private Long ownerId;

    @Enumerated(EnumType.STRING)
    @Column(
        name = "transaction_type",
        nullable = false,
        length = 10
    )
    private TransactionType transactionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private FinancialCategory category;

    @Column(nullable = false, length = 150)
    private String description;

    @Column(
        nullable = false,
        precision = 19,
        scale = 2
    )
    private BigDecimal amount;

    @Column(
        name = "currency_code",
        nullable = false,
        length = 3
    )
    private String currencyCode = "INR";

    @Column(
        name = "transaction_date",
        nullable = false
    )
    private LocalDate transactionDate;

    @Enumerated(EnumType.STRING)
    @Column(
        name = "payment_method",
        length = 30
    )
    private PaymentMethod paymentMethod;

    @Column(name = "account_name", length = 100)
    private String accountName;

    @Column(length = 1000)
    private String notes;

    @Column(
        name = "is_deleted",
        nullable = false
    )
    private boolean deleted = false;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    @PrePersist
    protected void onCreate() {

        Instant currentTime = Instant.now();

        this.createdAt = currentTime;
        this.updatedAt = currentTime;
    }

    @PreUpdate
    protected void onUpdate() {

        this.updatedAt = Instant.now();
    }
}