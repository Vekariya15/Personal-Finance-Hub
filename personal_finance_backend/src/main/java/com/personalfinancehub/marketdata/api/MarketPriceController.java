package com.personalfinancehub.marketdata.api;

import com.personalfinancehub.marketdata.application.MarketPriceService;
import com.personalfinancehub.security.AppUserDetails;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/market-prices")
public class MarketPriceController {

    private final MarketPriceService marketPriceService;

    public MarketPriceController(MarketPriceService marketPriceService) {
        this.marketPriceService = marketPriceService;
    }

    @GetMapping
    public List<MarketPriceResponse> listPrices(
            @AuthenticationPrincipal AppUserDetails user,
            @RequestParam(required = false) UUID assetId) {
        return marketPriceService.listPrices(user.getId(), assetId).stream()
                .map(MarketPriceResponse::from)
                .toList();
    }

    @PutMapping
    public MarketPriceResponse upsertManualPrice(
            @AuthenticationPrincipal AppUserDetails user,
            @Valid @RequestBody UpsertMarketPriceRequest request) {
        return MarketPriceResponse.from(marketPriceService.upsertManualPrice(user.getId(), request));
    }
}
