# XIRR Calculation

XIRR is the **money-weighted** annualized return: the internal rate of return for irregularly dated cash flows. Personal Finance Hub uses it as the primary “true return” metric. Time-weighted return (TWR) is FUTURE.

## 1. Cash-flow series

For a scope S (one account or consolidated) and optional window `[t0, t1]`:

Let `C_i` at date `d_i` be signed **external** flows in **reporting currency (INR)**:

- Inflows to the scope: **negative** in the Excel XIRR convention we adopt (money the investor paid in), **or** we use the opposite — **we adopt Excel/Google Sheets XIRR**:  
  - Amounts the investor **pays in** (contributions / deposits): **negative**  
  - Amounts the investor **takes out** (withdrawals): **positive**  
  - Terminal valuation: **positive** (as if the investor sold everything that day)  
  - If a window has a start valuation (sub-period XIRR): start NAV is **negative** (as if bought the book at t0)

This matches Excel `XIRR`.

```mermaid
flowchart LR
  Dep["DEPOSIT -100000"]
  Buy[BUY internal ignored]
  Sell[SELL internal ignored]
  Wd["WITHDRAWAL +20000"]
  NAV["Terminal NAV +110000"]
  Dep --> XIRR
  Wd --> XIRR
  NAV --> XIRR
```

**Incomplete history:** if `history_incomplete` and no trusted reconstruction, still *may* compute a number from known flows + opening modeled deposit, but **status ≠ OK**.

## 2. NPV equation

Let year-fraction `t_i = (d_i − d_0) / 365` using **actual/365** (Excel XIRR convention). `d_0` is the first cash-flow date.

Find `r` such that:

```
NPV(r) = Σ_i  C_i / (1 + r)^{t_i}  =  0
```

Domain: `r > -1` (so `1+r > 0`). If a candidate `r ≤ -1`, reject.

## 3. Solver

### 3.1 Newton–Raphson (primary)

Derivative:

```
NPV'(r) = Σ_i  −t_i * C_i / (1 + r)^{t_i + 1}
```

Iterate:

```
r_{n+1} = r_n − NPV(r_n) / NPV'(r_n)
```

Defaults:

- Initial guess: `0.1` (10%), then retry from `-0.5, 0, 0.25, 1.0` if needed.
- Max iterations: 64
- Success: `|NPV(r)| < 1e-8` **and** `|r_{n+1}-r_n| < 1e-9` (r as decimal)
- Use `BigDecimal` with `MathContext.DECIMAL128` for NPV terms; exponentiation via `exp(t_i * ln(1+r))` with well-defined `ln` on `double` **only inside the solver**, converting coefficients to `double` after cash flows are quantized to **scale 2 INR**. Document: solver arithmetic is IEEE-754 double; **inputs** are BigDecimal INR rupees. This is the standard compromise; do not use double for storing C_i.

If `|NPV'| < 1e-14`, abandon Newton for that guess.

### 3.2 Bisection fallback

If Newton fails:

1. Search sign change of NPV on a grid `r ∈ (-0.999, 10]` (e.g. 200 log-spaced points).
2. If a bracket `[a,b]` with `NPV(a)*NPV(b) < 0`, bisection until `|b-a| < 1e-9`.
3. If **no** bracket: status `NO_REAL_SOLUTION` (multiple IRRs or all-positive flows).

### 3.3 Degenerate series

| Case | Status | Rate |
| --- | --- | --- |
| Fewer than two flows | `INSUFFICIENT_FLOWS` | null |
| All zeros | `INSUFFICIENT_FLOWS` | null |
| No sign change and Newton diverges | `NO_REAL_SOLUTION` | null |
| `history_incomplete` | `INCOMPLETE_HISTORY` | value optional |
| Converged | `OK` | r |

UI must show status; never a silent fake 0%.

## 4. Building C_i from the ledger

Pseudocode:

```
flows = []
for each cash_entry in scope where classification == EXTERNAL
    convert amount to INR using historical FX at booked_at
    sign = CREDIT to account from outside -> negative (investor spent)
            DEBIT leaving to outside -> positive (investor received)
for INTERNAL_TRANSFER
    if scope is single account: treat as external to that account
    if consolidated: skip
if window start t0: add -NAV(t0) at t0
add +NAV(t1) at t1
coalesce same-day flows
run XIRR
```

Day coalescing: sum amounts on the same **UTC date** (or `Asia/Kolkata` date — **default Asia/Kolkata** for Indian users).

## 5. Worked example (illustrative, not a live seed)

- 2024-01-01 deposit ₹100,000 → C = −100000
- 2024-06-01 buy stock (ignored)
- 2024-12-01 sell stock, cash stays (ignored)
- 2025-01-01 NAV ₹110,000 → C = +110000  
  XIRR ≈ 10% (one year).

If the user sold and withdrew ₹110,000 on 2025-01-01, flows are −100000 and +110000 — **same XIRR**. If we wrongly added the sale as +proceeds **and** NAV, we **double count**. That is why SELL is internal.

## 6. Precision and storage

- Persist `xirr_decimal NUMERIC(18,10)` and `status`.
- Display percent = decimal × 100, scale 2 or 4, `HALF_EVEN`.
