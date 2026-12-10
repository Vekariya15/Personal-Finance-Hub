package com.personalfinancehub.repository;

import com.personalfinancehub.entity.FinancialTransaction;
import com.personalfinancehub.enums.TransactionType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;

/**
 * Provides persistence operations for financial transactions.
 */
public interface FinancialTransactionRepository
        extends JpaRepository<FinancialTransaction, Long>,
        JpaSpecificationExecutor<FinancialTransaction> {

    /**
     * Finds a transaction by its identifier if it has not been soft-deleted.
     *
     * @param id transaction identifier
     * @return the active transaction, if present
     */
    Optional<FinancialTransaction> findByIdAndDeletedFalse(Long id);

    boolean existsByTransactionDateAndAmountAndDescriptionIgnoreCaseAndTransactionTypeAndAccountNameAndDeletedFalse(
            LocalDate transactionDate,
            BigDecimal amount,
            String description,
            TransactionType transactionType,
            String accountName);

    List<FinancialTransaction> findAllByAccountNameAndDeletedFalseOrderByTransactionDateDescIdDesc(
            String accountName);

    /**
     * Calculates the total amount for a transaction type within an inclusive
     * date range, excluding soft-deleted transactions.
     *
     * @param type      transaction type to total
     * @param startDate inclusive start date
     * @param endDate   inclusive end date
     * @return total amount, or zero when no matching transactions exist
     */
    @Query("""
            SELECT COALESCE(SUM(t.amount), 0)
            FROM FinancialTransaction t
            WHERE t.deleted = false
              AND t.transactionType = :type
              AND t.transactionDate BETWEEN :startDate AND :endDate
            """)
    BigDecimal calculateTotalAmount(
                    @Param("type") TransactionType type,
                    @Param("startDate") LocalDate startDate,
                    @Param("endDate") LocalDate endDate
    );

    /**
     * Totals active transactions of one type recorded against an account name.
     *
     * @param type        transaction type to total
     * @param accountName exact account name stored on the transactions
     * @return total amount, or zero when none match
     */
    @Query("""
            SELECT COALESCE(SUM(t.amount), 0)
            FROM FinancialTransaction t
            WHERE t.deleted = false
              AND t.transactionType = :type
              AND t.accountName = :accountName
            """)
    BigDecimal calculateAccountTotal(
                    @Param("type") TransactionType type,
                    @Param("accountName") String accountName
    );

    /**
     * Counts transactions of a given type within an inclusive date range.
     *
     * @param type      transaction type to count
     * @param startDate inclusive start date
     * @param endDate   inclusive end date
     * @return number of matching transactions
     */
    @Query("""
            SELECT COUNT(t)
            FROM FinancialTransaction t
            WHERE t.deleted = false
              AND t.transactionType = :type
              AND t.transactionDate BETWEEN :startDate AND :endDate
            """)
    long countTransactions(
                    @Param("type") TransactionType type,
                    @Param("startDate") LocalDate startDate,
                    @Param("endDate") LocalDate endDate
    );
}