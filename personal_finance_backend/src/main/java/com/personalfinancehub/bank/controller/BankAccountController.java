package com.personalfinancehub.bank.controller;

import com.personalfinancehub.bank.dto.BankAccountRequest;
import com.personalfinancehub.bank.dto.BankAccountResponse;
import com.personalfinancehub.bank.dto.BankLedgerEntryRequest;
import com.personalfinancehub.bank.dto.BankLedgerEntryResponse;
import com.personalfinancehub.bank.service.BankAccountService;
import com.personalfinancehub.dto.FinancialTransactionResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bank-accounts")
public class BankAccountController {

    private final BankAccountService service;

    public BankAccountController(BankAccountService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<BankAccountResponse>> getAccounts() {
        return ResponseEntity.ok(service.getAccounts());
    }

    @GetMapping("/{accountId}/transactions")
    public ResponseEntity<List<FinancialTransactionResponse>> getTransactions(
            @org.springframework.web.bind.annotation.PathVariable Long accountId) {
        return ResponseEntity.ok(service.getTransactions(accountId));
    }

    @GetMapping("/{accountId}/ledger")
    public ResponseEntity<List<BankLedgerEntryResponse>> getLedger(
            @org.springframework.web.bind.annotation.PathVariable Long accountId) {
        return ResponseEntity.ok(service.getLedgerEntries(accountId));
    }

    @PostMapping("/{accountId}/ledger")
    public ResponseEntity<BankLedgerEntryResponse> addLedgerEntry(
            @org.springframework.web.bind.annotation.PathVariable Long accountId,
            @Valid @RequestBody BankLedgerEntryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.addLedgerEntry(accountId, request));
    }

    @PostMapping
    public ResponseEntity<BankAccountResponse> createAccount(
            @Valid @RequestBody BankAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createAccount(request));
    }
}
