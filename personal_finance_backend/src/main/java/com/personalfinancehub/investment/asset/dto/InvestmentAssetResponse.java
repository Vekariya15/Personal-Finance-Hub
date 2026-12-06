package com.personalfinancehub.investment.asset.dto;

import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.asset.domain.InvestmentAssetType;

/**
 * Public representation of a stock asset.
 */
public record InvestmentAssetResponse(
        Long id,
        String symbol,
        String assetName,
        String exchange,
        InvestmentMarket market,
        InvestmentAssetType assetType,
        String currencyCode
) {
}
