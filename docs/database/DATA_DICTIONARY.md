# Data Dictionary

Types follow PostgreSQL. **M1 physical columns** are marked. Others are target.

## users (M1)

| Column | Type | Null | Description |
| --- | --- | --- | --- |
| id | uuid | no | PK |
| email | varchar(320) | no | Unique; stored lowercase |
| password_hash | varchar(255) | no | BCrypt/Argon2 hash |
| display_name | varchar(120) | no | |
| enabled | boolean | no | Default true |
| created_at | timestamptz | no | |
| updated_at | timestamptz | no | |

## audit_events (M1 skeleton)

| Column | Type | Null | Description |
| --- | --- | --- | --- |
| id | uuid | no | PK |
| user_id | uuid | yes | FK users |
| action | varchar(64) | no | e.g. `USER_REGISTERED` |
| entity_type | varchar(64) | yes | |
| entity_id | uuid | yes | |
| payload | jsonb | yes | Non-secret metadata |
| created_at | timestamptz | no | |

## platforms (M2)

| Column | Type | Description |
| --- | --- | --- |
| id | uuid | PK |
| user_id | uuid | Owner |
| code | varchar(32) | Stable key `ZERODHA` |
| name | varchar(120) | Display |
| kind | varchar(32) | BROKER / CRYPTO_EXCHANGE / WALLET / MANUAL / OTHER |
| supports_equity | boolean | Capability flags, not logic branches in core |
| supports_mf | boolean | |
| supports_crypto | boolean | |
| is_active | boolean | Soft hide |
| created_at / updated_at | timestamptz | |

## accounts (M2)

| Column | Type | Description |
| --- | --- | --- |
| platform_id | uuid | FK |
| name | varchar(120) | “Zerodha equity” |
| native_currency | char(3) | ISO 4217 or `XXX` crypto convention documented |
| status | varchar(16) | OPEN / CLOSED |
| history_incomplete | boolean | Opening positions / partial CSV |
| notes | text | |

## assets (M2)

| Column | Type | Description |
| --- | --- | --- |
| asset_type | varchar(32) | EQUITY, ETF, MUTUAL_FUND, BOND, CRYPTO, CASH, OTHER |
| symbol | varchar(64) | User-facing |
| name | varchar(200) | |
| quote_currency | char(3) | Price currency |
| isin | varchar(12) | Optional |
| exchange | varchar(16) | NSE, BSE, NASDAQ, CHAIN, etc. |

## transactions (M3)

| Column | Type | Description |
| --- | --- | --- |
| type | varchar(32) | BUY, SELL, DIVIDEND, DEPOSIT, WITHDRAWAL, INTERNAL_TRANSFER, FEE, STOCK_SPLIT, BONUS, STAKING_REWARD, OPENING_POSITION, OTHER |
| trade_time | timestamptz | Economic time |
| qty | numeric(28,8) | Signed by convention: **always ≥ 0**; direction implied by type |
| price_native | numeric(20,8) | Unit price in `currency` |
| amount_native | numeric(20,8) | Gross cash excluding fees unless importer says otherwise — **fees_native separate** |
| fees_native | numeric(20,8) | |
| currency | char(3) | Native |
| opening_flag | boolean | True for OPENING_POSITION or reconstructed |
| cash_flow_override | varchar(16) | INHERIT / EXTERNAL / INTERNAL |
| external_ref | varchar(128) | Broker order id |
| memo | text | Required for OTHER |

## cash_entries (M3)

| Column | Type | Description |
| --- | --- | --- |
| direction | varchar(8) | DEBIT = cash leaves account; CREDIT = cash enters |
| amount | numeric(20,8) | Always ≥ 0 |
| classification | varchar(16) | EXTERNAL, INTERNAL, TRANSFER |
| booked_at | timestamptz | Usually = trade_time |

## lots / lot_closures (M4)

See DATABASE_DESIGN.md. `unit_cost_native` includes allocated fees per policy in COST_BASIS_AND_PNL.md.

## market_prices (M4)

Manual MVP. `source = MANUAL`.

## fx_rates (M5)

`rate` = units of `quote_ccy` per 1 `base_ccy` **or** documented inverse; **default:** quote per 1 unit of base (`USDINR = 83.12` means 1 USD = 83.12 INR).

## Forbidden types

`real`, `double precision`, `float` for money, qty, prices, FX, XIRR.
