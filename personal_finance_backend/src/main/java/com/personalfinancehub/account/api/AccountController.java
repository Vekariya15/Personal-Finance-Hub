package com.personalfinancehub.account.api;

import com.personalfinancehub.account.application.InvestmentAccountService;
import com.personalfinancehub.security.AppUserDetails;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final InvestmentAccountService accountService;

    public AccountController(InvestmentAccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public List<AccountResponse> listAccounts(@AuthenticationPrincipal AppUserDetails user) {
        return accountService.listByUser(user.getId()).stream()
                .map(AccountResponse::from)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse createAccount(
            @AuthenticationPrincipal AppUserDetails user,
            @Valid @RequestBody CreateAccountRequest request) {
        return AccountResponse.from(accountService.create(user.getId(), request));
    }

    @PatchMapping("/{accountId}")
    public AccountResponse updateAccount(
            @AuthenticationPrincipal AppUserDetails user,
            @PathVariable UUID accountId,
            @Valid @RequestBody UpdateAccountRequest request) {
        return AccountResponse.from(accountService.update(user.getId(), accountId, request));
    }
}
