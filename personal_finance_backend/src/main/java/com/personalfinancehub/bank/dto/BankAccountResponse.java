package com.personalfinancehub.bank.dto;

import com.personalfinancehub.bank.domain.BankAccountType;
import java.math.BigDecimal;
import java.time.LocalDate;

public record BankAccountResponse(
        Long id,
        String bankName,
        String accountName,
        String lastFourDigits,
        String displayName,
        BankAccountType accountType,
        BigDecimal openingBalance,
        BigDecimal currentBalance,
        BigDecimal annualInterestRate,
        LocalDate maturityDate) {
}
