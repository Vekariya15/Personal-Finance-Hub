package com.personalfinancehub.investment.price.config;

import com.personalfinancehub.investment.price.domain.PriceLatency;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for live stock-price lookups ({@code market-data.*}).
 *
 * <p>API keys are never set here directly: they come from environment variables or an
 * untracked {@code secrets.properties} file (see application.yml).
 */
@ConfigurationProperties(prefix = "market-data")
public class MarketDataProperties {

    /** Master switch for live price lookups. When off, holdings show snapshot values only. */
    private boolean enabled = true;

    /** How long a fetched quote is reused before the provider is asked again. */
    private Duration cacheTtl = Duration.ofSeconds(60);

    /** How long a failed lookup is remembered, so a broken symbol is not retried on every refresh. */
    private Duration failureTtl = Duration.ofMinutes(2);

    /** The oldest last-good quote that may still be shown (marked stale) when a lookup fails. */
    private Duration staleMaxAge = Duration.ofHours(24);

    /** Connect and read timeout for each provider call. */
    private Duration requestTimeout = Duration.ofSeconds(5);

    /** How often the holdings page asks for fresh prices; 0 turns automatic refresh off. */
    private int autoRefreshSeconds = 60;

    /** Upper bound on parallel provider calls during one refresh. */
    private int maxParallelRequests = 4;

    /** Providers to try, in order, for each symbol they support. */
    private List<String> providerOrder = new ArrayList<>(List.of("finnhub", "yahoo"));

    private final Yahoo yahoo = new Yahoo();

    private final Finnhub finnhub = new Finnhub();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Duration getCacheTtl() {
        return cacheTtl;
    }

    public void setCacheTtl(Duration cacheTtl) {
        this.cacheTtl = cacheTtl;
    }

    public Duration getFailureTtl() {
        return failureTtl;
    }

    public void setFailureTtl(Duration failureTtl) {
        this.failureTtl = failureTtl;
    }

    public Duration getStaleMaxAge() {
        return staleMaxAge;
    }

    public void setStaleMaxAge(Duration staleMaxAge) {
        this.staleMaxAge = staleMaxAge;
    }

    public Duration getRequestTimeout() {
        return requestTimeout;
    }

    public void setRequestTimeout(Duration requestTimeout) {
        this.requestTimeout = requestTimeout;
    }

    public int getAutoRefreshSeconds() {
        return autoRefreshSeconds;
    }

    public void setAutoRefreshSeconds(int autoRefreshSeconds) {
        this.autoRefreshSeconds = autoRefreshSeconds;
    }

    public int getMaxParallelRequests() {
        return maxParallelRequests;
    }

    public void setMaxParallelRequests(int maxParallelRequests) {
        this.maxParallelRequests = maxParallelRequests;
    }

    public List<String> getProviderOrder() {
        return providerOrder;
    }

    public void setProviderOrder(List<String> providerOrder) {
        this.providerOrder = providerOrder;
    }

    public Yahoo getYahoo() {
        return yahoo;
    }

    public Finnhub getFinnhub() {
        return finnhub;
    }

    /** Yahoo Finance chart endpoint: NSE (.NS), BSE (.BO) and US listings, no key. */
    public static class Yahoo {
        private boolean enabled = true;
        private String baseUrl = "https://query1.finance.yahoo.com";
        private int requestsPerMinute = 60;
        /** Yahoo gives no real-time guarantee, so its quotes are labelled delayed. */
        private PriceLatency latency = PriceLatency.DELAYED;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public int getRequestsPerMinute() {
            return requestsPerMinute;
        }

        public void setRequestsPerMinute(int requestsPerMinute) {
            this.requestsPerMinute = requestsPerMinute;
        }

        public PriceLatency getLatency() {
            return latency;
        }

        public void setLatency(PriceLatency latency) {
            this.latency = latency;
        }
    }

    /** Finnhub /quote: US listings on the free plan; needs FINNHUB_API_KEY. */
    public static class Finnhub {
        private boolean enabled = true;
        private int requestsPerMinute = 50;
        /**
         * Labelled delayed by default. Change to REAL_TIME only if your Finnhub plan
         * documents real-time quotes for the symbols you hold.
         */
        private PriceLatency latency = PriceLatency.DELAYED;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public int getRequestsPerMinute() {
            return requestsPerMinute;
        }

        public void setRequestsPerMinute(int requestsPerMinute) {
            this.requestsPerMinute = requestsPerMinute;
        }

        public PriceLatency getLatency() {
            return latency;
        }

        public void setLatency(PriceLatency latency) {
            this.latency = latency;
        }
    }
}
