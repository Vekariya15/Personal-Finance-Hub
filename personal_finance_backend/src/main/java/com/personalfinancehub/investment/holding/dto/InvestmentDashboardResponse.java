package com.personalfinancehub.investment.holding.dto;

import java.util.List;

/**
 * Consolidated latest-snapshot holdings and currency-separated totals.
 */
public record InvestmentDashboardResponse(
        int accountCount,
        int positionCount,
        List<PortfolioCurrencySummary> totalsByCurrency,
        List<HoldingResponse> holdings
) {
}
