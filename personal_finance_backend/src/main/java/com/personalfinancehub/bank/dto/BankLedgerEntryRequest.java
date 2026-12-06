package com.personalfinancehub.bank.dto;

import com.personalfinancehub.bank.domain.BankLedgerEntryType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record BankLedgerEntryRequest(
        @NotNull BankLedgerEntryType entryType,
        @NotNull LocalDate transactionDate,
        @NotBlank @Size(max = 180) String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
        BigDecimal amount) {
}
