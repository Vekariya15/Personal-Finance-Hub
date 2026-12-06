package com.personalfinancehub.investment.platform.dto;

import com.personalfinancehub.investment.platform.domain.BrokerCode;

/**
 * Public representation of a brokerage platform.
 */
public record BrokerPlatformResponse(
        Long id,
        BrokerCode code,
        String displayName
) {
}
