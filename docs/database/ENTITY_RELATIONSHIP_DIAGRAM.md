# Entity-Relationship Diagram

Target model (M2–M5). M1 implements `users` and `audit_events` only.

```mermaid
erDiagram
  users ||--o{ audit_events : "optional actor"
  users ||--o{ platforms : owns
  users ||--o{ accounts : owns
  users ||--o{ assets : owns
  users ||--o{ transactions : owns
  users ||--o{ cash_entries : owns
  users ||--o{ lots : owns
  users ||--o{ market_prices : owns

  platforms ||--o{ accounts : "broker/venue"
  platforms ||--o{ asset_identifiers : "external symbol"

  accounts ||--o{ transactions : books
  accounts ||--o{ cash_entries : "investment cash"
  accounts ||--o{ lots : holds

  assets ||--o{ asset_identifiers : identified
  assets ||--o{ transactions : "instrument"
  assets ||--o{ lots : "open lots"
  assets ||--o{ market_prices : quoted

  transactions ||--|{ cash_entries : "atomic postings"
  transactions ||--o{ lots : opens
  lots ||--o{ lot_closures : depletes
  transactions ||--o{ lot_closures : closes

  users {
    uuid id PK
    varchar email
    varchar password_hash
    varchar display_name
    boolean enabled
    timestamptz created_at
  }

  platforms {
    uuid id PK
    uuid user_id FK
    varchar code
    varchar name
    varchar kind
    boolean is_active
  }

  accounts {
    uuid id PK
    uuid user_id FK
    uuid platform_id FK
    varchar name
    char native_currency
    boolean history_incomplete
    varchar status
  }

  assets {
    uuid id PK
    uuid user_id FK
    varchar asset_type
    varchar symbol
    varchar quote_currency
  }

  transactions {
    uuid id PK
    uuid user_id FK
    uuid account_id FK
    uuid asset_id FK
    varchar type
    timestamptz trade_time
    numeric qty
    numeric amount_native
    varchar currency
  }

  cash_entries {
    uuid id PK
    uuid transaction_id FK
    uuid account_id FK
    varchar direction
    numeric amount
    varchar classification
  }

  lots {
    uuid id PK
    uuid asset_id FK
    uuid account_id FK
    numeric qty_remaining
    numeric unit_cost_native
  }

  lot_closures {
    uuid id PK
    uuid lot_id FK
    uuid close_txn_id FK
    numeric qty
    numeric realized_pnl_native
  }

  market_prices {
    uuid id PK
    uuid asset_id FK
    timestamptz as_of
    numeric price
    varchar source
  }

  fx_rates {
    uuid id PK
    char base_ccy
    char quote_ccy
    date as_of_date
    numeric rate
  }
```

## Transaction type × cash posting (conceptual)

```mermaid
flowchart LR
  BUY -->|debit account cash INTERNAL| CASH[(cash_entries)]
  SELL -->|credit account cash INTERNAL| CASH
  DEPOSIT -->|credit EXTERNAL| CASH
  WITHDRAWAL -->|debit EXTERNAL| CASH
  FEE -->|debit INTERNAL| CASH
  INTERNAL_TRANSFER -->|pair of TRANSFER| CASH
  STOCK_SPLIT -->|no cash| NONE[lots only]
  OPENING_POSITION -->|optional reconstructed| CASH
```
