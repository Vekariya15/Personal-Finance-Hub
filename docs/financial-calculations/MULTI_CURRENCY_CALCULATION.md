# Multi-Currency Calculation

**Reporting (base) currency:** INR (`pfh.reporting-currency=INR`).  
**Invariant:** native amounts are **always stored**. INR figures are derived.

## 1. Currencies

- ISO 4217 for fiat (`INR`, `USD`, `EUR`).
- Crypto quote: treat `USDT`/`USDC` as `USD`-pegged **for FX lookup** unless a dedicated rate exists; store native as `USDT` still.
- Account `native_currency` is the default cash bucket.

## 2. Two FX uses

| Use | Rate timestamp | Purpose |
| --- | --- | --- |
| **Historical FX** | Date of the cash flow / trade | Convert that flow for XIRR and realized INR P&amp;L |
| **Valuation FX** | `asOf` (or last available ≤ asOf) | Convert NAV, cash, market values for snapshots |

Never rewrite stored native rows when FX is later corrected; corrections create new `fx_rates` and recompute derived views.

```mermaid
flowchart TB
  Native[Native USD lot cost 10.00]
  Hist[USDINR on acquire date]
  Val[USDINR on asOf]
  Native --> INRCost[INR cost = 10 * Hist]
  Native --> INRMV[INR MV = qty * USD price * Val]
```

## 3. Rate series

Table `fx_rates`: `rate` = units of **quote** per 1 **base**. Hub stores `USD`/`INR` as `base=USD`, `quote=INR`, `rate=83.25000000`.

Missing rate:

1. Use latest prior rate (carry-forward).
2. If none: status `FX_MISSING`; do not assume 1.0 except when ccy = INR.

Manual MVP: user-entered rates. Provider SPI later (`FxRateProvider`).

## 4. Conversion API (application)

```
toInr(amount, ccy, onDate, purpose: HISTORICAL | VALUATION) -> Money INR
```

Scale: money in INR scale 2 `HALF_EVEN` **after** multiplication with `NUMERIC` rate (scale 8). Intermediate: `DECIMAL128`.

## 5. Mixed-currency accounts

If an account can hold USD cash and INR cash, **cash_entries.currency** is per posting. NAV sums each bucket converted at valuation FX.

INTERNAL_TRANSFER across currencies is a pair of postings plus an implicit FX; record the broker’s executed rate on the transaction (M3+). Do not invent a cross without a rate.

## 6. XIRR currency

All C_i in INR using **historical** FX per flow date; terminal NAV using **valuation** FX. Mixing is intentional (Excel-like money-weighted in one currency).

## 7. Display

UI shows `amountNative` + `currency` always; `amountInr` as secondary. Never hide native crypto quantities.
