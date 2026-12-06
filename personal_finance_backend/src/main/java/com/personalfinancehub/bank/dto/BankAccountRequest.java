package com.personalfinancehub.bank.dto;

import com.personalfinancehub.bank.domain.BankAccountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record BankAccountRequest(
        @NotBlank @Size(max = 40) String bankName,
        @NotBlank @Size(max = 40) String accountName,
        @Size(max = 4) String lastFourDigits,
        @NotNull BankAccountType accountType,
        @NotNull @DecimalMin("0") @Digits(integer = 17, fraction = 2)
        BigDecimal openingBalance,
        @DecimalMin("0") @Digits(integer = 3, fraction = 2) BigDecimal annualInterestRate,
        LocalDate maturityDate) {
}
