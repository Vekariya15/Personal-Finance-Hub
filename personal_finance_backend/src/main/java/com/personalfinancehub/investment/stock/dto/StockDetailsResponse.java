package com.personalfinancehub.investment.stock.dto;

import java.time.LocalDateTime;

public record StockDetailsResponse(
        String companyName,
        String tickerSymbol,
        double currentPrice,
        double highPrice,
        double lowPrice,
        LocalDateTime lastUpdated) {
}
