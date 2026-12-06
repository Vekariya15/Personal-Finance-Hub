package com.personalfinancehub.investment.importholding.parser;

import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Selects the broker-specific statement parser for an account.
 */
@Component
public class HoldingsStatementParserRegistry {

    private final List<HoldingsStatementParser> parsers;

    public HoldingsStatementParserRegistry(List<HoldingsStatementParser> parsers) {
        this.parsers = List.copyOf(parsers);
    }

    public HoldingsStatementParser forBroker(BrokerCode brokerCode) {
        return parsers.stream()
                .filter(parser -> parser.supports(brokerCode))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No holdings parser is available for " + brokerCode));
    }
}
