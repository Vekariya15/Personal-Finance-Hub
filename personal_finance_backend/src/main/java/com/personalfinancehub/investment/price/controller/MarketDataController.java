package com.personalfinancehub.investment.price.controller;

import com.personalfinancehub.investment.price.config.MarketDataProperties;
import com.personalfinancehub.investment.price.domain.PriceLatency;
import com.personalfinancehub.investment.price.service.MarketPriceService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tells the UI which price sources are active and how often to refresh.
 * Never returns API keys, only whether a provider is configured.
 */
@RestController
@RequestMapping("/api/v1/investments/market-data")
public class MarketDataController {

    private final MarketPriceService priceService;
    private final MarketDataProperties properties;

    public MarketDataController(MarketPriceService priceService, MarketDataProperties properties) {
        this.priceService = priceService;
        this.properties = properties;
    }

    @GetMapping("/status")
    public MarketDataStatus status() {
        List<ProviderStatus> providers = priceService.activeProviders().stream()
                .map(provider -> new ProviderStatus(
                        provider.id(),
                        provider.displayName(),
                        provider.latency(),
                        provider.latency().getLabel()))
                .toList();
        return new MarketDataStatus(
                priceService.isEnabled() && !providers.isEmpty(),
                properties.isEnabled() ? Math.max(0, properties.getAutoRefreshSeconds()) : 0,
                properties.getCacheTtl().toSeconds(),
                providers);
    }

    public record MarketDataStatus(
            boolean enabled,
            int autoRefreshSeconds,
            long cacheSeconds,
            List<ProviderStatus> providers) {
    }

    public record ProviderStatus(
            String id,
            String name,
            PriceLatency latency,
            String latencyLabel) {
    }
}
