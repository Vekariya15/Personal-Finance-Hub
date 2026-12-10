package com.personalfinancehub.investment.price.domain;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One price reported by a provider.
 *
 * @param price last traded price as reported
 * @param previousClose previous session close, when the provider gives it
 * @param currencyCode ISO currency of {@code price}
 * @param quoteTime when the provider says the price was traded; null if unknown
 * @param fetchedAt when this application received it
 * @param provider display name of the source
 * @param latency how current the provider's quotes are
 * @param marketOpen whether the exchange session was open when fetched; null if unknown
 */
public record StockQuote(
        QuoteKey key,
        BigDecimal price,
        BigDecimal previousClose,
        String currencyCode,
        Instant quoteTime,
        Instant fetchedAt,
        String provider,
        PriceLatency latency,
        Boolean marketOpen) {
}
