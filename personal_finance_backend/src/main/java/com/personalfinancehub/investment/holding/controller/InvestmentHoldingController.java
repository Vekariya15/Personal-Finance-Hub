package com.personalfinancehub.investment.holding.controller;

import com.personalfinancehub.investment.holding.dto.HoldingSnapshotResponse;
import com.personalfinancehub.investment.holding.dto.HoldingResponse;
import com.personalfinancehub.investment.holding.dto.InvestmentDashboardResponse;
import com.personalfinancehub.investment.holding.dto.ManualHoldingRequest;
import com.personalfinancehub.investment.holding.dto.ManualHoldingsRequest;
import com.personalfinancehub.investment.holding.service.InvestmentHoldingService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for consolidated holdings and snapshot history.
 */
@RestController
@RequestMapping("/api/v1/investments")
public class InvestmentHoldingController {

    private final InvestmentHoldingService holdingService;

    public InvestmentHoldingController(InvestmentHoldingService holdingService) {
        this.holdingService = holdingService;
    }

    @GetMapping("/holdings")
    public ResponseEntity<InvestmentDashboardResponse> getDashboard(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) Long accountId) {
        return ResponseEntity.ok(holdingService.getDashboard(platform, accountId));
    }

    @PostMapping("/holdings/refresh-market-values")
    public ResponseEntity<InvestmentDashboardResponse> refreshMarketValues(
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) Long accountId) {
        return ResponseEntity.ok(holdingService.refreshMarketValues(platform, accountId));
    }

    @GetMapping("/history")
    public List<com.personalfinancehub.investment.holding.dto.PortfolioHistoryPoint> getPortfolioHistory(
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
            java.time.LocalDate fromDate,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
            java.time.LocalDate toDate) {
        return holdingService.getPortfolioHistory(fromDate, toDate);
    }

    @GetMapping("/snapshots")
    public ResponseEntity<List<HoldingSnapshotResponse>> getSnapshots(
            @RequestParam(required = false) Long accountId) {
        return ResponseEntity.ok(holdingService.getSnapshots(accountId));
    }

    @GetMapping("/snapshots/{snapshotId}/holdings")
    public ResponseEntity<List<HoldingResponse>> getSnapshotHoldings(
            @PathVariable Long snapshotId) {
        return ResponseEntity.ok(holdingService.getSnapshotHoldings(snapshotId));
    }

    @PostMapping("/accounts/{accountId}/holdings")
    public ResponseEntity<HoldingSnapshotResponse> addManualHoldings(
            @PathVariable Long accountId,
            @Valid @RequestBody ManualHoldingsRequest request) {
        return ResponseEntity.ok(holdingService.addManualHoldings(accountId, request));
    }

    @PutMapping("/holdings/{holdingId}")
    public ResponseEntity<HoldingSnapshotResponse> updateHolding(
            @PathVariable Long holdingId,
            @Valid @RequestBody ManualHoldingRequest request) {
        return ResponseEntity.ok(holdingService.updateHolding(holdingId, request));
    }

    @DeleteMapping("/holdings/{holdingId}")
    public ResponseEntity<Void> deleteHolding(@PathVariable Long holdingId) {
        holdingService.deleteHolding(holdingId);
        return ResponseEntity.noContent().build();
    }
}
