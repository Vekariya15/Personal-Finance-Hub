package com.personalfinancehub.dto;

import java.util.List;

public record MonthlyFinancialSummaryResponse(
        int year,
        int month,
        String income,
        String expense,
        String savings,
        long incomeCount,
        long expenseCount,
        List<FinancialTransactionResponse> incomeTransactions,
        List<FinancialTransactionResponse> expenseTransactions
) {
}
