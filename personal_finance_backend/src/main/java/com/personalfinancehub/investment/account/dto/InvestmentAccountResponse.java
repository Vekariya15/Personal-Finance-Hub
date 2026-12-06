package com.personalfinancehub.investment.account.dto;

import com.personalfinancehub.investment.platform.domain.BrokerCode;

/**
 * Public representation of an investment account.
 */
public record InvestmentAccountResponse(
        Long id,
        BrokerCode platformCode,
        String platformName,
        String accountName,
        String otherBrokerName,
        boolean active
) {
}
