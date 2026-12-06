package com.personalfinancehub.investment.importholding.parser;

import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Parser tuned for INDmoney holdings exports.
 */
@Component
public class IndmoneyHoldingsStatementParser extends AbstractHoldingsStatementParser {

    @Override
    protected BrokerCode brokerCode() {
        return BrokerCode.INDMONEY;
    }

    @Override
    protected Map<Column, List<String>> brokerAliases() {
        Map<Column, List<String>> aliases = new EnumMap<>(Column.class);
        aliases.put(Column.SYMBOL, List.of("companyticker", "stockticker", "security"));
        aliases.put(Column.QUANTITY, List.of("sharesowned", "unitsheld", "quantityheld"));
        aliases.put(Column.AVERAGE_PRICE, List.of("averagebuyprice", "avgbuyprice"));
        aliases.put(Column.INVESTED_AMOUNT, List.of("totalinvested", "investedcapital"));
        aliases.put(Column.MARKET_VALUE, List.of("currentvaluation", "currentmarketvalue"));
        aliases.put(Column.EXCHANGE, List.of("stockexchange"));
        aliases.put(Column.CURRENCY, List.of("currencycode"));
        return aliases;
    }
}
