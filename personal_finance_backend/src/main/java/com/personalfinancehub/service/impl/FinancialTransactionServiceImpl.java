package com.personalfinancehub.service.impl;

import com.personalfinancehub.common.exception.ResourceNotFoundException;

import com.personalfinancehub.dto.FinancialTransactionResponse;
import com.personalfinancehub.dto.MonthlyFinancialSummaryResponse;
import com.personalfinancehub.dto.PeriodFinancialSummaryResponse;
import com.personalfinancehub.dto.SaveFinancialTransactionRequest;
import com.personalfinancehub.entity.FinancialTransaction;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.TransactionType;
import com.personalfinancehub.mapper.FinancialTransactionMapper;
import com.personalfinancehub.repository.FinancialTransactionRepository;
import com.personalfinancehub.service.FinancialTransactionService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

/**
 * Implements transaction validation, persistence, and summary calculations.
 */
@Service
@Transactional(readOnly = true)
public class FinancialTransactionServiceImpl
        implements FinancialTransactionService {

    private static final Logger logger =
            LoggerFactory.getLogger(FinancialTransactionServiceImpl.class);

    private final FinancialTransactionRepository transactionRepository;

    private final FinancialTransactionMapper transactionMapper;

    /**
     * Creates the service with its persistence and mapping dependencies.
     *
     * @param transactionRepository transaction persistence operations
     * @param transactionMapper entity and response mapper
     */
    public FinancialTransactionServiceImpl(
            FinancialTransactionRepository transactionRepository,
            FinancialTransactionMapper transactionMapper) {

        this.transactionRepository = transactionRepository;
        this.transactionMapper = transactionMapper;
    }

    /**
     * Retrieves active transactions matching the supplied optional filters.
     *
     * @param type optional transaction type
     * @param category optional transaction category
     * @param fromDate optional inclusive start date
     * @param toDate optional inclusive end date
     * @return matching transactions ordered by date and identifier descending
     */
    @Override
    public List<FinancialTransactionResponse> getTransactions(
            TransactionType type,
            FinancialCategory category,
            LocalDate fromDate,
            LocalDate toDate) {

        logger.debug("Loading transactions with the supplied filters");
        validateDateRange(fromDate, toDate);

        Specification<FinancialTransaction> specification =
                (root, query, criteriaBuilder) -> {
                    List<jakarta.persistence.criteria.Predicate> predicates =
                            new ArrayList<>();

                    predicates.add(criteriaBuilder.isFalse(root.get("deleted")));
                    if (type != null) {
                        predicates.add(criteriaBuilder.equal(
                                root.get("transactionType"), type));
                    }
                    if (category != null) {
                        predicates.add(criteriaBuilder.equal(
                                root.get("category"), category));
                    }
                    if (fromDate != null) {
                        predicates.add(criteriaBuilder.greaterThanOrEqualTo(
                                root.get("transactionDate"), fromDate));
                    }
                    if (toDate != null) {
                        predicates.add(criteriaBuilder.lessThanOrEqualTo(
                                root.get("transactionDate"), toDate));
                    }
                    return criteriaBuilder.and(
                            predicates.toArray(
                                    jakarta.persistence.criteria.Predicate[]::new));
                };

        List<FinancialTransactionResponse> transactions =
                transactionRepository.findAll(
                                specification,
                                Sort.by(
                                        Sort.Order.desc("transactionDate"),
                                        Sort.Order.desc("id")))
                .stream()
                .map(transactionMapper::toResponse)
                .toList();
        logger.debug("Loaded {} matching transactions", transactions.size());
        return transactions;
    }

    /**
     * Retrieves one active transaction by its identifier.
     *
     * @param id transaction identifier
     * @return the matching transaction response
     */
    @Override
    public FinancialTransactionResponse getTransactionById(Long id) {
        logger.debug("Loading financial transaction id={}", id);
        FinancialTransaction transaction = findActiveTransaction(id);
        return transactionMapper.toResponse(transaction);
    }

    /**
     * Validates and persists a new transaction.
     *
     * @param request transaction data
     * @return the created transaction response
     */
    @Override
    @Transactional
    public FinancialTransactionResponse createTransaction(
            SaveFinancialTransactionRequest request) {

        logger.debug("Creating financial transaction");
        validateTransactionRequest(request);

        FinancialTransaction transaction =
                transactionMapper.toEntity(request);

        FinancialTransaction savedTransaction =
                transactionRepository.save(transaction);

        logger.info("Created financial transaction id={}", savedTransaction.getId());
        return transactionMapper.toResponse(savedTransaction);
    }

    /**
     * Validates and updates an existing active transaction.
     *
     * @param id transaction identifier
     * @param request replacement transaction data
     * @return the updated transaction response
     */
    @Override
    @Transactional
    public FinancialTransactionResponse updateTransaction(
            Long id,
            SaveFinancialTransactionRequest request) {

        logger.debug("Updating financial transaction id={}", id);
        validateTransactionRequest(request);

        FinancialTransaction existingTransaction =
                findActiveTransaction(id);

        transactionMapper.updateEntity(
                request,
                existingTransaction
        );

        FinancialTransaction updatedTransaction =
                transactionRepository.save(existingTransaction);

        logger.info("Updated financial transaction id={}", id);
        return transactionMapper.toResponse(updatedTransaction);
    }

    /**
     * Soft-deletes an active transaction without removing its database record.
     *
     * @param id transaction identifier
     */
    @Override
    @Transactional
    public void deleteTransaction(Long id) {
        logger.debug("Soft-deleting financial transaction id={}", id);
        FinancialTransaction transaction = findActiveTransaction(id);

        transaction.setDeleted(true);
        transactionRepository.save(transaction);
        logger.info("Soft-deleted financial transaction id={}", id);
    }

    /**
     * Calculates income, expenses, savings, and transaction counts for a month.
     *
     * @param year summary year
     * @param month summary month, from 1 through 12
     * @return monthly totals and matching transactions
     */
    @Override
    public MonthlyFinancialSummaryResponse getMonthlySummary(
            int year,
            int month) {

        logger.debug("Calculating monthly summary for {}-{}", year, month);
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

        MonthlyFinancialSummaryResponse summary =
                new MonthlyFinancialSummaryResponse(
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
        logger.debug("Calculated monthly summary for {}-{}", year, month);
        return summary;
    }

    /**
     * Calculates cash-flow KPIs for an optional inclusive date range.
     *
     * @param fromDate optional inclusive start date
     * @param toDate optional inclusive end date
     * @return period totals, savings rate, averages, monthly series and category mix
     */
    @Override
    public PeriodFinancialSummaryResponse getPeriodSummary(
            LocalDate fromDate,
            LocalDate toDate) {

        validateDateRange(fromDate, toDate);
        List<FinancialTransaction> transactions = transactionRepository.findAll(
                activeInRange(fromDate, toDate),
                Sort.by(Sort.Order.asc("transactionDate"), Sort.Order.asc("id")));

        LocalDate effectiveFrom = fromDate != null ? fromDate
                : transactions.isEmpty() ? null : transactions.get(0).getTransactionDate();
        LocalDate effectiveTo = toDate != null ? toDate
                : transactions.isEmpty() ? null
                : transactions.get(transactions.size() - 1).getTransactionDate();

        Map<YearMonth, BigDecimal[]> monthly = new LinkedHashMap<>();
        if (effectiveFrom != null && effectiveTo != null) {
            for (YearMonth month = YearMonth.from(effectiveFrom);
                    !month.isAfter(YearMonth.from(effectiveTo));
                    month = month.plusMonths(1)) {
                monthly.put(month, new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO});
            }
        }

        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;
        long incomeCount = 0;
        long expenseCount = 0;
        Map<FinancialCategory, BigDecimal> incomeByCategory = new EnumMap<>(FinancialCategory.class);
        Map<FinancialCategory, BigDecimal> expenseByCategory = new EnumMap<>(FinancialCategory.class);
        Map<FinancialCategory, Long> countByCategory = new EnumMap<>(FinancialCategory.class);
        for (FinancialTransaction transaction : transactions) {
            boolean isIncome = transaction.getTransactionType() == TransactionType.INCOME;
            BigDecimal amount = transaction.getAmount();
            if (isIncome) {
                income = income.add(amount);
                incomeCount++;
                incomeByCategory.merge(transaction.getCategory(), amount, BigDecimal::add);
            } else {
                expense = expense.add(amount);
                expenseCount++;
                expenseByCategory.merge(transaction.getCategory(), amount, BigDecimal::add);
            }
            countByCategory.merge(transaction.getCategory(), 1L, Long::sum);
            BigDecimal[] bucket = monthly.get(YearMonth.from(transaction.getTransactionDate()));
            if (bucket != null) {
                bucket[isIncome ? 0 : 1] = bucket[isIncome ? 0 : 1].add(amount);
            }
        }

        BigDecimal net = income.subtract(expense);
        int monthCount = monthly.size();
        // Averages use only calendar months the range covers completely, so a
        // month-to-date period does not drag the monthly average down.
        int fullMonths = 0;
        BigDecimal fullMonthIncome = BigDecimal.ZERO;
        BigDecimal fullMonthExpense = BigDecimal.ZERO;
        for (Map.Entry<YearMonth, BigDecimal[]> entry : monthly.entrySet()) {
            if (!entry.getKey().atDay(1).isBefore(effectiveFrom)
                    && !entry.getKey().atEndOfMonth().isAfter(effectiveTo)) {
                fullMonths++;
                fullMonthIncome = fullMonthIncome.add(entry.getValue()[0]);
                fullMonthExpense = fullMonthExpense.add(entry.getValue()[1]);
            }
        }
        String savingsRate = income.signum() == 0 ? null : formatAmount(percentage(net, income));
        List<PeriodFinancialSummaryResponse.MonthlyCashFlow> months = monthly.entrySet().stream()
                .map(entry -> new PeriodFinancialSummaryResponse.MonthlyCashFlow(
                        entry.getKey().toString(),
                        formatAmount(entry.getValue()[0]),
                        formatAmount(entry.getValue()[1]),
                        formatAmount(entry.getValue()[0].subtract(entry.getValue()[1]))))
                .toList();

        return new PeriodFinancialSummaryResponse(
                effectiveFrom,
                effectiveTo,
                formatAmount(income),
                formatAmount(expense),
                formatAmount(net),
                savingsRate,
                incomeCount,
                expenseCount,
                monthCount,
                fullMonths,
                fullMonths == 0 ? null : formatAmount(fullMonthIncome.divide(
                        BigDecimal.valueOf(fullMonths), 2, RoundingMode.HALF_UP)),
                fullMonths == 0 ? null : formatAmount(fullMonthExpense.divide(
                        BigDecimal.valueOf(fullMonths), 2, RoundingMode.HALF_UP)),
                months,
                categoryTotals(incomeByCategory, countByCategory, income),
                categoryTotals(expenseByCategory, countByCategory, expense));
    }

    private static List<PeriodFinancialSummaryResponse.CategoryTotal> categoryTotals(
            Map<FinancialCategory, BigDecimal> totals,
            Map<FinancialCategory, Long> counts,
            BigDecimal grandTotal) {
        return totals.entrySet().stream()
                .sorted(Map.Entry.<FinancialCategory, BigDecimal>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(entry -> new PeriodFinancialSummaryResponse.CategoryTotal(
                        entry.getKey(),
                        entry.getValue().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                        counts.getOrDefault(entry.getKey(), 0L),
                        percentage(entry.getValue(), grandTotal)
                                .setScale(2, RoundingMode.HALF_UP).toPlainString()))
                .toList();
    }

    private static BigDecimal percentage(BigDecimal part, BigDecimal whole) {
        return part.multiply(BigDecimal.valueOf(100))
                .divide(whole, 2, RoundingMode.HALF_UP);
    }

    private static Specification<FinancialTransaction> activeInRange(
            LocalDate fromDate, LocalDate toDate) {
        return (root, query, criteriaBuilder) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.isFalse(root.get("deleted")));
            if (fromDate != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(
                        root.get("transactionDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(
                        root.get("transactionDate"), toDate));
            }
            return criteriaBuilder.and(
                    predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }

    /**
     * Returns categories associated with the requested transaction type.
     *
     * @param type transaction type
     * @return categories available for that type
     * @throws IllegalArgumentException if the type is missing
     */
    @Override
    public List<FinancialCategory> getCategories(
            TransactionType type) {

        logger.debug("Loading categories for transaction type={}", type);
        if (type == null) {
            throw new IllegalArgumentException(
                    "Transaction type is required"
            );
        }

        List<FinancialCategory> categories = Arrays.stream(FinancialCategory.values())
                .filter(category ->
                        category.getTransactionType() == type
                )
                .toList();
        logger.debug("Loaded {} categories for transaction type={}",
                categories.size(), type);
        return categories;
    }

    /**
     * Finds an active transaction after validating its identifier.
     *
     * @param id transaction identifier
     * @return the active transaction
     * @throws IllegalArgumentException if the identifier is not positive
     * @throws ResourceNotFoundException if no active transaction exists
     */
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

    /**
     * Checks required fields, category ownership, and monetary precision.
     *
     * @param request transaction data to validate
     * @throws IllegalArgumentException if the request is invalid
     */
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

    /**
     * Ensures a supplied inclusive date range is chronologically valid.
     *
     * @param fromDate optional range start
     * @param toDate optional range end
     * @throws IllegalArgumentException if the start is after the end
     */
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

    /**
     * Formats a monetary amount with two decimal places.
     *
     * @param amount amount to format
     * @return plain decimal representation with two fractional digits
     */
    private String formatAmount(BigDecimal amount) {

        return amount
                .setScale(2, RoundingMode.HALF_UP)
                .toPlainString();
    }
}