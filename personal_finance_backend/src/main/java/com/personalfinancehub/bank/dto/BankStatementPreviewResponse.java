package com.personalfinancehub.bank.dto;

import java.util.List;

public record BankStatementPreviewResponse(
        String fileName, List<BankStatementPreviewRow> rows) {
}
