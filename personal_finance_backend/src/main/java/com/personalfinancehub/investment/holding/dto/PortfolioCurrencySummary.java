package com.personalfinancehub.investment.holding.dto;

import java.math.BigDecimal;

/**
 * Portfolio amounts grouped by currency; currencies are not converted.
 */
public record PortfolioCurrencySummary(
        String currencyCode,
        BigDecimal investedAmount,
        BigDecimal marketValue,
        long positionsWithInvestedAmount,
        long positionsWithMarketValue
) {
}
