package com.personalfinancehub.investment.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Validated data used to create or update an investment account.
 */
public record InvestmentAccountRequest(
        @NotNull String platformCode,
        @NotBlank @Size(max = 120) String accountName,
        @Size(max = 120) String otherBrokerName
) {
}
