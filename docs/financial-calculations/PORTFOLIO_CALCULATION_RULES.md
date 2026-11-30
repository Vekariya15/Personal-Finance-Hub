# Portfolio Calculation Rules

These rules are **normative**. Implementation in M4–M5 must follow them. Tests are the specification’s executable form.

## 1. Two books, two questions

| Question | Book | Typical formula |
| --- | --- | --- |
| What do I hold and what did it cost? | Lots + cash ledger | FIFO remaining qty × unit cost; cash balance |
| What return did I earn on money I put in? | **External** cash flows + valuations | XIRR / money-weighted |

Mixing these is the most common retail-tracker bug: treating a **sale** as “I took money out of the portfolio”.

## 2. External vs internal cash flows

```mermaid
flowchart TB
  subgraph external [External - XIRR cash flows]
    D[DEPOSIT from bank / salary / UPI in]
    W[WITHDRAWAL to bank]
    Dx[Dividend paid out of the brokerage to bank]
  end
  subgraph internal [Internal - NOT XIRR at account if cash stays]
    B[BUY]
    S[SELL proceeds]
    F[FEE]
    Div[Dividend credited to broker cash]
    ST[STAKING_REWARD quantity]
  end
  Bank[Personal bank - future] --> D
  W --> Bank
  S --> BrokerCash[Account cash]
  BrokerCash --> B
  BrokerCash --> W
```

**Definitions**

- **External inflow:** value that entered the *investment system* from outside (user’s bank, salary, another non-tracked wallet). Default types: `DEPOSIT`; `OPENING_POSITION` cash if the user treats seed capital as a contribution; dividends only if `cash_flow_override=EXTERNAL` or `paid_externally`.
- **External outflow:** value that left the investment system. Default: `WITHDRAWAL`.
- **Internal:** rearrangements of capital already inside the tracked accounts: `BUY`, `SELL`, `FEE`, in-account `DIVIDEND`, `INTERNAL_TRANSFER` (see scope), splits/bonuses.

### 2.1 Sale is never a withdrawal

| Event | Account cash | Holdings | External XIRR flow |
| --- | --- | --- | --- |
| SELL 10 shares | +proceeds − fees | −10 | **none** |
| WITHDRAWAL of those proceeds | −cash | 0 | **outflow = amount** |

Until withdrawal (or transfer out of the consolidation perimeter), proceeds continue to earn (or sit as cash) **inside** the portfolio.

### 2.2 Buy is never a contribution

Funding must be modeled as `DEPOSIT` (or opening contribution) **then** `BUY`. If a user records only `BUY` with “I paid from bank”, the importer **must** synthesize a deposit (or mark the buy’s cash as external via override). Default UI: two steps.

## 3. Account vs consolidated

```mermaid
flowchart LR
  subgraph A [Account A Zerodha]
    CA[Cash A]
    HA[Holdings A]
  end
  subgraph B [Account B INDmoney]
    CB[Cash B]
    HB[Holdings B]
  end
  T[INTERNAL_TRANSFER]
  CA --> T --> CB
```

| Scope | Cash flows for XIRR | Transfers |
| --- | --- | --- |
| **Single account** | External to *that* account, including transfers in/out | `INTERNAL_TRANSFER` **is** an external flow *for that account* |
| **Consolidated (all investment accounts)** | External to the *set* | Transfers **net to zero** and are omitted |

Valuation at `asOf`: mark holdings (market × qty) + investment cash balances, converted to INR (see multi-currency doc).

Cash in *personal bank* is **not** in investment NAV.

## 4. NAV identity

For a scope S at time t:

```
NAV(S, t) = Σ market_value(open lots in S, t) + Σ cash_balance(accounts in S, t)
```

All in native currency first, then FX to reporting currency.

Cash balance:

```
cash(account) = Σ CREDIT amounts − Σ DEBIT amounts
```

in that account’s cash currency (multi-ccy cash: one bucket per currency).

## 5. Corporate actions (summary)

| Type | Holdings | Cost | Cash |
| --- | --- | --- | --- |
| STOCK_SPLIT ratio r | qty × r | unit cost / r | none |
| BONUS n:m | extra qty | new lots cost 0; average display changes | none |
| DIVIDEND cash | none | none | credit; classification internal by default |
| STAKING_REWARD | +qty | lot cost 0 (income) | none unless token sold |

Details: `COST_BASIS_AND_PNL.md`.

## 6. Opening positions & incomplete history

`OPENING_POSITION` establishes qty and unit cost **as of** `trade_time` without implying that historical buys occurred in-system.

Effects:

1. Lots open as if purchased at stated cost.
2. Account (or asset-in-account) `history_incomplete = true`.
3. XIRR status `INCOMPLETE_HISTORY` unless the user sets `history_reconstructed=true` after supplying a contribution series they trust.

Optional: pair opening lots with a single synthetic `DEPOSIT` = cost of openings + opening cash. That deposit is a **modeling choice** (default **on** for NAV consistency, flagged synthetic).

## 7. Fees

Default: `FEE` reduces account cash (internal). For buys, transaction `fees_native` **increase lot cost** (capitalized) unless the user setting `pfh.fees.treat-as-expense=true` (then fee is expense, not in cost). **Default: capitalize commissions into FIFO cost; show expense fees (DP AMC) as FEE lines.**

## 8. What we will never do

- Use `SELL` amount as XIRR outflow.
- Use `BUY` amount as XIRR inflow.
- Average-cost as the realized P&amp;L engine.
- Convert to INR and **drop** native amounts.
- Fill dashboards with placeholder NAVs.
