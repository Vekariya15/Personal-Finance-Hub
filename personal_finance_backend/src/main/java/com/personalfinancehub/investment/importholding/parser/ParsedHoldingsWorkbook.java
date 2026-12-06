package com.personalfinancehub.investment.importholding.parser;

import java.util.List;

/**
 * Normalized workbook data and the detected one-based header row.
 */
public record ParsedHoldingsWorkbook(
        int headerRowNumber,
        List<ParsedHoldingRow> rows
) {
}
