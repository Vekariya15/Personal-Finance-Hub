# Database Design

**Engine:** PostgreSQL 16  
**Migrations:** Flyway (`backend/src/main/resources/db/migration`)  
**ORM:** JPA for mapping only — **never** `hibernate.ddl-auto=create/update` in production (ADR-002).

M1 ships **only** `users` and a minimal `audit_events` skeleton. Tables below are the **target model** for M2–M5.

## 1. Conventions

| Topic | Rule |
| --- | --- |
| PK | `uuid` not null |
| Tenancy | `user_id uuid not null` on all owner data |
| Money | `numeric(20, 8)` general; display/INR cash often scale 2; never `float8` |
| Quantity | `numeric(28, 8)` |
| Timestamps | `timestamptz` UTC |
| Enums | `varchar` + check constraint (easier evolution than PG enum) |
| Soft delete | `deleted_at` nullable where history must remain |
| Naming | `snake_case` tables |

## 2. Core tables (target)

### users (M1)

- `id`, `email` (citext or `lower(email)` unique), `password_hash`, `display_name`, `created_at`, `updated_at`, `enabled`.

### audit_events (M1 skeleton)

- `id`, `user_id` nullable, `action`, `entity_type`, `entity_id`, `payload jsonb`, `created_at`.
- No writers required in M1.

### platforms (M2)

User-scoped *or* global+user overlay. **Default:** user-scoped so seeds are copy-on-write:

- `id`, `user_id`, `code`, `name`, `kind` (`BROKER`, `CRYPTO_EXCHANGE`, `WALLET`, `MANUAL`, `OTHER`), `supports_equity`, `supports_mf`, `supports_crypto`, `is_active`.
- Unique `(user_id, code)`.

Seed codes: `ZERODHA`, `KOTAK_NEO`, `INDMONEY`, `CRYPTO_GENERIC`, `MANUAL`.

### accounts (M2)

- `id`, `user_id`, `platform_id`, `name`, `native_currency` char(3), `status` (`OPEN`/`CLOSED`), `history_incomplete boolean default false`, `notes`.

### assets (M2)

- `id`, `user_id`, `asset_type` (`EQUITY`,`ETF`,`MUTUAL_FUND`,`BOND`,`CRYPTO`,`CASH`,`OTHER`), `symbol`, `name`, `quote_currency`, `isin`, `exchange`.

### asset_identifiers (M2)

- Alternative symbols per platform (`platform_id`, `external_symbol`).

### transactions (M3)

- `id`, `user_id`, `account_id`, `asset_id` nullable (cash-only types), `type` (SRS catalog), `trade_time`, `qty`, `price_native`, `amount_native`, `currency`, `fees_native`, `memo`, `external_ref`, `opening_flag`, `cash_flow_override` (`INHERIT`/`EXTERNAL`/`INTERNAL`).

### cash_entries (M3)

Double-entry *lite* (personal app): one or two postings per transaction.

- `id`, `user_id`, `account_id`, `transaction_id`, `direction` (`DEBIT`/`CREDIT`) from account-cash perspective, `amount`, `currency`, `classification` (`EXTERNAL`,`INTERNAL`,`TRANSFER`), `booked_at`.

Invariant: `sum(signed cash_entries)` for a transaction matches the header’s cash intent; enforced in application + DB checks where practical.

### lots (M4)

- `id`, `user_id`, `account_id`, `asset_id`, `open_txn_id`, `qty_open`, `qty_remaining`, `unit_cost_native`, `currency`, `acquired_at`.

### lot_closures (M4)

- `id`, `lot_id`, `close_txn_id`, `qty`, `proceeds_native`, `cost_native`, `realized_pnl_native`.

### market_prices (M4)

- `id`, `user_id`, `asset_id`, `as_of`, `price`, `currency`, `source` (`MANUAL`,`PROVIDER`). Unique `(asset_id, as_of, source)`.

### fx_rates (M5)

- `id`, `base_ccy`, `quote_ccy`, `as_of_date`, `rate`, `source`. Unique `(base_ccy, quote_ccy, as_of_date, source)`.

### performance_runs (optional M5 cache)

- Inputs hash, `xirr`, `status`, `as_of`.

## 3. M1 physical schema

See Flyway `V1__users_and_audit.sql`. No financial FKs yet so M1 cannot accidentally persist fake holdings.

## 4. Indexing (when tables exist)

- `(user_id, account_id, trade_time)` on transactions
- `(user_id, account_id)` on cash_entries
- `(user_id, asset_id)` on lots where `qty_remaining > 0`

## 5. Personal bank ledger (FUTURE — do not create in M1–M5)

Suggested names to avoid clash: `bank_accounts`, `bank_transactions`, `liabilities`. **No FKs from investment `cash_entries`.**
