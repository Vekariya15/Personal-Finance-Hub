package com.personalfinancehub.marketdata;

import com.personalfinancehub.common.money.CurrencyCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * SPI for quotes. MVP (M4) is a manual table implementation.
 * Domain code must not call vendor HTTP APIs directly.
 */
public interface MarketDataProvider {

    Optional<Quote> latest(UUID assetId, Instant asOf);

    List<Quote> history(UUID assetId, Instant from, Instant to);

    record Quote(UUID assetId, Instant asOf, BigDecimal price, CurrencyCode currency, String source) {}
}
