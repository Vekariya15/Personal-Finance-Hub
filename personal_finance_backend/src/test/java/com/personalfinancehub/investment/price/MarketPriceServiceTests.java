package com.personalfinancehub.investment.price;

import static org.assertj.core.api.Assertions.assertThat;

import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.price.config.MarketDataProperties;
import com.personalfinancehub.investment.price.domain.PriceLatency;
import com.personalfinancehub.investment.price.domain.PriceStatus;
import com.personalfinancehub.investment.price.domain.QuoteKey;
import com.personalfinancehub.investment.price.domain.QuoteResult;
import com.personalfinancehub.investment.price.domain.StockQuote;
import com.personalfinancehub.investment.price.provider.MinuteRateLimiter;
import com.personalfinancehub.investment.price.provider.QuoteUnavailableException;
import com.personalfinancehub.investment.price.provider.StockQuoteProvider;
import com.personalfinancehub.investment.price.service.MarketPriceService;
import com.personalfinancehub.investment.price.service.ProfitLossCalculator;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class MarketPriceServiceTests {

    private static final QuoteKey TCS = new QuoteKey(InvestmentMarket.INDIA, "nse", " tcs ");
    private static final QuoteKey AAPL = new QuoteKey(InvestmentMarket.US, "NASDAQ", "AAPL");

    @Test
    void reusesCachedQuoteWithinTtlAndRefetchesAfter() {
        MutableClock clock = new MutableClock();
        FakeProvider provider = new FakeProvider("yahoo", clock);
        MarketPriceService service = service(clock, provider);

        assertThat(service.getQuote(TCS).status()).isEqualTo(PriceStatus.QUOTED);
        assertThat(service.getQuote(TCS).quote().price()).isEqualByComparingTo("100");
        assertThat(provider.calls.get()).isEqualTo(1);

        clock.advance(Duration.ofSeconds(61));
        provider.price = new BigDecimal("105");
        assertThat(service.getQuote(TCS).quote().price()).isEqualByComparingTo("105");
        assertThat(provider.calls.get()).isEqualTo(2);
    }

    @Test
    void servesLastGoodQuoteAsStaleWhenProviderFails() {
        MutableClock clock = new MutableClock();
        FakeProvider provider = new FakeProvider("yahoo", clock);
        MarketPriceService service = service(clock, provider);
        service.getQuote(TCS);

        clock.advance(Duration.ofMinutes(5));
        provider.failWith = "Yahoo Finance is rate limiting requests; try again shortly.";
        QuoteResult result = service.getQuote(TCS);

        assertThat(result.status()).isEqualTo(PriceStatus.STALE);
        assertThat(result.quote().price()).isEqualByComparingTo("100");
        assertThat(result.message()).contains("rate limiting");

        // The failure is remembered, so the provider is not hit again straight away.
        service.getQuote(TCS);
        assertThat(provider.calls.get()).isEqualTo(2);
    }

    @Test
    void reportsUnavailableWhenNoQuoteWasEverFetched() {
        MutableClock clock = new MutableClock();
        FakeProvider provider = new FakeProvider("yahoo", clock);
        provider.failWith = "Yahoo Finance does not recognise NSE:XYZ; check the symbol.";
        MarketPriceService service = service(clock, provider);

        QuoteResult result = service.getQuote(TCS);

        assertThat(result.hasQuote()).isFalse();
        assertThat(result.status()).isEqualTo(PriceStatus.UNAVAILABLE);
        assertThat(result.message()).contains("check the symbol");
    }

    @Test
    void fallsBackToNextProviderAndSkipsUnconfiguredOnes() {
        MutableClock clock = new MutableClock();
        FakeProvider finnhub = new FakeProvider("finnhub", clock);
        finnhub.configured = false;
        FakeProvider yahoo = new FakeProvider("yahoo", clock);
        MarketPriceService service = service(clock, finnhub, yahoo);

        Map<QuoteKey, QuoteResult> results = service.getQuotes(List.of(AAPL, TCS, AAPL));

        assertThat(results).hasSize(2);
        assertThat(results.get(AAPL).quote().provider()).isEqualTo("yahoo");
        assertThat(finnhub.calls.get()).isZero();
    }

    @Test
    void profitLossUsesInvestedAmountOrAveragePrice() {
        BigDecimal investment = ProfitLossCalculator.effectiveInvestment(
                null, new BigDecimal("10"), new BigDecimal("150.50"));
        assertThat(investment).isEqualByComparingTo("1505.00");

        BigDecimal value = ProfitLossCalculator.currentValue(new BigDecimal("180"), new BigDecimal("10"));
        BigDecimal pnl = ProfitLossCalculator.profitLoss(value, investment);
        assertThat(pnl).isEqualByComparingTo("295.00");
        assertThat(ProfitLossCalculator.profitLossPercent(pnl, investment)).isEqualByComparingTo("19.60");

        assertThat(ProfitLossCalculator.profitLoss(null, investment)).isNull();
        assertThat(ProfitLossCalculator.profitLossPercent(pnl, BigDecimal.ZERO)).isNull();
    }

    @Test
    void rateLimiterCapsCallsPerMinute() {
        MutableClock clock = new MutableClock();
        MinuteRateLimiter limiter = new MinuteRateLimiter(2, clock);
        assertThat(limiter.tryAcquire()).isTrue();
        assertThat(limiter.tryAcquire()).isTrue();
        assertThat(limiter.tryAcquire()).isFalse();
        clock.advance(Duration.ofSeconds(61));
        assertThat(limiter.tryAcquire()).isTrue();
    }

    @Test
    void quoteKeyNormalisesExchangeAndSymbol() {
        assertThat(TCS.exchange()).isEqualTo("NSE");
        assertThat(TCS.symbol()).isEqualTo("TCS");
        assertThat(TCS.expectedCurrency()).isEqualTo("INR");
    }

    private static MarketPriceService service(Clock clock, StockQuoteProvider... providers) {
        MarketDataProperties properties = new MarketDataProperties();
        return new MarketPriceService(properties, List.of(providers), clock);
    }

    private static final class FakeProvider implements StockQuoteProvider {
        private final String id;
        private final Clock clock;
        private final AtomicInteger calls = new AtomicInteger();
        private volatile BigDecimal price = new BigDecimal("100");
        private volatile String failWith;
        private volatile boolean configured = true;

        private FakeProvider(String id, Clock clock) {
            this.id = id;
            this.clock = clock;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public String displayName() {
            return id;
        }

        @Override
        public PriceLatency latency() {
            return PriceLatency.DELAYED;
        }

        @Override
        public boolean isConfigured() {
            return configured;
        }

        @Override
        public boolean supports(QuoteKey key) {
            return true;
        }

        @Override
        public StockQuote fetch(QuoteKey key) {
            calls.incrementAndGet();
            if (failWith != null) {
                throw new QuoteUnavailableException(failWith);
            }
            Instant now = clock.instant();
            return new StockQuote(key, price, null, key.expectedCurrency(), now, now, id,
                    latency(), null);
        }
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-10T05:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
