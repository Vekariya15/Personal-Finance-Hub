package com.personalfinancehub.controller;

import com.personalfinancehub.dto.FinancialTransactionResponse;
import com.personalfinancehub.dto.MonthlyFinancialSummaryResponse;
import com.personalfinancehub.dto.SaveFinancialTransactionRequest;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.TransactionType;
import com.personalfinancehub.service.FinancialTransactionService;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/financial-transactions")
public class FinancialTransactionController {

    private final FinancialTransactionService transactionService;

    public FinancialTransactionController(
            FinancialTransactionService transactionService) {

        this.transactionService = transactionService;
    }

    // --------------------------------------------------
    // GET ALL TRANSACTIONS
    // --------------------------------------------------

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

        List<FinancialTransactionResponse> transactions =
                transactionService.getTransactions(
                        type,
                        category,
                        fromDate,
                        toDate
                );

        return ResponseEntity.ok(transactions);
    }

    // --------------------------------------------------
    // GET TRANSACTION BY ID
    // --------------------------------------------------

    @GetMapping("/{id}")
    public ResponseEntity<FinancialTransactionResponse> getTransactionById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                transactionService.getTransactionById(id)
        );
    }

    // --------------------------------------------------
    // CREATE TRANSACTION
    // --------------------------------------------------

    @PostMapping
    public ResponseEntity<FinancialTransactionResponse> createTransaction(
            @Valid @RequestBody
            SaveFinancialTransactionRequest request) {

        FinancialTransactionResponse response =
                transactionService.createTransaction(request);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();

        return ResponseEntity
                .created(location)
                .body(response);
    }

    // --------------------------------------------------
    // UPDATE TRANSACTION
    // --------------------------------------------------

    @PutMapping("/{id}")
    public ResponseEntity<FinancialTransactionResponse> updateTransaction(
            @PathVariable Long id,
            @Valid @RequestBody
            SaveFinancialTransactionRequest request) {

        FinancialTransactionResponse response =
                transactionService.updateTransaction(id, request);

        return ResponseEntity.ok(response);
    }

    // --------------------------------------------------
    // DELETE TRANSACTION
    // --------------------------------------------------

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTransaction(
            @PathVariable Long id) {

        transactionService.deleteTransaction(id);

        return ResponseEntity.noContent().build();
    }

    // --------------------------------------------------
    // GET INCOME / EXPENSE CATEGORIES
    // --------------------------------------------------

    @GetMapping("/categories")
    public ResponseEntity<List<FinancialCategory>> getCategories(
            @RequestParam TransactionType type) {

        return ResponseEntity.ok(
                transactionService.getCategories(type)
        );
    }

    // --------------------------------------------------
    // GET MONTHLY SUMMARY
    // --------------------------------------------------

    @GetMapping("/summary/monthly")
    public ResponseEntity<MonthlyFinancialSummaryResponse> getMonthlySummary(

            @RequestParam int year,

            @RequestParam int month) {

        return ResponseEntity.ok(
                transactionService.getMonthlySummary(year, month)
        );
    }
}