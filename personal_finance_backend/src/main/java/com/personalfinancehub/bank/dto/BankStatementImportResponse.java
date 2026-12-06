package com.personalfinancehub.bank.dto;

public record BankStatementImportResponse(int importedCount, int duplicateCount) {
}
