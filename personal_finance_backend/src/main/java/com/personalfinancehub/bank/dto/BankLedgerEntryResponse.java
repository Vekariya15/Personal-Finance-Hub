package com.personalfinancehub.bank.dto;

import com.personalfinancehub.bank.domain.BankLedgerEntryType;
import java.math.BigDecimal;
import java.time.LocalDate;

public record BankLedgerEntryResponse(
        Long id,
        BankLedgerEntryType entryType,
        LocalDate transactionDate,
        String description,
        BigDecimal amount,
        BigDecimal balance) {
}
