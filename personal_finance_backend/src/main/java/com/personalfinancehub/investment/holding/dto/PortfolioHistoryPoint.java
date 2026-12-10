package com.personalfinancehub.investment.holding.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Portfolio value in one currency on one date: the sum, over active accounts, of each
 * account's latest snapshot on or before that date. Currencies are never converted.
 *
 * @param date valuation date
 * @param currencyCode currency of the amounts
 * @param investedAmount total cost basis, or {@code null} when no position reports one
 * @param marketValue total market value, or {@code null} when no position reports one
 * @param positions positions in this currency
 * @param positionsWithMarketValue positions that report a market value
 */
public record PortfolioHistoryPoint(
        LocalDate date,
        String currencyCode,
        BigDecimal investedAmount,
        BigDecimal marketValue,
        int positions,
        int positionsWithMarketValue
) {
}
