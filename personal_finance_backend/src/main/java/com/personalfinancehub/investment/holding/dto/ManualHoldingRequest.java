package com.personalfinancehub.investment.holding.dto;

import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.asset.domain.InvestmentAssetType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Stock position details supplied when adding or correcting a holding manually.
 */
public record ManualHoldingRequest(
        @NotBlank @Size(max = 40) String symbol,
        @Size(max = 180) String assetName,
        @NotBlank @Size(max = 30) String exchange,
        @NotNull InvestmentMarket market,
        InvestmentAssetType assetType,
        @NotNull
        @DecimalMin(value = "0", inclusive = false)
        @Digits(integer = 16, fraction = 8)
        BigDecimal quantity,
        @DecimalMin("0")
        @Digits(integer = 12, fraction = 8)
        BigDecimal averagePrice,
        @DecimalMin("0")
        @Digits(integer = 18, fraction = 2)
        BigDecimal investedAmount,
        @DecimalMin("0")
        @Digits(integer = 18, fraction = 2)
        BigDecimal marketValue
) {
}
