package com.personalfinancehub.investment.importholding.parser;

import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Parser tuned for Zerodha holdings exports.
 */
@Component
public class ZerodhaHoldingsStatementParser extends AbstractHoldingsStatementParser {

    @Override
    protected BrokerCode brokerCode() {
        return BrokerCode.ZERODHA;
    }

    @Override
    protected Map<Column, List<String>> brokerAliases() {
        Map<Column, List<String>> aliases = new EnumMap<>(Column.class);
        aliases.put(Column.SYMBOL, List.of("tradingsymbol", "tradingsymbol"));
        aliases.put(Column.QUANTITY, List.of(
                "quantity", "quantity available", "available quantity",
                "t1quantity", "collateralquantity"));
        aliases.put(Column.AVERAGE_PRICE, List.of(
                "averageprice", "average price", "buyprice"));
        aliases.put(Column.INVESTED_AMOUNT, List.of("invested", "costvalue"));
        aliases.put(Column.MARKET_VALUE, List.of("closingvalue", "currentvalue"));
        aliases.put(Column.PREVIOUS_CLOSE, List.of(
                "previous closing price", "previous close"));
        aliases.put(Column.EXCHANGE, List.of("exchange"));
        return aliases;
    }
}
