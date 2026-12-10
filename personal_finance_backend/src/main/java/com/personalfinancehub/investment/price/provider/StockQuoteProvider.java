package com.personalfinancehub.investment.price.provider;

import com.personalfinancehub.investment.price.domain.PriceLatency;
import com.personalfinancehub.investment.price.domain.QuoteKey;
import com.personalfinancehub.investment.price.domain.StockQuote;

/**
 * A source of stock quotes. Implementations must throw {@link QuoteUnavailableException}
 * (never return a zero or guessed price) when they cannot give a trustworthy quote.
 */
public interface StockQuoteProvider {

    /** Lower-case id used in {@code market-data.provider-order}. */
    String id();

    /** Name shown to users next to the price. */
    String displayName();

    PriceLatency latency();

    /** False when switched off or missing credentials. */
    boolean isConfigured();

    boolean supports(QuoteKey key);

    StockQuote fetch(QuoteKey key);
}
