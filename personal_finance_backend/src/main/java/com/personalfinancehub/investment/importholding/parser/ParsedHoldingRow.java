package com.personalfinancehub.investment.importholding.parser;

import java.math.BigDecimal;
import java.util.List;

/**
 * Normalized holdings data extracted from one source row.
 */
public record ParsedHoldingRow(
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
        List<String> errors
) {
    public boolean isValid() {
        return errors.isEmpty();
    }
}
