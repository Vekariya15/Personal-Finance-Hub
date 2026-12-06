package com.personalfinancehub.investment.importholding.parser;

import com.personalfinancehub.investment.platform.domain.BrokerCode;

/**
 * Parses holdings statements for a specific brokerage format.
 */
public interface HoldingsStatementParser {

    boolean supports(BrokerCode brokerCode);

    ParsedHoldingsWorkbook parse(String fileName, byte[] workbookBytes);
}
