package com.personalfinancehub.investment.holding.service;

import com.personalfinancehub.investment.holding.dto.HoldingSnapshotResponse;
import com.personalfinancehub.investment.holding.dto.HoldingResponse;
import com.personalfinancehub.investment.holding.dto.InvestmentDashboardResponse;
import com.personalfinancehub.investment.holding.dto.ManualHoldingRequest;
import com.personalfinancehub.investment.holding.dto.ManualHoldingsRequest;
import java.util.List;

/**
 * Consolidated holdings and snapshot history operations.
 */
public interface InvestmentHoldingService {

    InvestmentDashboardResponse getDashboard(String platformCode, Long accountId);

    InvestmentDashboardResponse refreshMarketValues(String platformCode, Long accountId);

    List<HoldingSnapshotResponse> getSnapshots(Long accountId);

    List<HoldingResponse> getSnapshotHoldings(Long snapshotId);

    HoldingSnapshotResponse addManualHoldings(
            Long accountId,
            ManualHoldingsRequest request);

    HoldingSnapshotResponse updateHolding(Long holdingId, ManualHoldingRequest request);

    void deleteHolding(Long holdingId);

    /**
     * Values the portfolio at each month end in an inclusive range (the last point is
     * {@code toDate}), using every active account's latest snapshot on or before it.
     *
     * @param fromDate inclusive start
     * @param toDate inclusive end
     * @return points ordered by date then currency
     */
    List<com.personalfinancehub.investment.holding.dto.PortfolioHistoryPoint> getPortfolioHistory(
            java.time.LocalDate fromDate, java.time.LocalDate toDate);
}
