package com.personalfinancehub.investment.asset.dto;

import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.asset.domain.InvestmentAssetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Validated data used to create a stock asset.
 */
public record InvestmentAssetRequest(
        @NotBlank @Size(max = 40) String symbol,
        @NotBlank @Size(max = 180) String assetName,
        @NotBlank @Size(max = 30) String exchange,
        @NotNull InvestmentMarket market,
        @NotBlank @Pattern(regexp = "INR|USD") String currencyCode,
        InvestmentAssetType assetType
) {
}
