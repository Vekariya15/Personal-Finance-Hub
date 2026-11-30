# Module Boundaries

## Ownership

| Module | Owns | May call | Must not |
| --- | --- | --- | --- |
| `common` | Money, Quantity, ids, clocks, problem types | JDK only | Everything else |
| `config` | Spring beans, properties | common | domain rules |
| `security` | Authn, session, password | user (UserDetails) | financial calcs |
| `user` | User aggregate | common | platforms |
| `platform` | Platform master data | user (user_id) | transaction math |
| `account` | Investment accounts | platform, user | XIRR internals |
| `asset` | Asset master, identifiers | user | cash |
| `transaction` | Transaction header + type mapping | account, asset, cash (same TX) | HTTP vendors |
| `cash` | Investment cash ledger | account | personal bank tables |
| `portfolio` | Lots, holdings, FIFO engine | transaction, cash, asset | performance solver |
| `performance` | XIRR, cash-flow selection | cash, portfolio (valuation) | lot mutation |
| `marketdata` | Quotes, provider SPI | asset | transactions |
| `currency` | FX series, conversion services | common | lots |
| `personalfinance` (FUTURE) | Bank accounts, income, expenses, liabilities | user, currency | investment `cash` tables |

## Platform isolation

```mermaid
flowchart LR
  subgraph core [Core domain - platform agnostic]
    Txn[transaction]
    Cash[cash]
    Port[portfolio]
  end
  subgraph ref [Reference]
    Plat[platform]
  end
  subgraph adapters [Import adapters M6]
    Z[ZerodhaCsvAdapter]
    K[KotakNeoAdapter]
    I[INDmoneyAdapter]
    C[CryptoCsvAdapter]
  end
  Plat --> Account
  Account[account] --> Txn
  Z --> Txn
  K --> Txn
  I --> Txn
  C --> Txn
  Txn --> Cash
  Txn --> Port
```

Adapters translate *external* columns into the canonical transaction type enum. Core never reads “Zerodha”.

## Cash-flow classification vs type

`performance` consumes **classified cash flows**, not raw types:

| Type | Default external? | Notes |
| --- | --- | --- |
| DEPOSIT | Yes (in) | |
| WITHDRAWAL | Yes (out) | |
| BUY | No | Internal deployment of account cash **unless** “buy with external cash, no deposit recorded” — discouraged; importer should insert DEPOSIT+BUY |
| SELL | No | Internal; proceeds sit in account cash |
| DIVIDEND | Default **no** (reinvested/held in account); user flag `paid_externally` makes it external inflow |
| FEE | No | Reduces account cash |
| INTERNAL_TRANSFER | No at consolidated; yes at account (out/in pair) |
| OPENING_POSITION | Optional reconstructed; marks incomplete |

## Investment vs personal bank

```mermaid
flowchart TB
  subgraph inv [Investment bounded context]
    IA[Broker cash]
    H[Holdings]
  end
  subgraph bank [Personal finance FUTURE]
    BA[Savings / salary account]
    EXP[Expenses]
  end
  BA -.->|explicit TransferToBroker use case| IA
```

A UPI payout from Zerodha is `WITHDRAWAL` on the investment ledger. Recording the same rupees as income in the bank ledger is a **separate** future posting, never an implicit dual-write in M3.

## Allowed cycles

None. If `portfolio` needs XIRR, it asks `performance` via application service at the API layer, not a domain cycle.
