package com.personalfinancehub.investment.price.domain;

/**
 * Outcome of a price lookup: a quote (fresh or stale) and/or the reason the latest lookup failed.
 */
public record QuoteResult(StockQuote quote, PriceStatus status, String message) {

    public static QuoteResult quoted(StockQuote quote) {
        return new QuoteResult(quote, PriceStatus.QUOTED, null);
    }

    public static QuoteResult stale(StockQuote quote, String message) {
        return new QuoteResult(quote, PriceStatus.STALE, message);
    }

    public static QuoteResult unavailable(String message) {
        return new QuoteResult(null, PriceStatus.UNAVAILABLE, message);
    }

    public boolean hasQuote() {
        return quote != null;
    }
}
