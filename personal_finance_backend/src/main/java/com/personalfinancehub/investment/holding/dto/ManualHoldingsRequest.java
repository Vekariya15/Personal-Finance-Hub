package com.personalfinancehub.investment.holding.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * One or more manually entered positions to add to an investment account.
 */
public record ManualHoldingsRequest(
        @NotEmpty List<@Valid ManualHoldingRequest> holdings
) {
}
