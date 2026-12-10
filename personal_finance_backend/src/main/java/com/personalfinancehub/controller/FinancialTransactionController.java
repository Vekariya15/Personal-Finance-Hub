package com.personalfinancehub.controller;

import com.personalfinancehub.dto.FinancialTransactionResponse;
import com.personalfinancehub.dto.MonthlyFinancialSummaryResponse;
import com.personalfinancehub.dto.PeriodFinancialSummaryResponse;
import com.personalfinancehub.dto.SaveFinancialTransactionRequest;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.TransactionType;
import com.personalfinancehub.service.FinancialTransactionService;

import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/**
 * Exposes the HTTP API for financial transaction operations.
 */
@RestController
@RequestMapping("/api/v1/financial-transactions")
public class FinancialTransactionController {

    private static final Logger logger =
            LoggerFactory.getLogger(FinancialTransactionController.class);

    private final FinancialTransactionService transactionService;

    /**
     * Creates the controller with its transaction service.
     *
     * @param transactionService transaction business operations
     */
    public FinancialTransactionController(
            FinancialTransactionService transactionService) {

        this.transactionService = transactionService;
    }

    /**
     * Lists transactions matching the optional query filters.
     *
     * @param type optional transaction type
     * @param category optional transaction category
     * @param fromDate optional inclusive start date
     * @param toDate optional inclusive end date
     * @return matching transaction responses
     */
    @GetMapping
    public ResponseEntity<List<FinancialTransactionResponse>> getTransactions(

            @RequestParam(required = false)
            TransactionType type,

            @RequestParam(required = false)
            FinancialCategory category,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate) {

        logger.debug("Received request to list financial transactions");
        List<FinancialTransactionResponse> transactions =
                transactionService.getTransactions(
                        type,
                        category,
                        fromDate,
                        toDate
                );

        logger.debug("Returning {} financial transactions", transactions.size());
        return ResponseEntity.ok(transactions);
    }

    /**
     * Retrieves one transaction by its identifier.
     *
     * @param id transaction identifier
     * @return the requested transaction
     */
    @GetMapping("/{id}")
    public ResponseEntity<FinancialTransactionResponse> getTransactionById(
            @PathVariable Long id) {

        logger.debug("Received request for financial transaction id={}", id);
        return ResponseEntity.ok(
                transactionService.getTransactionById(id)
        );
    }

    /**
     * Creates a transaction from a validated request body.
     *
     * @param request transaction data
     * @return created transaction and its resource location
     */
    @PostMapping
    public ResponseEntity<FinancialTransactionResponse> createTransaction(
            @Valid @RequestBody
            SaveFinancialTransactionRequest request) {

        logger.debug("Received request to create a financial transaction");
        FinancialTransactionResponse response =
                transactionService.createTransaction(request);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();

        logger.info("Created financial transaction through API id={}", response.id());
        return ResponseEntity
                .created(location)
                .body(response);
    }

    /**
     * Replaces an existing transaction with validated request data.
     *
     * @param id transaction identifier
     * @param request replacement transaction data
     * @return updated transaction
     */
    @PutMapping("/{id}")
    public ResponseEntity<FinancialTransactionResponse> updateTransaction(
            @PathVariable Long id,
            @Valid @RequestBody
            SaveFinancialTransactionRequest request) {

        logger.debug("Received request to update financial transaction id={}", id);
        FinancialTransactionResponse response =
                transactionService.updateTransaction(id, request);

        logger.info("Updated financial transaction through API id={}", id);
        return ResponseEntity.ok(response);
    }

    /**
     * Soft-deletes a transaction.
     *
     * @param id transaction identifier
     * @return an empty 204 response after deletion
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTransaction(
            @PathVariable Long id) {

        logger.debug("Received request to delete financial transaction id={}", id);
        transactionService.deleteTransaction(id);

        logger.info("Deleted financial transaction through API id={}", id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Lists categories available for a transaction type.
     *
     * @param type transaction type
     * @return categories for the requested type
     */
    @GetMapping("/categories")
    public ResponseEntity<List<FinancialCategory>> getCategories(
            @RequestParam TransactionType type) {

        logger.debug("Received request for transaction categories");
        return ResponseEntity.ok(
                transactionService.getCategories(type)
        );
    }

    /**
     * Calculates summary totals for the requested calendar month.
     *
     * @param year summary year
     * @param month summary month, from 1 through 12
     * @return monthly financial summary
     */
    @GetMapping("/summary/monthly")
    public ResponseEntity<MonthlyFinancialSummaryResponse> getMonthlySummary(

            @RequestParam int year,

            @RequestParam int month) {

        logger.debug("Received request for monthly financial summary");
        return ResponseEntity.ok(
                transactionService.getMonthlySummary(year, month)
        );
    }

    /**
     * Calculates cash-flow KPIs for an optional inclusive date range.
     *
     * @param fromDate optional inclusive start date
     * @param toDate optional inclusive end date
     * @return period totals, savings rate, averages, monthly series and category mix
     */
    @GetMapping("/summary/period")
    public ResponseEntity<PeriodFinancialSummaryResponse> getPeriodSummary(

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate) {

        logger.debug("Received request for period financial summary");
        return ResponseEntity.ok(transactionService.getPeriodSummary(fromDate, toDate));
    }
}
