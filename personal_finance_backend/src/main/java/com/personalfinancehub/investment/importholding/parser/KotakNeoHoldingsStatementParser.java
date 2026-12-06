package com.personalfinancehub.investment.importholding.parser;

import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Parser tuned for Kotak Neo holdings exports.
 */
@Component
public class KotakNeoHoldingsStatementParser extends AbstractHoldingsStatementParser {

    @Override
    protected BrokerCode brokerCode() {
        return BrokerCode.KOTAK_NEO;
    }

    @Override
    protected Map<Column, List<String>> brokerAliases() {
        Map<Column, List<String>> aliases = new EnumMap<>(Column.class);
        aliases.put(Column.SYMBOL, List.of("scripname", "scripcode", "securityname"));
        aliases.put(Column.QUANTITY, List.of("netqty", "netquantity", "holdingqty"));
        aliases.put(Column.AVERAGE_PRICE, List.of("averagecost", "avgcostprice"));
        aliases.put(Column.INVESTED_AMOUNT, List.of("costvalue", "purchasevalue"));
        aliases.put(Column.MARKET_VALUE, List.of("marketvalue", "closingvalue"));
        aliases.put(Column.EXCHANGE, List.of("exchangecode"));
        return aliases;
    }
}
