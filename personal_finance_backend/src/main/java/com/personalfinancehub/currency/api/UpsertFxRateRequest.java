package com.personalfinancehub.currency.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDate;

public record UpsertFxRateRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3,8}$", message = "Currency must be 3-8 letters") String baseCurrency,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3,8}$", message = "Currency must be 3-8 letters") String quoteCurrency,
        @NotNull LocalDate asOfDate,
        @NotNull @DecimalMin(value = "0.00000001", inclusive = true) BigDecimal rate) {}
