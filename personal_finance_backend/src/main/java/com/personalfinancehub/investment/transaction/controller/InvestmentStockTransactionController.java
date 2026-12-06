package com.personalfinancehub.investment.transaction.controller;

import com.personalfinancehub.investment.transaction.dto.StockTransactionRequest;
import com.personalfinancehub.investment.transaction.dto.StockTransactionResponse;
import com.personalfinancehub.investment.transaction.dto.StockTransactionsResponse;
import com.personalfinancehub.investment.transaction.service.InvestmentStockTransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/investments")
public class InvestmentStockTransactionController {

    private final InvestmentStockTransactionService transactionService;

    public InvestmentStockTransactionController(
            InvestmentStockTransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @GetMapping("/holdings/{holdingId}/transactions")
    public ResponseEntity<StockTransactionsResponse> getTransactions(
            @PathVariable Long holdingId) {
        return ResponseEntity.ok(transactionService.getTransactions(holdingId));
    }

    @PostMapping("/holdings/{holdingId}/transactions")
    public ResponseEntity<StockTransactionsResponse> addTransaction(
            @PathVariable Long holdingId,
            @Valid @RequestBody StockTransactionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.addTransaction(holdingId, request));
    }

    @PutMapping("/transactions/{transactionId}")
    public ResponseEntity<StockTransactionResponse> updateTransaction(
            @PathVariable Long transactionId,
            @Valid @RequestBody StockTransactionRequest request) {
        return ResponseEntity.ok(
                transactionService.updateTransaction(transactionId, request));
    }

    @DeleteMapping("/transactions/{transactionId}")
    public ResponseEntity<Void> deleteTransaction(@PathVariable Long transactionId) {
        transactionService.deleteTransaction(transactionId);
        return ResponseEntity.noContent().build();
    }
}
