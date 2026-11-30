package com.personalfinancehub.asset.api;

import com.personalfinancehub.asset.domain.AssetClass;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateAssetRequest(
        UUID categoryId,
        @NotNull AssetClass assetClass,
        @NotBlank @Size(max = 64) String symbol,
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3,8}$", message = "Currency must be 3-8 letters") String quoteCurrency,
        @Size(max = 12) String isin,
        @Size(max = 32) String exchange,
        @Size(max = 64) String country,
        @Size(max = 64) String network,
        @Min(0) @Max(8) Short quantityPrecision) {}
