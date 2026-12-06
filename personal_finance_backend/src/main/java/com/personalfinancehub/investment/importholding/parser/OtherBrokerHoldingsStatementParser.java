package com.personalfinancehub.investment.importholding.parser;

import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Header-driven parser for brokers without a dedicated export format.
 */
@Component
public class OtherBrokerHoldingsStatementParser extends AbstractHoldingsStatementParser {

    @Override
    protected BrokerCode brokerCode() {
        return BrokerCode.OTHER;
    }

    @Override
    protected Map<Column, List<String>> brokerAliases() {
        return Map.of();
    }
}
