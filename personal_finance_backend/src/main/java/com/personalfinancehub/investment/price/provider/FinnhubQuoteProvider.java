package com.personalfinancehub.investment.price.provider;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.price.config.MarketDataProperties;
import com.personalfinancehub.investment.price.domain.PriceLatency;
import com.personalfinancehub.investment.price.domain.QuoteKey;
import com.personalfinancehub.investment.price.domain.StockQuote;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Quotes from Finnhub's /quote endpoint for US listings. Finnhub's free plan does not cover
 * NSE/BSE, so Indian symbols go to the next provider. The key is sent in the
 * {@code X-Finnhub-Token} header, never in the URL, so it stays out of access logs.
 */
@Component
public class FinnhubQuoteProvider implements StockQuoteProvider {

    private static final Set<String> US_EXCHANGES = Set.of("NASDAQ", "NYSE");

    private final MarketDataProperties.Finnhub settings;
    private final String apiKey;
    private final RestClient restClient;
    private final MinuteRateLimiter rateLimiter;
    private final Clock clock;

    public FinnhubQuoteProvider(
            MarketDataProperties properties,
            Clock marketDataClock,
            @Value("${finnhub.api.url:https://finnhub.io/api/v1}") String apiUrl,
            @Value("${finnhub.api.key:}") String apiKey) {
        this.settings = properties.getFinnhub();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.clock = marketDataClock;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getRequestTimeout());
        requestFactory.setReadTimeout(properties.getRequestTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(apiUrl)
                .requestFactory(requestFactory)
                .defaultHeader("X-Finnhub-Token", this.apiKey)
                .build();
        this.rateLimiter = new MinuteRateLimiter(settings.getRequestsPerMinute(), marketDataClock);
    }

    @Override
    public String id() {
        return "finnhub";
    }

    @Override
    public String displayName() {
        return "Finnhub";
    }

    @Override
    public PriceLatency latency() {
        return settings.getLatency();
    }

    @Override
    public boolean isConfigured() {
        return settings.isEnabled() && !apiKey.isEmpty()
                && !"YOUR_FINNHUB_API_KEY".equalsIgnoreCase(apiKey);
    }

    @Override
    public boolean supports(QuoteKey key) {
        return key.market() == InvestmentMarket.US && US_EXCHANGES.contains(key.exchange());
    }

    @Override
    public StockQuote fetch(QuoteKey key) {
        if (!rateLimiter.tryAcquire()) {
            throw new QuoteUnavailableException(displayName() + " request limit reached; try again shortly.");
        }
        Quote quote;
        try {
            quote = restClient.get()
                    .uri(builder -> builder.path("/quote").queryParam("symbol", key.symbol()).build())
                    .retrieve()
                    .body(Quote.class);
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            String message = switch (status) {
                case 401 -> displayName() + " rejected the API key.";
                case 403 -> displayName() + " plan does not include " + key + ".";
                case 429 -> displayName() + " is rate limiting requests; try again shortly.";
                default -> displayName() + " returned HTTP " + status + " for " + key + ".";
            };
            throw new QuoteUnavailableException(message, exception);
        } catch (RestClientException exception) {
            throw new QuoteUnavailableException(
                    displayName() + " could not be reached for " + key + ".", exception);
        }
        // Finnhub answers unknown symbols with an all-zero quote rather than an error.
        if (quote == null || quote.current() == null || quote.current().signum() <= 0
                || quote.time() == null || quote.time() <= 0) {
            throw new QuoteUnavailableException(displayName() + " returned no price for " + key + ".");
        }
        return new StockQuote(
                key,
                quote.current(),
                quote.previousClose(),
                "USD",
                Instant.ofEpochSecond(quote.time()),
                clock.instant(),
                displayName(),
                latency(),
                null);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Quote(
            @JsonProperty("c") BigDecimal current,
            @JsonProperty("pc") BigDecimal previousClose,
            @JsonProperty("t") Long time) {
    }
}
