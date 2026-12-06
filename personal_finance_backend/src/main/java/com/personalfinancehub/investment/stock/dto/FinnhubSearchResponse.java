package com.personalfinancehub.investment.stock.dto;

import java.util.List;

public record FinnhubSearchResponse(
        int count,
        List<StockSymbol> result) {

    public record StockSymbol(
            String description,
            String displaySymbol,
            String symbol,
            String type) {
    }
}
