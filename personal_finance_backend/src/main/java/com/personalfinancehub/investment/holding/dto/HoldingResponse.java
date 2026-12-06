package com.personalfinancehub.investment.holding.dto;

import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.asset.domain.InvestmentAssetType;
import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Public representation of a position in the latest account snapshot.
 */
public record HoldingResponse(
        Long id,
        Long assetId,
        String symbol,
        String assetName,
        String exchange,
        InvestmentMarket market,
        InvestmentAssetType assetType,
        BigDecimal quantity,
        BigDecimal averagePrice,
        BigDecimal investedAmount,
        BigDecimal marketValue,
        String currencyCode,
        Long accountId,
        String accountName,
        BrokerCode platformCode,
        String platformName,
        String otherBrokerName,
        LocalDate snapshotDate,
        BigDecimal netTransactionQuantity,
        Boolean transactionQuantityMatched,
        long transactionCount
) {
}
