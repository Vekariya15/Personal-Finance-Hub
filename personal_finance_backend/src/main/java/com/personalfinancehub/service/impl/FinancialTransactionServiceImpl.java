package com.personalfinancehub.service.impl;

import com.personalfinancehub.common.exception.ResourceNotFoundException;

import com.personalfinancehub.dto.FinancialTransactionResponse;
import com.personalfinancehub.dto.MonthlyFinancialSummaryResponse;
import com.personalfinancehub.dto.SaveFinancialTransactionRequest;
import com.personalfinancehub.entity.FinancialTransaction;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.TransactionType;
import com.personalfinancehub.mapper.FinancialTransactionMapper;
import com.personalfinancehub.repository.FinancialTransactionRepository;
import com.personalfinancehub.service.FinancialTransactionService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.time.LocalDate;
import java.time.YearMonth;

import java.util.Arrays;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class FinancialTransactionServiceImpl
        implements FinancialTransactionService {

    private final FinancialTransactionRepository transactionRepository;

    private final FinancialTransactionMapper transactionMapper;

    public FinancialTransactionServiceImpl(
            FinancialTransactionRepository transactionRepository,
            FinancialTransactionMapper transactionMapper) {

        this.transactionRepository = transactionRepository;
        this.transactionMapper = transactionMapper;
    }

    // --------------------------------------------------
    // GET ALL TRANSACTIONS WITH FILTERS
    // --------------------------------------------------

    @Override
    public List<FinancialTransactionResponse> getTransactions(
            TransactionType type,
            FinancialCategory category,
            LocalDate fromDate,
            LocalDate toDate) {

        validateDateRange(fromDate, toDate);

        return transactionRepository.findFilteredTransactions(
                    type,
                    category,
                    fromDate,
                    toDate
                )
                .stream()
                .map(transactionMapper::toResponse)
                .toList();
    }

    // --------------------------------------------------
    // GET TRANSACTION BY ID
    // --------------------------------------------------

    @Override
    public FinancialTransactionResponse getTransactionById(Long id) {

        FinancialTransaction transaction = findActiveTransaction(id);

        return transactionMapper.toResponse(transaction);
    }

    // --------------------------------------------------
    // CREATE TRANSACTION
    // --------------------------------------------------

    @Override
    @Transactional
    public FinancialTransactionResponse createTransaction(
            SaveFinancialTransactionRequest request) {

        validateTransactionRequest(request);

        FinancialTransaction transaction =
                transactionMapper.toEntity(request);

        FinancialTransaction savedTransaction =
                transactionRepository.save(transaction);

        return transactionMapper.toResponse(savedTransaction);
    }

    // --------------------------------------------------
    // UPDATE TRANSACTION
    // --------------------------------------------------

    @Override
    @Transactional
    public FinancialTransactionResponse updateTransaction(
            Long id,
            SaveFinancialTransactionRequest request) {

        validateTransactionRequest(request);

        FinancialTransaction existingTransaction =
                findActiveTransaction(id);

        transactionMapper.updateEntity(
                request,
                existingTransaction
        );

        FinancialTransaction updatedTransaction =
                transactionRepository.save(existingTransaction);

        return transactionMapper.toResponse(updatedTransaction);
    }

    // --------------------------------------------------
    // DELETE TRANSACTION
    // --------------------------------------------------

    @Override
    @Transactional
    public void deleteTransaction(Long id) {

        FinancialTransaction transaction = findActiveTransaction(id);

        // Soft delete instead of permanently deleting financial data.
        transaction.setDeleted(true);

        transactionRepository.save(transaction);
    }

    // --------------------------------------------------
    // GET MONTHLY FINANCIAL SUMMARY
    // --------------------------------------------------

    @Override
    public MonthlyFinancialSummaryResponse getMonthlySummary(
            int year,
            int month) {

        YearMonth yearMonth = YearMonth.of(year, month);

        LocalDate startDate = yearMonth.atDay(1);

        LocalDate endDate = yearMonth.atEndOfMonth();

        BigDecimal income = transactionRepository.calculateTotalAmount(
                TransactionType.INCOME,
                startDate,
                endDate
        );

        BigDecimal expense = transactionRepository.calculateTotalAmount(
                TransactionType.EXPENSE,
                startDate,
                endDate
        );

        if (income == null) {
            income = BigDecimal.ZERO;
        }

        if (expense == null) {
            expense = BigDecimal.ZERO;
        }

        BigDecimal savings = income.subtract(expense);

        List<FinancialTransactionResponse> incomeTransactions =
                getTransactions(
                        TransactionType.INCOME,
                        null,
                        startDate,
                        endDate
                );

        List<FinancialTransactionResponse> expenseTransactions =
                getTransactions(
                        TransactionType.EXPENSE,
                        null,
                        startDate,
                        endDate
                );

        return new MonthlyFinancialSummaryResponse(
                year,
                month,
                formatAmount(income),
                formatAmount(expense),
                formatAmount(savings),
                incomeTransactions.size(),
                expenseTransactions.size(),
                incomeTransactions,
                expenseTransactions
        );
    }

    // --------------------------------------------------
    // GET CATEGORIES BY TRANSACTION TYPE
    // --------------------------------------------------

    @Override
    public List<FinancialCategory> getCategories(
            TransactionType type) {

        if (type == null) {
            throw new IllegalArgumentException(
                    "Transaction type is required"
            );
        }

        return Arrays.stream(FinancialCategory.values())
                .filter(category ->
                        category.getTransactionType() == type
                )
                .toList();
    }

    // --------------------------------------------------
    // PRIVATE HELPER METHODS
    // --------------------------------------------------

    private FinancialTransaction findActiveTransaction(Long id) {

        if (id == null || id <= 0) {
            throw new IllegalArgumentException(
                    "Invalid transaction ID"
            );
        }

        return transactionRepository
                .findByIdAndDeletedFalse(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Financial transaction not found with ID: " + id
                        )
                );
    }

    private void validateTransactionRequest(
            SaveFinancialTransactionRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Transaction request cannot be null"
            );
        }

        if (request.transactionType() == null ||
                request.category() == null) {

            throw new IllegalArgumentException(
                    "Transaction type and category are required"
            );
        }

        if (request.category().getTransactionType()
                != request.transactionType()) {

            throw new IllegalArgumentException(
                    "Selected category does not belong to transaction type "
                            + request.transactionType()
            );
        }

        if (request.amount() == null ||
                request.amount().compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Transaction amount must be greater than zero"
            );
        }

        try {
            request.amount().setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(
                    "Transaction amount cannot contain more than two decimal places"
            );
        }
    }

    private void validateDateRange(
            LocalDate fromDate,
            LocalDate toDate) {

        if (fromDate != null && toDate != null &&
                fromDate.isAfter(toDate)) {

            throw new IllegalArgumentException(
                    "From date cannot be after to date"
            );
        }
    }

    private String formatAmount(BigDecimal amount) {

        return amount
                .setScale(2, RoundingMode.HALF_UP)
                .toPlainString();
    }
}