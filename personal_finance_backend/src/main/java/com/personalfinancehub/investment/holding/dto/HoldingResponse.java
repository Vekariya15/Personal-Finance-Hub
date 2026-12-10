package com.personalfinancehub.investment.holding.dto;

import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.asset.domain.InvestmentAssetType;
import com.personalfinancehub.investment.platform.domain.BrokerCode;
import com.personalfinancehub.investment.price.domain.PriceLatency;
import com.personalfinancehub.investment.price.domain.PriceStatus;
import com.personalfinancehub.investment.price.domain.StockQuote;
import com.personalfinancehub.investment.price.service.ProfitLossCalculator;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Public representation of a position in the latest account snapshot.
 *
 * <p>{@code marketValue} is the current value: the live quote × quantity when
 * {@code priceStatus} is QUOTED or STALE, otherwise the snapshot's stored value.
 * {@code priceLatency} says how current the quote is; only REAL_TIME quotes are real-time.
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
        long transactionCount,
        BigDecimal currentPrice,
        BigDecimal profitLoss,
        BigDecimal profitLossPercent,
        PriceStatus priceStatus,
        String priceSource,
        PriceLatency priceLatency,
        String priceLatencyLabel,
        Instant priceAsOf,
        Boolean marketOpen,
        String priceMessage
) {

    /** A position valued from its snapshot, before any live price is applied. */
    public static HoldingResponse fromSnapshot(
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
            long transactionCount) {
        BigDecimal investment = ProfitLossCalculator.effectiveInvestment(
                investedAmount, quantity, averagePrice);
        BigDecimal profitLoss = ProfitLossCalculator.profitLoss(marketValue, investment);
        return new HoldingResponse(
                id, assetId, symbol, assetName, exchange, market, assetType,
                quantity, averagePrice, investedAmount, marketValue, currencyCode,
                accountId, accountName, platformCode, platformName, otherBrokerName,
                snapshotDate, netTransactionQuantity, transactionQuantityMatched, transactionCount,
                ProfitLossCalculator.impliedPrice(marketValue, quantity),
                profitLoss,
                ProfitLossCalculator.profitLossPercent(profitLoss, investment),
                PriceStatus.SNAPSHOT,
                null, null, null, null, null, null);
    }

    public HoldingResponse withTransactions(
            BigDecimal netQuantity, Boolean quantityMatched, long count) {
        return new HoldingResponse(
                id, assetId, symbol, assetName, exchange, market, assetType,
                quantity, averagePrice, investedAmount, marketValue, currencyCode,
                accountId, accountName, platformCode, platformName, otherBrokerName,
                snapshotDate, netQuantity, quantityMatched, count,
                currentPrice, profitLoss, profitLossPercent, priceStatus, priceSource,
                priceLatency, priceLatencyLabel, priceAsOf, marketOpen, priceMessage);
    }

    /** Revalues the position at a provider quote (status QUOTED or STALE). */
    public HoldingResponse withQuote(StockQuote quote, PriceStatus status, String message) {
        BigDecimal value = ProfitLossCalculator.currentValue(quote.price(), quantity);
        BigDecimal investment = ProfitLossCalculator.effectiveInvestment(
                investedAmount, quantity, averagePrice);
        BigDecimal pnl = ProfitLossCalculator.profitLoss(value, investment);
        return new HoldingResponse(
                id, assetId, symbol, assetName, exchange, market, assetType,
                quantity, averagePrice, investedAmount, value, currencyCode,
                accountId, accountName, platformCode, platformName, otherBrokerName,
                snapshotDate, netTransactionQuantity, transactionQuantityMatched, transactionCount,
                quote.price(), pnl, ProfitLossCalculator.profitLossPercent(pnl, investment),
                status, quote.provider(), quote.latency(), quote.latency().getLabel(),
                quote.quoteTime() != null ? quote.quoteTime() : quote.fetchedAt(),
                quote.marketOpen(), message);
    }

    /** Keeps snapshot values but records that the live lookup failed and why. */
    public HoldingResponse withPriceUnavailable(String message) {
        return new HoldingResponse(
                id, assetId, symbol, assetName, exchange, market, assetType,
                quantity, averagePrice, investedAmount, marketValue, currencyCode,
                accountId, accountName, platformCode, platformName, otherBrokerName,
                snapshotDate, netTransactionQuantity, transactionQuantityMatched, transactionCount,
                currentPrice, profitLoss, profitLossPercent, PriceStatus.UNAVAILABLE,
                null, null, null, null, null, message);
    }
}
