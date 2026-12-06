package com.personalfinancehub.investment.transaction.dto;

import com.personalfinancehub.investment.transaction.domain.StockTransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;

public record StockTransactionResponse(
        Long id,
        StockTransactionType type,
        LocalDate transactionDate,
        BigDecimal quantity,
        BigDecimal pricePerShare,
        BigDecimal totalAmount) {
}
