package com.personalfinancehub.investment.stock.service.impl;

import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.stock.dto.FinnhubQuoteResponse;
import com.personalfinancehub.investment.stock.dto.FinnhubSearchResponse;
import com.personalfinancehub.investment.stock.dto.StockDetailsResponse;
import com.personalfinancehub.investment.stock.service.StockService;
import jakarta.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class FinnhubStockService implements StockService {

    private static final Logger logger = LoggerFactory.getLogger(FinnhubStockService.class);
    private static final List<String> DEFAULT_STOCK_NAMES =
            List.of("Apple", "Microsoft", "Tesla", "Google");

    private final RestClient restClient;
    private final String apiKey;
    private final FinnhubTickerLookup tickerLookup;
    private final Executor executor = ForkJoinPool.commonPool();
    private final ConcurrentHashMap<String, StockDetailsResponse> storedStocks =
            new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<String> trackedStockNames =
            new CopyOnWriteArrayList<>(DEFAULT_STOCK_NAMES);

    public FinnhubStockService(
            @Value("${finnhub.api.url:https://finnhub.io/api/v1}") String apiUrl,
            @Value("${finnhub.api.key:}") String apiKey,
            FinnhubTickerLookup tickerLookup) {
        this.restClient = RestClient.builder()
                .baseUrl(apiUrl)
                .defaultHeader("X-Finnhub-Token", apiKey == null ? "" : apiKey.trim())
                .build();
        this.apiKey = apiKey;
        this.tickerLookup = tickerLookup;
    }

    @Override
    @Cacheable(
            value = "tickerCache",
            key = "#companyName.trim().toLowerCase(T(java.util.Locale).ROOT)")
    public FinnhubSearchResponse.StockSymbol resolveTicker(String companyName) {
        return tickerLookup.resolveTicker(companyName);
    }

    @Override
    public double getCurrentPrice(InvestmentMarket market, String exchange, String symbol) {
        String normalizedSymbol = symbol.trim().toUpperCase(Locale.ROOT);
        String ticker = market == InvestmentMarket.INDIA
                ? exchange.trim().toUpperCase(Locale.ROOT) + ":" + normalizedSymbol
                : normalizedSymbol;
        FinnhubQuoteResponse quote = fetchQuote(ticker);
        if (!Double.isFinite(quote.currentPrice()) || quote.currentPrice() <= 0) {
            throw new IllegalStateException(
                    "Finnhub returned no current price for ticker " + ticker + ".");
        }
        return quote.currentPrice();
    }

    @Override
    public synchronized Collection<StockDetailsResponse> refreshAllStoredStocks() {
        List<CompletableFuture<StockDetailsResponse>> refreshes = trackedStockNames.stream()
                .map(name -> CompletableFuture.supplyAsync(() -> refreshStock(name), executor))
                .toList();
        try {
            CompletableFuture.allOf(refreshes.toArray(CompletableFuture[]::new)).join();
            return refreshes.stream()
                    .map(CompletableFuture::join)
                    .collect(Collectors.toUnmodifiableList());
        } catch (java.util.concurrent.CompletionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("Could not refresh stock prices from Finnhub.", cause);
        }
    }

    @Override
    public Collection<StockDetailsResponse> getStoredStocks() {
        return List.copyOf(storedStocks.values());
    }

    @Override
    public synchronized Collection<StockDetailsResponse> setStockListAndFetch(
            List<String> newNames) {
        if (newNames == null) {
            throw new IllegalArgumentException("The stock name list is required.");
        }
        List<String> normalizedNames = newNames.stream()
                .map(name -> {
                    if (name == null || name.isBlank()) {
                        throw new IllegalArgumentException("Stock names cannot be blank.");
                    }
                    return name.trim();
                })
                .distinct()
                .toList();
        trackedStockNames.clear();
        trackedStockNames.addAll(normalizedNames);
        storedStocks.clear();
        return refreshAllStoredStocks();
    }

    @PostConstruct
    public void initializeStoredStocks() {
        if (apiKey == null || apiKey.isBlank()
                || "YOUR_FINNHUB_API_KEY".equalsIgnoreCase(apiKey.trim())) {
            logger.warn("Finnhub API key is not configured; startup stock-price refresh skipped.");
            return;
        }
        try {
            refreshAllStoredStocks();
        } catch (RestClientException | IllegalArgumentException | IllegalStateException exception) {
            logger.warn("Initial Finnhub stock-price refresh failed: {}", exception.getMessage());
        }
    }

    private StockDetailsResponse refreshStock(String companyName) {
        FinnhubSearchResponse.StockSymbol symbol = tickerLookup.resolveTicker(companyName);
        FinnhubQuoteResponse quote = fetchQuote(symbol.symbol());
        String ticker = symbol.symbol().toUpperCase(Locale.ROOT);
        String resolvedName = symbol.description() == null || symbol.description().isBlank()
                ? companyName
                : symbol.description();
        StockDetailsResponse details = new StockDetailsResponse(
                resolvedName,
                ticker,
                quote.currentPrice(),
                quote.highPrice(),
                quote.lowPrice(),
                LocalDateTime.now());
        storedStocks.put(ticker, details);
        return details;
    }

    private FinnhubQuoteResponse fetchQuote(String ticker) {
        FinnhubQuoteResponse quote = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/quote")
                        .queryParam("symbol", ticker)
                        .build())
                .retrieve()
                .body(FinnhubQuoteResponse.class);
        if (quote == null) {
            throw new IllegalStateException(
                    "Finnhub returned no quote for ticker " + ticker + ".");
        }
        return quote;
    }
}
