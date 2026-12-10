package com.personalfinancehub.bank.entity;

import com.personalfinancehub.bank.domain.BankAccountType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.ColumnDefault;
import java.time.LocalDate;

@Entity
@Table(name = "bank_accounts")
public class BankAccount {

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

    @Column(name = "bank_name", nullable = false, length = 100)
    private String bankName;

    @Column(name = "account_name", nullable = false, length = 100)
    private String accountName;

    @Column(name = "last_four_digits", length = 4)
    private String lastFourDigits;

    @Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "account_type", length = 20)
    private BankAccountType accountType;

    // The default lets schema updates add this column to tables that already hold rows.
    @ColumnDefault("0")
    @Column(name = "opening_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal openingBalance = BigDecimal.ZERO;

    @Column(name = "annual_interest_rate", precision = 5, scale = 2)
    private BigDecimal annualInterestRate;

    @Column(name = "maturity_date")
    private LocalDate maturityDate;

    protected BankAccount() {
    }

    public BankAccount(String bankName, String accountName, String lastFourDigits) {
        this(bankName, accountName, lastFourDigits, BankAccountType.BANK,
                BigDecimal.ZERO, null, null);
    }

    public BankAccount(
            String bankName,
            String accountName,
            String lastFourDigits,
            BankAccountType accountType,
            BigDecimal openingBalance,
            BigDecimal annualInterestRate,
            LocalDate maturityDate) {
        this.bankName = bankName;
        this.accountName = accountName;
        this.lastFourDigits = lastFourDigits;
        this.accountType = accountType;
        this.openingBalance = openingBalance;
        this.annualInterestRate = annualInterestRate;
        this.maturityDate = maturityDate;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public Long getId() {
        return id;
    }

    public String getBankName() {
        return bankName;
    }

    public String getAccountName() {
        return accountName;
    }

    public String getLastFourDigits() {
        return lastFourDigits;
    }

    public BankAccountType getAccountType() {
        return accountType == null ? BankAccountType.BANK : accountType;
    }

    public BigDecimal getOpeningBalance() {
        return openingBalance == null ? BigDecimal.ZERO : openingBalance;
    }

    public BigDecimal getAnnualInterestRate() {
        return annualInterestRate;
    }

    public LocalDate getMaturityDate() {
        return maturityDate;
    }

    public String displayName() {
        String base = bankName + " · " + accountName;
        return lastFourDigits == null || lastFourDigits.isBlank()
                ? base
                : base + " ····" + lastFourDigits;
    }
}
