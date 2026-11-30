package com.personalfinancehub.repository;

import com.personalfinancehub.entity.FinancialTransaction;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.TransactionType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FinancialTransactionRepository
        extends JpaRepository<FinancialTransaction, Long> {

    Optional<FinancialTransaction> findByIdAndDeletedFalse(Long id);

    @Query("""
        SELECT t
        FROM FinancialTransaction t
        WHERE t.deleted = false
          AND (:type IS NULL OR t.transactionType = :type)
          AND (:category IS NULL OR t.category = :category)
          AND (:fromDate IS NULL OR t.transactionDate >= :fromDate)
          AND (:toDate IS NULL OR t.transactionDate <= :toDate)
        ORDER BY t.transactionDate DESC, t.id DESC
        """)
    List<FinancialTransaction> findFilteredTransactions(
            @Param("type") TransactionType type,
            @Param("category") FinancialCategory category,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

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