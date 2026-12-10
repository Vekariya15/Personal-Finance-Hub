package com.personalfinancehub.investment.importholding.entity;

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
import java.math.BigDecimal;

/**
 * Parsed and validated workbook row staged for user review.
 */
@Entity
@Table(name = "investment_holding_import_rows", uniqueConstraints = {
        @UniqueConstraint(
                name = "uq_investment_import_row_number",
                columnNames = {"import_id", "source_row_number"})
})
public class InvestmentHoldingImportRow {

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
    @JoinColumn(name = "import_id", nullable = false)
    private InvestmentHoldingImport investmentImport;

    @Column(name = "source_row_number", nullable = false)
    private int sourceRowNumber;

    @Column(length = 40)
    private String symbol;

    @Column(name = "asset_name", length = 180)
    private String assetName;

    @Column(length = 30)
    private String exchange;

    @Column(length = 10)
    private String market;

    @Column(precision = 24, scale = 8)
    private BigDecimal quantity;

    @Column(name = "average_price", precision = 20, scale = 8)
    private BigDecimal averagePrice;

    @Column(name = "invested_amount", precision = 20, scale = 2)
    private BigDecimal investedAmount;

    @Column(name = "market_value", precision = 20, scale = 2)
    private BigDecimal marketValue;

    @Column(name = "currency_code", length = 3)
    private String currencyCode;

    @Column(name = "validation_errors", length = 2000)
    private String validationErrors;

    @Column(nullable = false)
    private boolean valid;

    protected InvestmentHoldingImportRow() {
    }

    public InvestmentHoldingImportRow(
            InvestmentHoldingImport investmentImport,
            int sourceRowNumber,
            String symbol,
            String assetName,
            String exchange,
            String market,
            BigDecimal quantity,
            BigDecimal averagePrice,
            BigDecimal investedAmount,
            BigDecimal marketValue,
            String currencyCode,
            String validationErrors,
            boolean valid) {
        this.investmentImport = investmentImport;
        this.sourceRowNumber = sourceRowNumber;
        this.symbol = symbol;
        this.assetName = assetName;
        this.exchange = exchange;
        this.market = market;
        this.quantity = quantity;
        this.averagePrice = averagePrice;
        this.investedAmount = investedAmount;
        this.marketValue = marketValue;
        this.currencyCode = currencyCode;
        this.validationErrors = validationErrors;
        this.valid = valid;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public Long getId() {
        return id;
    }

    public InvestmentHoldingImport getInvestmentImport() {
        return investmentImport;
    }

    public int getSourceRowNumber() {
        return sourceRowNumber;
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

    public String getMarket() {
        return market;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getAveragePrice() {
        return averagePrice;
    }

    public BigDecimal getInvestedAmount() {
        return investedAmount;
    }

    public BigDecimal getMarketValue() {
        return marketValue;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public String getValidationErrors() {
        return validationErrors;
    }

    public boolean isValid() {
        return valid;
    }

    public void replaceValidationErrors(String validationErrors) {
        this.validationErrors = validationErrors;
        this.valid = validationErrors == null || validationErrors.isBlank();
    }

    public void update(
            String symbol,
            String assetName,
            String exchange,
            String market,
            BigDecimal quantity,
            BigDecimal averagePrice,
            BigDecimal investedAmount,
            BigDecimal marketValue,
            String currencyCode,
            String validationErrors) {
        this.symbol = symbol;
        this.assetName = assetName;
        this.exchange = exchange;
        this.market = market;
        this.quantity = quantity;
        this.averagePrice = averagePrice;
        this.investedAmount = investedAmount;
        this.marketValue = marketValue;
        this.currencyCode = currencyCode;
        replaceValidationErrors(validationErrors);
    }
}
