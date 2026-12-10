package com.personalfinancehub.investment.price.domain;

import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import java.util.Locale;
import java.util.Objects;

/**
 * A listed stock to price: market, exchange (NSE, BSE, NASDAQ, NYSE) and ticker symbol.
 */
public record QuoteKey(InvestmentMarket market, String exchange, String symbol) {

    public QuoteKey {
        Objects.requireNonNull(market, "market");
        if (exchange == null || exchange.isBlank() || symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("Exchange and symbol are required for a quote.");
        }
        exchange = exchange.trim().toUpperCase(Locale.ROOT);
        symbol = symbol.trim().toUpperCase(Locale.ROOT);
    }

    public String expectedCurrency() {
        return market == InvestmentMarket.INDIA ? "INR" : "USD";
    }

    @Override
    public String toString() {
        return exchange + ":" + symbol;
    }
}
