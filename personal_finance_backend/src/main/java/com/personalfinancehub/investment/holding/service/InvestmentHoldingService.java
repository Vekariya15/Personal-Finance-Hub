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
}
