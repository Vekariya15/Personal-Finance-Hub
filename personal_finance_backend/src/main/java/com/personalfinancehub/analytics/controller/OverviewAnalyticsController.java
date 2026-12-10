package com.personalfinancehub.analytics.controller;

import com.personalfinancehub.analytics.dto.OverviewAnalyticsResponse;
import com.personalfinancehub.analytics.service.OverviewAnalyticsService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Exposes derived KPIs for the overview page. */
@RestController
@RequestMapping("/api/v1/analytics")
public class OverviewAnalyticsController {

    private final OverviewAnalyticsService analyticsService;

    public OverviewAnalyticsController(OverviewAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    /**
     * Calculates overview analytics for an inclusive period.
     *
     * @param fromDate inclusive start date
     * @param toDate inclusive end date
     * @return period comparison, spending mix, savings trend, net worth, SIP and mover KPIs
     */
    @GetMapping("/overview")
    public ResponseEntity<OverviewAnalyticsResponse> getOverview(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return ResponseEntity.ok(analyticsService.getOverview(fromDate, toDate));
    }
}
