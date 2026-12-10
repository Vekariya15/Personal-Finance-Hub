package com.personalfinancehub.investment.stock.service.impl;

import com.personalfinancehub.investment.stock.dto.FinnhubSearchResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class FinnhubTickerLookup {

    private final RestClient restClient;
    private final String apiKey;

    public FinnhubTickerLookup(
            @Value("${finnhub.api.url:https://finnhub.io/api/v1}") String apiUrl,
            @Value("${finnhub.api.key:}") String apiKey) {
        this.restClient = RestClient.builder()
                .baseUrl(apiUrl)
                .defaultHeader("X-Finnhub-Token", apiKey == null ? "" : apiKey.trim())
                .build();
        this.apiKey = apiKey;
    }

    @Cacheable(
            value = "tickerCache",
            key = "#companyName.trim().toLowerCase(T(java.util.Locale).ROOT)")
    public FinnhubSearchResponse.StockSymbol resolveTicker(String companyName) {
        FinnhubSearchResponse response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/search")
                        .queryParam("q", companyName)
                        .build())
                .retrieve()
                .body(FinnhubSearchResponse.class);
        if (response == null || response.result() == null) {
            throw new IllegalStateException(
                    "Finnhub returned no symbol search results for " + companyName + ".");
        }
        return response.result().stream()
                .filter(symbol -> symbol.symbol() != null && !symbol.symbol().isBlank())
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Finnhub could not resolve a ticker for " + companyName + "."));
    }
}
