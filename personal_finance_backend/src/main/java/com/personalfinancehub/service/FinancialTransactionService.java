package com.personalfinancehub.service;

import com.personalfinancehub.dto.FinancialTransactionResponse;
import com.personalfinancehub.dto.MonthlyFinancialSummaryResponse;
import com.personalfinancehub.dto.SaveFinancialTransactionRequest;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.TransactionType;

import java.time.LocalDate;
import java.util.List;

public interface FinancialTransactionService {

    List<FinancialTransactionResponse> getTransactions(
            TransactionType type,
            FinancialCategory category,
            LocalDate fromDate,
            LocalDate toDate
    );

    FinancialTransactionResponse getTransactionById(
            Long id
    );

    FinancialTransactionResponse createTransaction(
            SaveFinancialTransactionRequest request
    );

    FinancialTransactionResponse updateTransaction(
            Long id,
            SaveFinancialTransactionRequest request
    );

    void deleteTransaction(Long id);

    MonthlyFinancialSummaryResponse getMonthlySummary(
            int year,
            int month
    );

    List<FinancialCategory> getCategories(
            TransactionType type
    );
}