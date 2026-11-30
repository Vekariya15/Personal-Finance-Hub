package com.personalfinancehub.marketdata.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record UpsertMarketPriceRequest(
        @NotNull UUID assetId,
        @NotNull Instant asOf,
        @NotNull @DecimalMin(value = "0.0", inclusive = true) BigDecimal price,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3,8}$", message = "Currency must be 3-8 letters") String currency) {}
