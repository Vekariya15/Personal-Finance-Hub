package com.personalfinancehub.investment.importholding.dto;

import com.personalfinancehub.investment.importholding.domain.ImportStatus;
import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.time.LocalDate;
import java.util.List;

/**
 * Import metadata and row-by-row validation results shown before confirmation.
 */
public record HoldingImportPreviewResponse(
        Long importId,
        Long accountId,
        String accountName,
        BrokerCode brokerCode,
        String brokerName,
        String fileName,
        LocalDate snapshotDate,
        int headerRowNumber,
        int totalRows,
        int validRows,
        int errorRows,
        ImportStatus status,
        List<HoldingImportRowResponse> rows
) {
}
