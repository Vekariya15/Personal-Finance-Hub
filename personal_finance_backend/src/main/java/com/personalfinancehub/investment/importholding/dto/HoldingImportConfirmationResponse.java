package com.personalfinancehub.investment.importholding.dto;

import java.time.LocalDate;

/**
 * Result of confirming a staged holdings import.
 */
public record HoldingImportConfirmationResponse(
        Long importId,
        Long snapshotId,
        Long accountId,
        String accountName,
        LocalDate snapshotDate,
        int importedPositions,
        int skippedRows
) {
}
