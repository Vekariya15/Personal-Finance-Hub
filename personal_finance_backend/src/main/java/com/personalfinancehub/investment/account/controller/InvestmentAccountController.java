package com.personalfinancehub.investment.account.controller;

import com.personalfinancehub.investment.account.dto.InvestmentAccountRequest;
import com.personalfinancehub.investment.account.dto.InvestmentAccountResponse;
import com.personalfinancehub.investment.account.service.InvestmentAccountService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for managing investment accounts.
 */
@RestController
@RequestMapping("/api/v1/investments/accounts")
public class InvestmentAccountController {

    private final InvestmentAccountService accountService;

    public InvestmentAccountController(InvestmentAccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public ResponseEntity<List<InvestmentAccountResponse>> getAccounts(
            @RequestParam(required = false) String platform) {
        return ResponseEntity.ok(accountService.getAccounts(platform));
    }

    @PostMapping
    public ResponseEntity<InvestmentAccountResponse> createAccount(
            @Valid @RequestBody InvestmentAccountRequest request) {
        return ResponseEntity.ok(accountService.createAccount(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<InvestmentAccountResponse> updateAccount(
            @PathVariable Long id,
            @Valid @RequestBody InvestmentAccountRequest request) {
        return ResponseEntity.ok(accountService.updateAccount(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivateAccount(@PathVariable Long id) {
        accountService.deactivateAccount(id);
        return ResponseEntity.noContent().build();
    }
}
