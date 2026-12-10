package com.personalfinancehub.investment.price.provider;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.price.config.MarketDataProperties;
import com.personalfinancehub.investment.price.domain.PriceLatency;
import com.personalfinancehub.investment.price.domain.QuoteKey;
import com.personalfinancehub.investment.price.domain.StockQuote;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Quotes from Yahoo Finance's public chart endpoint. Covers NSE ({@code .NS}), BSE
 * ({@code .BO}) and US listings without an API key. The endpoint is unofficial and gives no
 * real-time guarantee, so quotes are labelled delayed and validated before use.
 */
@Component
public class YahooFinanceQuoteProvider implements StockQuoteProvider {

    private static final Set<String> US_EXCHANGES = Set.of("NASDAQ", "NYSE");

    private final MarketDataProperties.Yahoo settings;
    private final RestClient restClient;
    private final MinuteRateLimiter rateLimiter;
    private final Clock clock;

    public YahooFinanceQuoteProvider(MarketDataProperties properties, Clock marketDataClock) {
        this.settings = properties.getYahoo();
        this.clock = marketDataClock;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getRequestTimeout());
        requestFactory.setReadTimeout(properties.getRequestTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(settings.getBaseUrl())
                .requestFactory(requestFactory)
                .defaultHeader("User-Agent", "Mozilla/5.0 (compatible; PersonalFinanceHub/1.0)")
                .defaultHeader("Accept", "application/json")
                .build();
        this.rateLimiter = new MinuteRateLimiter(settings.getRequestsPerMinute(), marketDataClock);
    }

    @Override
    public String id() {
        return "yahoo";
    }

    @Override
    public String displayName() {
        return "Yahoo Finance";
    }

    @Override
    public PriceLatency latency() {
        return settings.getLatency();
    }

    @Override
    public boolean isConfigured() {
        return settings.isEnabled();
    }

    @Override
    public boolean supports(QuoteKey key) {
        return yahooSymbol(key) != null;
    }

    /** Maps an exchange listing to Yahoo's ticker, e.g. NSE:TCS → TCS.NS, NYSE:BRK.B → BRK-B. */
    static String yahooSymbol(QuoteKey key) {
        if (key.market() == InvestmentMarket.INDIA) {
            return switch (key.exchange()) {
                case "NSE" -> key.symbol() + ".NS";
                case "BSE" -> key.symbol() + ".BO";
                default -> null;
            };
        }
        return US_EXCHANGES.contains(key.exchange()) ? key.symbol().replace('.', '-') : null;
    }

    @Override
    public StockQuote fetch(QuoteKey key) {
        String ticker = yahooSymbol(key);
        if (ticker == null) {
            throw new QuoteUnavailableException(displayName() + " does not cover " + key + ".");
        }
        if (!rateLimiter.tryAcquire()) {
            throw new QuoteUnavailableException(displayName() + " request limit reached; try again shortly.");
        }
        ChartResponse response;
        try {
            response = restClient.get()
                    .uri(builder -> builder
                            .path("/v8/finance/chart/{ticker}")
                            .queryParam("range", "1d")
                            .queryParam("interval", "1d")
                            .build(ticker))
                    .retrieve()
                    .body(ChartResponse.class);
        } catch (RestClientResponseException exception) {
            throw new QuoteUnavailableException(describeStatus(key, exception.getStatusCode()), exception);
        } catch (RestClientException exception) {
            throw new QuoteUnavailableException(
                    displayName() + " could not be reached for " + key + ".", exception);
        }
        Meta meta = response == null || response.chart() == null
                || response.chart().result() == null || response.chart().result().isEmpty()
                ? null
                : response.chart().result().get(0).meta();
        if (meta == null || meta.regularMarketPrice() == null
                || meta.regularMarketPrice().signum() <= 0) {
            throw new QuoteUnavailableException(displayName() + " returned no price for " + key + ".");
        }
        String currency = meta.currency() == null ? null : meta.currency().toUpperCase(Locale.ROOT);
        if (!key.expectedCurrency().equals(currency)) {
            throw new QuoteUnavailableException(displayName() + " priced " + key + " in "
                    + (currency == null ? "an unknown currency" : currency)
                    + ", expected " + key.expectedCurrency() + "; check the symbol.");
        }
        Instant now = clock.instant();
        return new StockQuote(
                key,
                meta.regularMarketPrice(),
                meta.chartPreviousClose(),
                currency,
                meta.regularMarketTime() == null ? null : Instant.ofEpochSecond(meta.regularMarketTime()),
                now,
                displayName(),
                latency(),
                isOpen(meta.currentTradingPeriod(), now));
    }

    private String describeStatus(QuoteKey key, HttpStatusCode status) {
        if (status.value() == 404) {
            return displayName() + " does not recognise " + key + "; check the symbol.";
        }
        if (status.value() == 429) {
            return displayName() + " is rate limiting requests; try again shortly.";
        }
        return displayName() + " returned HTTP " + status.value() + " for " + key + ".";
    }

    private static Boolean isOpen(TradingPeriods periods, Instant now) {
        if (periods == null || periods.regular() == null
                || periods.regular().start() == null || periods.regular().end() == null) {
            return null;
        }
        long seconds = now.getEpochSecond();
        return seconds >= periods.regular().start() && seconds < periods.regular().end();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChartResponse(Chart chart) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Chart(List<ChartResult> result) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChartResult(Meta meta) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Meta(
            String currency,
            String symbol,
            BigDecimal regularMarketPrice,
            BigDecimal chartPreviousClose,
            Long regularMarketTime,
            TradingPeriods currentTradingPeriod) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TradingPeriods(Period regular) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Period(Long start, Long end) {
    }
}
