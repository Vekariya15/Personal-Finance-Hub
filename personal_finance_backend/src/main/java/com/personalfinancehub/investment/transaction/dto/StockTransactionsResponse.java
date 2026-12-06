package com.personalfinancehub.investment.transaction.dto;

import java.math.BigDecimal;
import java.util.List;

public record StockTransactionsResponse(
        Long holdingId,
        String symbol,
        String currencyCode,
        BigDecimal holdingQuantity,
        BigDecimal netTransactionQuantity,
        boolean quantityMatched,
        List<StockTransactionResponse> transactions) {
}
