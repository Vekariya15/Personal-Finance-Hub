package com.personalfinancehub.investment.transaction.dto;

import com.personalfinancehub.investment.transaction.domain.StockTransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

public record StockTransactionRequest(
        @NotNull StockTransactionType type,
        @NotNull LocalDate transactionDate,
        @NotNull
        @DecimalMin(value = "0", inclusive = false)
        @Digits(integer = 16, fraction = 8)
        BigDecimal quantity,
        @NotNull
        @DecimalMin("0")
        @Digits(integer = 12, fraction = 8)
        BigDecimal pricePerShare) {
}
