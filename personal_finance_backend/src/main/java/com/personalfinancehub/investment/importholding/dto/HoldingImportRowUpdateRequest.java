package com.personalfinancehub.investment.importholding.dto;

import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Corrected stock details submitted from an import preview row.
 */
public record HoldingImportRowUpdateRequest(
        @NotBlank @Size(max = 40) String symbol,
        @Size(max = 180) String assetName,
        @NotBlank @Size(max = 30) String exchange,
        @NotNull InvestmentMarket market,
        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 16, fraction = 8)
        BigDecimal quantity,
        @DecimalMin("0") @Digits(integer = 12, fraction = 8) BigDecimal averagePrice,
        @DecimalMin("0") @Digits(integer = 18, fraction = 2) BigDecimal investedAmount,
        @DecimalMin("0") @Digits(integer = 18, fraction = 2) BigDecimal marketValue
) {
}
