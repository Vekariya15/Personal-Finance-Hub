package com.personalfinancehub.service;

import com.personalfinancehub.dto.FinancialTransactionResponse;
import com.personalfinancehub.dto.MonthlyFinancialSummaryResponse;
import com.personalfinancehub.dto.PeriodFinancialSummaryResponse;
import com.personalfinancehub.dto.SaveFinancialTransactionRequest;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.TransactionType;

import java.time.LocalDate;
import java.util.List;

/**
 * Defines financial transaction operations available to application clients.
 */
public interface FinancialTransactionService {

    /**
     * Retrieves active transactions matching optional filters.
     *
     * @param type optional transaction type
     * @param category optional transaction category
     * @param fromDate optional inclusive start date
     * @param toDate optional inclusive end date
     * @return matching transaction responses
     */
    List<FinancialTransactionResponse> getTransactions(
            TransactionType type,
            FinancialCategory category,
            LocalDate fromDate,
            LocalDate toDate
    );

    /**
     * Retrieves an active transaction by its identifier.
     *
     * @param id transaction identifier
     * @return the matching transaction response
     */
    FinancialTransactionResponse getTransactionById(
            Long id
    );

    /**
     * Creates a transaction from validated request data.
     *
     * @param request transaction data
     * @return created transaction response
     */
    FinancialTransactionResponse createTransaction(
            SaveFinancialTransactionRequest request
    );

    /**
     * Updates an existing active transaction.
     *
     * @param id transaction identifier
     * @param request replacement transaction data
     * @return updated transaction response
     */
    FinancialTransactionResponse updateTransaction(
            Long id,
            SaveFinancialTransactionRequest request
    );

    /**
     * Soft-deletes a transaction.
     *
     * @param id transaction identifier
     */
    void deleteTransaction(Long id);

    /**
     * Calculates income, expenses, savings, and counts for a calendar month.
     *
     * @param year summary year
     * @param month summary month, from 1 through 12
     * @return monthly summary response
     */
    MonthlyFinancialSummaryResponse getMonthlySummary(
            int year,
            int month
    );

    /**
     * Lists the categories for a transaction type.
     *
     * @param type transaction type
     * @return categories for that type
     */
    List<FinancialCategory> getCategories(
            TransactionType type
    );

    /**
     * Calculates cash-flow KPIs for an optional inclusive date range. A missing
     * bound defaults to the earliest or latest active transaction.
     *
     * @param fromDate optional inclusive start date
     * @param toDate optional inclusive end date
     * @return totals, savings rate, monthly averages, monthly series and category mix
     */
    PeriodFinancialSummaryResponse getPeriodSummary(LocalDate fromDate, LocalDate toDate);
}
