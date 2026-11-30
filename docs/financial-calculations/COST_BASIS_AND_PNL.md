# Cost Basis and P&amp;L

## 1. Lot engine vs display average

| Method | Role |
| --- | --- |
| **FIFO** | System of record for lot depletion and **realized P&amp;L** |
| **Weighted average** | Display-only: `sum(qty_i * unit_cost_i) / sum(qty_i)` on **open** lots |

Never realize a sale against average cost while keeping FIFO lots inconsistent.

## 2. Opening a lot

On `BUY` or `OPENING_POSITION` or `STAKING_REWARD` / `BONUS` (qty &gt; 0):

```
qty = header.qty
unit_cost = (amount_native + capitalized_fees) / qty     # BUY
unit_cost = 0                                            # BONUS, STAKING_REWARD default
unit_cost = header.price_native                          # OPENING_POSITION
```

`amount_native` for BUY should equal `price * qty` within tolerance `0.01` in INR-scale 2; otherwise store the statement amount as source of truth and imply price = amount/qty.

## 3. FIFO close

On `SELL` qty Q:

```
remaining = Q
while remaining > 0:
  lot = oldest open lot for (user, account, asset) with qty_remaining > 0
  take = min(remaining, lot.qty_remaining)
  cost = take * lot.unit_cost_native
  proceeds = take * sell_unit_net   # net of sell-side fees allocated pro-rata
  realized = proceeds - cost
  write lot_closures
  lot.qty_remaining -= take
  remaining -= take
if remaining > 0: reject 422 INSUFFICIENT_QUANTITY
```

**Account-scoped lots.** Consolidated P&amp;L is the sum of account FIFO, not a global FIFO across brokers (default). A setting `pfh.lots.global-fifo=true` is FUTURE and off.

## 4. Sell-side fees

Allocate `fees_native` of the SELL across closed quantity pro-rata. Net proceeds decrease; realized P&amp;L decreases. Do not create a second FEE cash posting if fees are already in the header **unless** the cash ledger needs an explicit fee line — **default:** one cash CREDIT for `proceeds_gross - fees` (net) to keep cash identical to broker.

## 5. Splits

Ratio `new:old` = `n:m` (e.g. 2:1 split ⇒ n=2,m=1).

For each open lot:

```
qty_remaining *= n/m
unit_cost_native *= m/n
```

Product `qty * unit_cost` invariant (within 8 decimal qty). Fractional shares: keep scale 8; residual cash in lieu → `OTHER`/`FEE` if the broker paid cash.

Record `STOCK_SPLIT` transaction with `qty` = **new shares issued** (or ratio in memo + structured `split_numerator/denominator` columns in M4).

## 6. Bonus issues

`BONUS` n:m — additional shares with **zero cost**:

```
new_qty = floor_or_exact(open_qty * n / m)  # prefer exact decimal
open new lot unit_cost = 0 acquired_at = bonus time
```

Do **not** rebase old lots’ unit cost (FIFO stays honest). Weighted-average **display** drops.

## 7. Unrealized P&amp;L

```
MV = qty_remaining * mark_price (native)
cost = qty_remaining * unit_cost_native
unrealized = MV - cost
```

Mark price: last `market_prices` at or before `asOf` in the lot’s quote currency. If missing: holding status `UNPRICED` — **do not** use 0 as market (that would fake a 100% loss).

## 8. Multi-currency lots

Lots store **native** cost. INR P&amp;L:

- Realized: convert cost using FX **at acquire** (or at close — **default: cost at acquire FX, proceeds at sell FX**, i.e. includes FX gain). Alternative “isolate market vs FX” is FUTURE.
- Unrealized: cost at acquire FX, MV at **valuation** FX.

See `MULTI_CURRENCY_CALCULATION.md`.

## 9. Crypto specifics

Same FIFO per account. `STAKING_REWARD` opens zero-cost lots. Transfers between user wallets: `INTERNAL_TRANSFER` of **quantity** (asset transfer table M4) — not a taxable sale in-app; we do not implement tax lots per jurisdiction.
