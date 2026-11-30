# Functional Requirements

**Trace IDs** use `FR-xx-nnn`. Priority: **M1** (this run), **M2–M6** (later), **FUTURE**.

## FR-01 Identity and session

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-01-001 | A user can register with email + password. Email is unique, case-insensitive. | M1 |
| FR-01-002 | A user can log in; the server issues an **HttpOnly** session cookie. Credentials are not stored in the SPA. | M1 |
| FR-01-003 | A user can log out; the session is invalidated server-side. | M1 |
| FR-01-004 | `GET /api/v1/auth/me` returns the current principal or 401. | M1 |
| FR-01-005 | Passwords are hashed with BCrypt (work factor ≥ 12) or Argon2id. | M1 |
| FR-01-006 | Unauthenticated API calls (except health, OpenAPI if enabled, register/login) return RFC 7807 401. | M1 |

## FR-02 Navigation shell (SPA)

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-02-001 | App chrome: sidebar + top bar. | M1 |
| FR-02-002 | Placeholder routes: Dashboard, Portfolio, Holdings, Transactions, Brokers & Accounts, Assets, Analytics, Cash, Crypto, Reports, Personal Finance (coming soon), Settings. | M1 |
| FR-02-003 | Dashboard shows empty / loading / error states. **No fabricated NAV or XIRR.** | M1 |

## FR-03 Platforms (master data)

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-03-001 | Platforms are configurable records (code, display name, asset-class capabilities, active flag). Seed examples: Zerodha, Kotak Neo, INDmoney, generic Crypto, Manual. | M2 |
| FR-03-002 | Core domain services **must not** branch on platform code. Import adapters may. | M2 |
| FR-03-003 | User can deactivate a platform without deleting historical accounts. | M2 |

## FR-04 Accounts

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-04-001 | User creates investment accounts bound to a platform, with native currency and display name. | M2 |
| FR-04-002 | Account may be flagged `history_incomplete` (opening positions / partial import). | M3 |
| FR-04-003 | Closed accounts remain in reports but reject new transactions. | M3 |

## FR-05 Assets

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-05-001 | Assets have type, symbol, name, quote currency, optional ISIN/exchange. | M2 |
| FR-05-002 | Same economic asset may appear on multiple platforms via identifiers; holdings roll up by canonical asset when linked. | M4 |

## FR-06 Transactions and cash

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-06-001 | User records transactions using the normative type set in the SRS §6. | M3 |
| FR-06-002 | Persist **header + legs** in one DB transaction: instrument movement and cash ledger postings. | M3 |
| FR-06-003 | `SELL` credits account cash; it is **never** classified as `WITHDRAWAL`. | M3 |
| FR-06-004 | `DEPOSIT` / `WITHDRAWAL` are the only default **external** cash flows for XIRR (plus optional dividend payout if configured as external). | M3 |
| FR-06-005 | `INTERNAL_TRANSFER` posts two legs, net zero at consolidated level. | M3 |
| FR-06-006 | `OPENING_POSITION` sets incomplete-history unless the user marks reconstruction complete. | M3 |
| FR-06-007 | Splits and bonuses adjust quantity and lots without cash unless a fractional-cash residual is recorded as `OTHER`/`FEE`. | M4 |

## FR-07 Portfolio and holdings

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-07-001 | Holdings = open lots aggregated by account and asset. | M4 |
| FR-07-002 | Realized P&amp;L uses **FIFO** lots. | M4 |
| FR-07-003 | Weighted-average cost may be shown as a **display metric only**. | M4 |
| FR-07-004 | Account view vs consolidated view are both first-class. | M4 |

## FR-08 Performance (XIRR)

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-08-001 | XIRR uses external cash flows + terminal valuation (and initial valuation if a window is specified). | M5 |
| FR-08-002 | Solver: Newton–Raphson with bisection fallback; document non-convergence. | M5 |
| FR-08-003 | Incomplete history yields status `INCOMPLETE_HISTORY` (value may still be computed if the user opts in). | M5 |

## FR-09 Market data

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-09-001 | MVP: user-entered prices and as-of timestamps. | M4 |
| FR-09-002 | `MarketDataProvider` SPI for future Yahoo/NSE/CoinGecko adapters. Domain never calls HTTP vendors directly. | M4 (interface), later adapters |

## FR-10 Currency

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-10-001 | Store amounts in the transaction’s native currency. | M3 |
| FR-10-002 | Reporting currency default INR; historical FX for realized conversion; valuation FX for mark-to-market. | M5 |

## FR-11 Personal finance (bank ledger)

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-11-001 | UI advertises “coming soon”. No income/expense/liability modules in M1–M5. | M1 shell / FUTURE domain |

## FR-12 Observability

| ID | Requirement | Milestone |
| --- | --- | --- |
| FR-12-001 | `/actuator/health` is public (liveness). | M1 |
| FR-12-002 | OpenAPI documents `/api/v1`. | M1 |
