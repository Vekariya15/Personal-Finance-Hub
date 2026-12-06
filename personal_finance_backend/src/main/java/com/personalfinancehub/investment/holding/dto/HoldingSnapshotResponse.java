package com.personalfinancehub.investment.holding.dto;

import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Public metadata for an imported historical snapshot.
 */
public record HoldingSnapshotResponse(
        Long id,
        Long accountId,
        String accountName,
        BrokerCode platformCode,
        String platformName,
        LocalDate snapshotDate,
        Instant importedAt,
        String fileName,
        int positionCount
) {
}
