package com.personalfinancehub.investment.importholding.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Preview of one parsed holdings row and its validation messages.
 */
public record HoldingImportRowResponse(
        Long id,
        int sourceRowNumber,
        String symbol,
        String assetName,
        String exchange,
        String market,
        BigDecimal quantity,
        BigDecimal averagePrice,
        BigDecimal investedAmount,
        BigDecimal marketValue,
        String currencyCode,
        boolean valid,
        List<String> errors
) {
}
