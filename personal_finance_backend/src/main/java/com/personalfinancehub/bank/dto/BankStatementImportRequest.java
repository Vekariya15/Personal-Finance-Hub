package com.personalfinancehub.bank.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record BankStatementImportRequest(
        @NotNull Long bankAccountId,
        @NotEmpty @Size(max = 2000) List<@Valid BankStatementTransactionRequest> transactions) {
}
