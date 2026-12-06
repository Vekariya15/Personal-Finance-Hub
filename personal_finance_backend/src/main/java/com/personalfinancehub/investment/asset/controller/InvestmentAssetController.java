package com.personalfinancehub.investment.asset.controller;

import com.personalfinancehub.investment.asset.dto.InvestmentAssetRequest;
import com.personalfinancehub.investment.asset.dto.InvestmentAssetResponse;
import com.personalfinancehub.investment.asset.service.InvestmentAssetService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for supported stock assets.
 */
@RestController
@RequestMapping("/api/v1/investments/assets")
public class InvestmentAssetController {

    private final InvestmentAssetService assetService;

    public InvestmentAssetController(InvestmentAssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping
    public ResponseEntity<List<InvestmentAssetResponse>> getAssets(
            @RequestParam(required = false) String symbol) {
        return ResponseEntity.ok(assetService.getAssets(symbol));
    }

    @PostMapping
    public ResponseEntity<InvestmentAssetResponse> createAsset(
            @Valid @RequestBody InvestmentAssetRequest request) {
        return ResponseEntity.ok(assetService.createAsset(request));
    }
}
