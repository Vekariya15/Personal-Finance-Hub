package com.personalfinancehub.bank.dto;

import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record BankStatementTransactionRequest(
        @NotNull LocalDate transactionDate,
        @NotBlank @Size(max = 150) String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount,
        @NotNull TransactionType transactionType,
        @NotNull FinancialCategory category) {
}
