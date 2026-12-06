package com.personalfinancehub.investment.importholding.parser;

import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/**
 * Shared header detection and row normalization for broker workbooks.
 */
public abstract class AbstractHoldingsStatementParser
        implements HoldingsStatementParser {

    private static final int MAX_HEADER_SEARCH_ROWS = 60;
    private static final int MAX_WORKSHEET_ROWS = 20_000;

    private final DataFormatter dataFormatter = new DataFormatter(Locale.ROOT);

    protected abstract BrokerCode brokerCode();

    protected abstract Map<Column, List<String>> brokerAliases();

    @Override
    public final boolean supports(BrokerCode candidate) {
        return brokerCode() == candidate;
    }

    @Override
    public final ParsedHoldingsWorkbook parse(String fileName, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("The selected holdings file is empty.");
        }
        List<SheetRows> sheets = readTables(fileName, bytes);
        sheets = prioritizeSheets(sheets);
        HeaderMatch best = null;
        SheetRows bestSheet = null;
        for (SheetRows sheet : sheets) {
            if (sheet.name().toLowerCase(Locale.ROOT).contains("mutual fund")) {
                continue;
            }
            int searchLimit = Math.min(sheet.rows().size(), MAX_HEADER_SEARCH_ROWS);
            for (int rowIndex = 0; rowIndex < searchLimit; rowIndex++) {
                HeaderMatch match = matchHeader(sheet.rows().get(rowIndex));
                if (match != null && (best == null || match.score() > best.score())) {
                    best = match.withRowIndex(rowIndex);
                    bestSheet = sheet;
                }
            }
            if (brokerCode() == BrokerCode.ZERODHA
                    && bestSheet != null
                    && "equity".equalsIgnoreCase(bestSheet.name().trim())) {
                break;
            }
        }
        if (best == null || bestSheet == null) {
            throw new IllegalArgumentException(
                    "Could not detect a holdings header. Include a stock symbol and quantity column.");
        }

        List<ParsedHoldingRow> parsedRows = new ArrayList<>();
        Set<String> seenSymbols = new HashSet<>();
        for (int rowIndex = best.rowIndex() + 1;
                rowIndex < bestSheet.rows().size();
                rowIndex++) {
            List<String> values = bestSheet.rows().get(rowIndex);
            if (isBlankRow(values)) {
                continue;
            }
            ParsedHoldingRow parsed = parseRow(
                    rowIndex + 1,
                    values,
                    best.columns(),
                    seenSymbols);
            if (parsed != null) {
                parsedRows.add(parsed);
            }
        }
        if (parsedRows.isEmpty()) {
            throw new IllegalArgumentException(
                    "The detected holdings header has no data rows.");
        }
        return new ParsedHoldingsWorkbook(best.rowIndex() + 1, parsedRows);
    }

    private ParsedHoldingRow parseRow(
            int sourceRow,
            List<String> values,
            Map<Column, Integer> columns,
            Set<String> seenSymbols) {
        List<String> errors = new ArrayList<>();
        String symbol = columnValue(values, columns, Column.SYMBOL);
        String assetName = columnValue(values, columns, Column.ASSET_NAME);
        String exchangeInput = columnValue(values, columns, Column.EXCHANGE);
        String marketInput = columnValue(values, columns, Column.MARKET);
        String currencyInput = columnValue(values, columns, Column.CURRENCY);

        if (isBlank(symbol)
                && isBlank(columnValue(values, columns, Column.QUANTITY))
                && isBlank(columnValue(values, columns, Column.AVERAGE_PRICE))
                && isBlank(columnValue(values, columns, Column.INVESTED_AMOUNT))
                && isBlank(columnValue(values, columns, Column.MARKET_VALUE))) {
            return null;
        }

        String normalizedSymbol = normalizeSymbol(symbol, exchangeInput);
        if (isBlank(normalizedSymbol)) {
            errors.add("Stock symbol is required.");
        }
        if (isBlank(assetName)) {
            assetName = normalizedSymbol;
        }

        String exchange = normalizeExchange(exchangeInput, symbol);
        if (exchange == null) {
            errors.add("A supported stock exchange is required (NSE, BSE, NASDAQ, or NYSE).");
        }
        String market = resolveMarket(exchange, marketInput, currencyInput);
        if (market == null) {
            errors.add("Could not determine whether this stock is listed in India or the US.");
        } else if (!isBlank(marketInput)) {
            String declaredMarket = normalizeMarket(marketInput);
            if (declaredMarket != null && !declaredMarket.equals(market)) {
                errors.add("Market does not match the listed stock exchange.");
            }
        }

        BigDecimal quantity = parseDecimal(
                columnValue(values, columns, Column.QUANTITY),
                "Quantity",
                errors);
        BigDecimal averagePrice = parseDecimal(
                columnValue(values, columns, Column.AVERAGE_PRICE),
                "Average price",
                errors);
        BigDecimal investedAmount = parseDecimal(
                columnValue(values, columns, Column.INVESTED_AMOUNT),
                "Invested amount",
                errors);
        BigDecimal marketValue = parseDecimal(
                columnValue(values, columns, Column.MARKET_VALUE),
                "Market value",
                errors);
        BigDecimal previousClosingPrice = parseDecimal(
                columnValue(values, columns, Column.PREVIOUS_CLOSE),
                "Previous closing price",
                errors);
        if (investedAmount == null && quantity != null && averagePrice != null) {
            investedAmount = quantity.multiply(averagePrice);
        }
        if (marketValue == null && quantity != null && previousClosingPrice != null) {
            marketValue = quantity.multiply(previousClosingPrice);
        }
        investedAmount = roundCurrencyAmount(investedAmount);
        marketValue = roundCurrencyAmount(marketValue);

        if (quantity == null) {
            errors.add("Quantity is required.");
        } else if (quantity.signum() <= 0) {
            errors.add("Quantity must be greater than zero.");
        }
        if (averagePrice != null && averagePrice.signum() < 0) {
            errors.add("Average price cannot be negative.");
        }
        if (investedAmount != null && investedAmount.signum() < 0) {
            errors.add("Invested amount cannot be negative.");
        }
        if (marketValue != null && marketValue.signum() < 0) {
            errors.add("Market value cannot be negative.");
        }

        String currency = normalizeCurrency(currencyInput);
        if (currency == null && isBlank(currencyInput) && market != null) {
            currency = "INDIA".equals(market) ? "INR" : "USD";
        }
        if (currency != null && market != null) {
            String expectedCurrency = "INDIA".equals(market) ? "INR" : "USD";
            if (!expectedCurrency.equals(currency)) {
                errors.add(market + " holdings must use " + expectedCurrency + ".");
            }
        }
        if (market != null && currency == null) {
            errors.add("Currency must be INR for Indian stocks or USD for US stocks.");
        }
        validatePrecision(quantity, 24, 8, "Quantity", errors);
        validatePrecision(averagePrice, 20, 8, "Average price", errors);
        validatePrecision(investedAmount, 20, 2, "Invested amount", errors);
        validatePrecision(marketValue, 20, 2, "Market value", errors);

        if (normalizedSymbol != null && exchange != null) {
            String key = normalizedSymbol + "|" + exchange;
            if (!seenSymbols.add(key)) {
                errors.add("Duplicate stock and exchange in this upload.");
            }
        }
        return new ParsedHoldingRow(
                sourceRow,
                normalizedSymbol,
                assetName,
                exchange,
                market,
                quantity,
                averagePrice,
                investedAmount,
                marketValue,
                currency,
                List.copyOf(errors));
    }

    private HeaderMatch matchHeader(List<String> values) {
        Map<Column, Integer> columns = new EnumMap<>(Column.class);
        int score = 0;
        for (int index = 0; index < values.size(); index++) {
            String header = normalizeHeader(values.get(index));
            if (header.isEmpty()) {
                continue;
            }
            for (Column column : Column.values()) {
                if (matches(header, column)) {
                    columns.putIfAbsent(column, index);
                    score += column == Column.SYMBOL || column == Column.QUANTITY ? 3 : 1;
                    break;
                }
            }
        }
        if (!columns.containsKey(Column.SYMBOL)
                || !columns.containsKey(Column.QUANTITY)) {
            return null;
        }
        return new HeaderMatch(columns, score, -1);
    }

    private boolean matches(String header, Column column) {
        List<String> aliases = new ArrayList<>(COMMON_ALIASES.get(column));
        aliases.addAll(brokerAliases().getOrDefault(column, List.of()));
        return aliases.stream().map(AbstractHoldingsStatementParser::normalizeHeader)
                .anyMatch(header::equals);
    }

    private List<SheetRows> readTables(String fileName, byte[] bytes) {
        if (fileName.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            return List.of(new SheetRows("", parseCsv(bytes)));
        }
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".xls")) {
            throw new IllegalArgumentException(
                    "Use a CSV, XLS, or XLSX holdings file.");
        }
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            FormulaEvaluator evaluator =
                    workbook.getCreationHelper().createFormulaEvaluator();
            List<SheetRows> tables = new ArrayList<>();
            for (int sheetIndex = 0; sheetIndex < workbook.getNumberOfSheets(); sheetIndex++) {
                org.apache.poi.ss.usermodel.Sheet sheet = workbook.getSheetAt(sheetIndex);
                if (sheet.getLastRowNum() >= MAX_WORKSHEET_ROWS) {
                    throw new IllegalArgumentException(
                            "Holdings file exceeds the 20,000 row limit.");
                }
                List<List<String>> rows = new ArrayList<>();
                for (int rowIndex = 0; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                    Row row = sheet.getRow(rowIndex);
                    if (row == null) {
                        rows.add(List.of());
                        continue;
                    }
                    int maxCells = Math.min(row.getLastCellNum(), 200);
                    List<String> cells = new ArrayList<>();
                    for (int cellIndex = 0; cellIndex < maxCells; cellIndex++) {
                        Cell cell = row.getCell(
                                cellIndex,
                                Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                        cells.add(cell == null ? "" : dataFormatter
                                .formatCellValue(cell, evaluator).trim());
                    }
                    rows.add(cells);
                }
                tables.add(new SheetRows(sheet.getSheetName(), rows));
            }
            return tables;
        } catch (IOException exception) {
            throw new IllegalArgumentException(
                    "Could not read the selected Excel workbook.", exception);
        } catch (RuntimeException exception) {
            if (exception instanceof IllegalArgumentException illegalArgumentException) {
                throw illegalArgumentException;
            }
            throw new IllegalArgumentException(
                    "The selected Excel file is invalid or password-protected.", exception);
        }
    }

    private List<List<String>> parseCsv(byte[] bytes) {
        String content = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        if (!content.isEmpty() && content.charAt(0) == '\uFEFF') {
            content = content.substring(1);
        }
        char delimiter = detectCsvDelimiter(content);
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < content.length(); i++) {
            char current = content.charAt(i);
            if (quoted) {
                if (current == '"' && i + 1 < content.length()
                        && content.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else if (current == '"') {
                    quoted = false;
                } else {
                    cell.append(current);
                }
            } else if (current == '"' && cell.isEmpty()) {
                quoted = true;
            } else if (current == delimiter) {
                row.add(cell.toString().trim());
                cell.setLength(0);
            } else if (current == '\n' || current == '\r') {
                row.add(cell.toString().trim());
                cell.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
                if (current == '\r' && i + 1 < content.length()
                        && content.charAt(i + 1) == '\n') {
                    i++;
                }
            } else {
                cell.append(current);
            }
        }
        if (quoted) {
            throw new IllegalArgumentException(
                    "The CSV file contains an unterminated quoted field.");
        }
        if (!row.isEmpty() || !cell.isEmpty()) {
            row.add(cell.toString().trim());
            rows.add(row);
        }
        if (rows.size() > MAX_WORKSHEET_ROWS) {
            throw new IllegalArgumentException(
                    "Holdings file exceeds the 20,000 row limit.");
        }
        return rows;
    }

    private List<SheetRows> prioritizeSheets(List<SheetRows> sheets) {
        if (brokerCode() != BrokerCode.ZERODHA || sheets.size() < 2) {
            return sheets;
        }
        return sheets.stream()
                .sorted((left, right) -> {
                    int leftPriority = sheetPriority(left.name());
                    int rightPriority = sheetPriority(right.name());
                    return Integer.compare(leftPriority, rightPriority);
                })
                .toList();
    }

    private int sheetPriority(String name) {
        String normalized = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (normalized.contains("mutual fund")) {
            return 3;
        }
        if (normalized.equals("combined")) {
            return 2;
        }
        if (normalized.equals("equity")) {
            return 0;
        }
        return 1;
    }

    private char detectCsvDelimiter(String content) {
        int commaCount = 0;
        int semicolonCount = 0;
        int tabCount = 0;
        boolean quoted = false;
        for (int i = 0; i < content.length(); i++) {
            char current = content.charAt(i);
            if (current == '"' && (i == 0 || content.charAt(i - 1) != '\\')) {
                quoted = !quoted;
            } else if (!quoted) {
                if (current == '\n' || current == '\r') {
                    break;
                }
                if (current == ',') {
                    commaCount++;
                } else if (current == ';') {
                    semicolonCount++;
                } else if (current == '\t') {
                    tabCount++;
                }
            }
        }
        if (tabCount > commaCount && tabCount > semicolonCount) {
            return '\t';
        }
        if (semicolonCount > commaCount) {
            return ';';
        }
        return ',';
    }

    private BigDecimal parseDecimal(String value, String field, List<String> errors) {
        if (isBlank(value)) {
            return null;
        }
        String normalized = value.trim()
                .replace(",", "")
                .replace("₹", "")
                .replace("$", "")
                .replace("INR", "")
                .replace("USD", "")
                .replaceAll("\\s+", "");
        boolean parenthesized = normalized.startsWith("(") && normalized.endsWith(")");
        if (parenthesized) {
            normalized = "-" + normalized.substring(1, normalized.length() - 1);
        }
        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException exception) {
            errors.add(field + " must be a valid number.");
            return null;
        }
    }

    private String normalizeExchange(String value, String symbol) {
        String candidate = value == null ? "" : value.toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]", "");
        if (candidate.isEmpty() && symbol != null) {
            String upperSymbol = symbol.toUpperCase(Locale.ROOT);
            if (upperSymbol.endsWith(".NS")) {
                candidate = "NSE";
            } else if (upperSymbol.endsWith(".BO")) {
                candidate = "BSE";
            }
        }
        if (candidate.isEmpty()
                && (brokerCode() == BrokerCode.ZERODHA
                || brokerCode() == BrokerCode.KOTAK_NEO)) {
            candidate = "NSE";
        }
        return switch (candidate) {
            case "NSE", "NSEEQ", "NSECM", "NATIONALSTOCKEXCHANGE" -> "NSE";
            case "BSE", "BSEEQ", "BSECM", "BOMBAYSTOCKEXCHANGE" -> "BSE";
            case "NASDAQ", "NASDAQGS", "NASDAQGM", "NASDAQCM" -> "NASDAQ";
            case "NYSE", "NEWYORKSTOCKEXCHANGE", "NYSEARCA" -> "NYSE";
            default -> null;
        };
    }

    private String normalizeSymbol(String value, String exchangeInput) {
        if (isBlank(value)) {
            return null;
        }
        String symbol = value.trim().toUpperCase(Locale.ROOT)
                .replaceAll("\\s+", "");
        if (exchangeInput == null || exchangeInput.isBlank()) {
            if (symbol.endsWith(".NS") || symbol.endsWith(".BO")) {
                symbol = symbol.substring(0, symbol.length() - 3);
            }
        }
        return symbol.isBlank() ? null : symbol;
    }

    private String resolveMarket(
            String exchange,
            String marketInput,
            String currencyInput) {
        if ("NSE".equals(exchange) || "BSE".equals(exchange)) {
            return "INDIA";
        }
        if ("NYSE".equals(exchange) || "NASDAQ".equals(exchange)) {
            return "US";
        }
        String market = normalizeMarket(marketInput);
        if (market != null) {
            return market;
        }
        String currency = normalizeCurrency(currencyInput);
        if ("INR".equals(currency)) {
            return "INDIA";
        }
        if ("USD".equals(currency)) {
            return "US";
        }
        return null;
    }

    private String normalizeMarket(String marketInput) {
        String market = marketInput == null ? "" : marketInput
                .trim().toUpperCase(Locale.ROOT);
        if (List.of("INDIA", "IN", "IND").contains(market)) {
            return "INDIA";
        }
        if (List.of("US", "USA", "UNITED STATES", "UNITEDSTATES").contains(market)) {
            return "US";
        }
        return null;
    }

    private void validatePrecision(
            BigDecimal amount,
            int precision,
            int scale,
            String field,
            List<String> errors) {
        if (amount == null) {
            return;
        }
        if (amount.scale() > scale
                || amount.precision() - amount.scale() > precision - scale) {
            errors.add(field + " exceeds supported precision.");
        }
    }

    private BigDecimal roundCurrencyAmount(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP);
    }

    private String normalizeCurrency(String currency) {
        if (isBlank(currency)) {
            return null;
        }
        String normalized = currency.trim().toUpperCase(Locale.ROOT)
                .replace("₹", "INR")
                .replace("$", "USD");
        if (List.of("RS", "RS.", "RUPEE", "RUPEES").contains(normalized)) {
            return "INR";
        }
        if (List.of("US DOLLAR", "US DOLLARS", "DOLLAR", "DOLLARS").contains(normalized)) {
            return "USD";
        }
        return List.of("INR", "USD").contains(normalized) ? normalized : null;
    }

    private String columnValue(
            List<String> values,
            Map<Column, Integer> columns,
            Column column) {
        Integer index = columns.get(column);
        return index == null || index >= values.size() ? "" : values.get(index);
    }

    private boolean isBlankRow(List<String> row) {
        return row.stream().allMatch(AbstractHoldingsStatementParser::isBlank);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String normalizeHeader(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
    }

    protected enum Column {
        SYMBOL,
        ASSET_NAME,
        EXCHANGE,
        MARKET,
        QUANTITY,
        AVERAGE_PRICE,
        INVESTED_AMOUNT,
        MARKET_VALUE,
        PREVIOUS_CLOSE,
        CURRENCY
    }

    private static final Map<Column, List<String>> COMMON_ALIASES =
            commonAliases();

    private static Map<Column, List<String>> commonAliases() {
        Map<Column, List<String>> aliases = new EnumMap<>(Column.class);
        aliases.put(Column.SYMBOL, List.of(
                "symbol", "ticker", "tradingsymbol", "trading symbol", "scrip",
                "script", "instrument", "stock", "stock symbol", "security"));
        aliases.put(Column.ASSET_NAME, List.of(
                "name", "asset name", "company", "company name", "stock name",
                "security name", "instrument name"));
        aliases.put(Column.EXCHANGE, List.of(
                "exchange", "stock exchange", "trading exchange", "listed exchange"));
        aliases.put(Column.MARKET, List.of(
                "market", "country", "region", "market region", "country code"));
        aliases.put(Column.QUANTITY, List.of(
                "quantity", "qty", "shares", "share quantity", "holding quantity",
                "net quantity", "available quantity", "total quantity", "units"));
        aliases.put(Column.AVERAGE_PRICE, List.of(
                "average price", "avg price", "average cost", "avg cost",
                "average buy price", "buy average", "cost price", "avg buy price"));
        aliases.put(Column.INVESTED_AMOUNT, List.of(
                "invested amount", "invested value", "investment amount",
                "cost value", "total cost", "book value", "purchase value"));
        aliases.put(Column.MARKET_VALUE, List.of(
                "market value", "current value", "current market value",
                "valuation", "present value", "holding value"));
        aliases.put(Column.PREVIOUS_CLOSE, List.of(
                "previous closing price", "previous close", "prev close",
                "closing price", "ltp"));
        aliases.put(Column.CURRENCY, List.of(
                "currency", "currency code", "ccy"));
        return Map.copyOf(aliases);
    }

    private record SheetRows(String name, List<List<String>> rows) {
    }

    private record HeaderMatch(
            Map<Column, Integer> columns,
            int score,
            int rowIndex) {

        private HeaderMatch withRowIndex(int index) {
            return new HeaderMatch(columns, score, index);
        }
    }
}
