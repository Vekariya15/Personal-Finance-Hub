package com.personalfinancehub.investment.price.service;

import com.personalfinancehub.investment.price.config.MarketDataProperties;
import com.personalfinancehub.investment.price.domain.QuoteKey;
import com.personalfinancehub.investment.price.domain.QuoteResult;
import com.personalfinancehub.investment.price.domain.StockQuote;
import com.personalfinancehub.investment.price.provider.QuoteUnavailableException;
import com.personalfinancehub.investment.price.provider.StockQuoteProvider;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Fetches stock quotes through an ordered chain of providers with an in-memory cache.
 *
 * <ul>
 *   <li>A good quote is reused for {@code cache-ttl}, so page refreshes do not spend API quota.</li>
 *   <li>A failed lookup is remembered for {@code failure-ttl}, so bad symbols are not retried
 *       on every refresh.</li>
 *   <li>When a lookup fails, the last good quote (up to {@code stale-max-age} old) is returned
 *       and marked stale instead of dropping the price.</li>
 * </ul>
 */
@Service
public class MarketPriceService {

    private static final Logger logger = LoggerFactory.getLogger(MarketPriceService.class);

    private final MarketDataProperties properties;
    private final List<StockQuoteProvider> providers;
    private final Clock clock;
    private final ExecutorService executor;
    private final Map<QuoteKey, CacheEntry> cache = new ConcurrentHashMap<>();
    private final Map<QuoteKey, Object> locks = new ConcurrentHashMap<>();

    public MarketPriceService(
            MarketDataProperties properties,
            List<StockQuoteProvider> providers,
            Clock marketDataClock) {
        this.properties = properties;
        this.clock = marketDataClock;
        List<String> order = properties.getProviderOrder().stream()
                .map(id -> id.trim().toLowerCase(Locale.ROOT))
                .toList();
        this.providers = providers.stream()
                .filter(provider -> order.contains(provider.id()))
                .sorted(Comparator.comparingInt(provider -> order.indexOf(provider.id())))
                .toList();
        this.executor = Executors.newFixedThreadPool(
                Math.max(1, properties.getMaxParallelRequests()),
                runnable -> {
                    Thread thread = new Thread(runnable, "market-price");
                    thread.setDaemon(true);
                    return thread;
                });
    }

    public boolean isEnabled() {
        return properties.isEnabled();
    }

    /** Providers that are switched on and have credentials, in lookup order. */
    public List<StockQuoteProvider> activeProviders() {
        return providers.stream().filter(StockQuoteProvider::isConfigured).toList();
    }

    /** Looks up several symbols in parallel; every requested key has an entry in the result. */
    public Map<QuoteKey, QuoteResult> getQuotes(Collection<QuoteKey> keys) {
        List<QuoteKey> distinct = new ArrayList<>(new LinkedHashSet<>(keys));
        Map<QuoteKey, CompletableFuture<QuoteResult>> futures = new LinkedHashMap<>();
        distinct.forEach(key -> futures.put(
                key, CompletableFuture.supplyAsync(() -> getQuote(key), executor)));
        Map<QuoteKey, QuoteResult> results = new LinkedHashMap<>();
        futures.forEach((key, future) -> {
            try {
                results.put(key, future.join());
            } catch (RuntimeException exception) {
                logger.warn("Unexpected error pricing {}", key, exception);
                results.put(key, QuoteResult.unavailable("Price lookup failed for " + key + "."));
            }
        });
        return results;
    }

    public QuoteResult getQuote(QuoteKey key) {
        if (!properties.isEnabled()) {
            return QuoteResult.unavailable("Live prices are turned off.");
        }
        CacheEntry cached = cache.get(key);
        Instant now = clock.instant();
        if (cached != null && cached.isFresh(now)) {
            return QuoteResult.quoted(cached.quote());
        }
        if (cached != null && cached.isRecentFailure(now)) {
            return fallback(cached, cached.error(), now);
        }
        synchronized (locks.computeIfAbsent(key, ignored -> new Object())) {
            // Another thread may have refreshed this symbol while we waited.
            cached = cache.get(key);
            now = clock.instant();
            if (cached != null && cached.isFresh(now)) {
                return QuoteResult.quoted(cached.quote());
            }
            try {
                StockQuote quote = fetchFromProviders(key);
                cache.put(key, CacheEntry.success(quote, now, properties));
                return QuoteResult.quoted(quote);
            } catch (QuoteUnavailableException exception) {
                StockQuote lastGood = cached == null ? null : cached.quote();
                CacheEntry failed = CacheEntry.failure(lastGood, exception.getMessage(), now, properties);
                cache.put(key, failed);
                return fallback(failed, exception.getMessage(), now);
            }
        }
    }

    private QuoteResult fallback(CacheEntry entry, String error, Instant now) {
        StockQuote lastGood = entry.quote();
        if (lastGood != null
                && !lastGood.fetchedAt().plus(properties.getStaleMaxAge()).isBefore(now)) {
            return QuoteResult.stale(lastGood, error);
        }
        return QuoteResult.unavailable(error);
    }

    private StockQuote fetchFromProviders(QuoteKey key) {
        List<String> errors = new ArrayList<>();
        for (StockQuoteProvider provider : providers) {
            if (!provider.isConfigured() || !provider.supports(key)) {
                continue;
            }
            try {
                return provider.fetch(key);
            } catch (QuoteUnavailableException exception) {
                logger.info("Quote for {} from {} unavailable: {}",
                        key, provider.id(), exception.getMessage());
                errors.add(exception.getMessage());
            } catch (RuntimeException exception) {
                logger.warn("Quote for {} from {} failed", key, provider.id(), exception);
                errors.add(provider.displayName() + " failed for " + key + ".");
            }
        }
        if (errors.isEmpty()) {
            throw new QuoteUnavailableException("No configured price source covers " + key + ".");
        }
        throw new QuoteUnavailableException(String.join(" ", errors));
    }

    /** Drops cached quotes; mainly for tests. */
    public void clearCache() {
        cache.clear();
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    private record CacheEntry(
            StockQuote quote,
            Instant freshUntil,
            String error,
            Instant retryAfter) {

        static CacheEntry success(StockQuote quote, Instant now, MarketDataProperties properties) {
            return new CacheEntry(quote, now.plus(properties.getCacheTtl()), null, null);
        }

        static CacheEntry failure(
                StockQuote lastGood, String error, Instant now, MarketDataProperties properties) {
            return new CacheEntry(lastGood, null, error, now.plus(properties.getFailureTtl()));
        }

        boolean isFresh(Instant now) {
            return quote != null && freshUntil != null && now.isBefore(freshUntil);
        }

        boolean isRecentFailure(Instant now) {
            return retryAfter != null && now.isBefore(retryAfter);
        }
    }
}
