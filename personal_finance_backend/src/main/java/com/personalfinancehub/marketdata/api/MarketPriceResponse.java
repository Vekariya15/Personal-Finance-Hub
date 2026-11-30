package com.personalfinancehub.marketdata.api;

import com.personalfinancehub.marketdata.domain.MarketPrice;
import com.personalfinancehub.marketdata.domain.PriceSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MarketPriceResponse(
        UUID id,
        UUID assetId,
        Instant asOf,
        BigDecimal price,
        String currency,
        PriceSource source,
        Instant createdAt) {

    public static MarketPriceResponse from(MarketPrice marketPrice) {
        return new MarketPriceResponse(
                marketPrice.getId(),
                marketPrice.getAssetId(),
                marketPrice.getAsOf(),
                marketPrice.getPrice(),
                marketPrice.getCurrency(),
                marketPrice.getSource(),
                marketPrice.getCreatedAt());
    }
}
