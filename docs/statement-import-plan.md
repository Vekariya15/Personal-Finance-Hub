# Statement import: analysis and plan

Written 2026-12-10, before any code changes. Nothing below has been built yet.

## What exists today

### Bank statements (`bank/service/impl/BankStatementServiceImpl.java`)
- Accepts **CSV only** (rejects other extensions). Reads the header by alias: date, description, debit, credit.
- Two steps: `POST /api/v1/bank-statements/preview` (stateless, returns rows), then `POST /confirm` with the rows the user edited.
- Writes rows to `financial_transactions` (`FinancialTransaction`), with `accountName = BankAccount.displayName()`, notes "Imported from bank statement", and currency INR.
- Duplicate check: one exact match on (date, amount, description ignoring case, type, accountName, not deleted). There is no statement fingerprint, no reference or cheque number, and no balance column.
- `bank_ledger_entries` (`BankLedgerEntry`) is a separate manual ledger. The import does not touch it.

### Portfolio statements (`investment/importholding/**`)
- Accepts **CSV, XLS and XLSX** through Apache POI 5.4.1. There is no PDF support.
- The parser is chosen by the account's broker (`BrokerCode`: ZERODHA, KOTAK_NEO, INDMONEY, OTHER). They share `AbstractHoldingsStatementParser`, which detects the header by alias.
- Previews are staged in `investment_holding_imports` and `investment_holding_import_rows`, can be edited row by row, and are then confirmed into a new **dated snapshot** (`investment_holding_snapshots` plus `investment_holdings`).
- Duplicate check: the SHA-256 of the file per account. A re-exported file with mostly identical data still creates a whole new snapshot.
- Trades (`investment_stock_transactions`, BUY/SELL) are entered by hand only. They are tied to the account and asset, and the code rejects any history in which the position goes negative.

### Schema and environment
- `ddl-auto: update` on Postgres, so new columns need `@ColumnDefault` (the existing pattern). The demo profile uses H2 `create-drop`.
- Every entity has a `@TenantId owner_id`, so new entities must follow the same pattern.
- Multipart limit is 10 MB. The holdings service allows 15 MB, so the global limit applies first.

## Gaps against the request
1. No PDF parsing for either import, and no Excel for bank statements.
2. No automatic detection of statement type (bank, holdings or tradebook) or of the broker.
3. Bank duplicate detection is brittle. Whitespace or case differences in the narration and value-date shifts create duplicates, and two genuine identical transactions on the same day get collapsed into one.
4. Holdings import creates a full snapshot even when nothing changed. No tradebook import exists.
5. No month-wise grouping in the bank preview.

## Planned design
1. **Shared extraction layer** `common/statement/`:
   - `TabularExtractor` turns any upload into `List<Sheet<List<String>>>`. CSV and XLS/XLSX reuse the POI logic moved out of `AbstractHoldingsStatementParser`. PDF uses **Apache PDFBox 3.x** (new dependency): text by position, then row and column reconstruction from x-coordinates.
   - `StatementClassifier` scores header aliases to choose BANK, HOLDINGS or TRADEBOOK. It reports "unrecognized" with the detected headers instead of guessing.
   - File fingerprint (SHA-256) is kept for exact re-uploads.
2. **Bank import**
   - Accept `.csv/.xls/.xlsx/.pdf`. Add optional columns: reference or cheque number, value date, balance.
   - Duplicate key: a normalized narration (lowercased, whitespace collapsed) plus date, amount, type and account. If a reference number exists, the reference wins. Count occurrences, so N identical rows in the file insert only those beyond the N already stored.
   - New nullable columns on `financial_transactions`: `import_reference`, `import_fingerprint` (no backfill needed, and existing rows are untouched).
   - Preview groups rows by `YearMonth` with per-month new and duplicate counts. Confirm inserts only the new rows.
3. **Portfolio import**
   - Holdings: compare against the latest snapshot. Skip an unchanged file. Otherwise create a snapshot and report added, changed and removed positions.
   - Tradebook: a new parser path into `investment_stock_transactions`. Duplicate key: trade id if present, else (account, asset, date, type, qty, price). Keep the existing never-negative check.
   - PDF holdings and contract notes go through the same extractor.
4. **UI**: one upload control per page that shows the detected type and the per-month or per-position diff before confirming.
5. **Tests** (H2 only, never the Postgres DB): fixtures for CSV, XLSX and PDF. Re-import of an overlapping statement must insert only the missing rows. Existing `BankStatementServiceTests` must keep passing.

## Open questions for the owner
- Which banks and brokers to target first? Sample (redacted) PDFs are needed, because PDF layouts vary a lot.
- Should password-protected PDFs (common for Indian bank e-statements) prompt for the password at upload?
