package com.personalfinancehub.bank.dto;

import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record BankStatementPreviewRow(
        int rowNumber,
        LocalDate transactionDate,
        String description,
        BigDecimal amount,
        TransactionType transactionType,
        FinancialCategory category,
        List<String> validationErrors) {
}
