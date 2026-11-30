# Software Requirements Specification

**Product:** Personal Finance Hub  
**Version:** 0.1 (Milestone 0)  
**Date:** 2026-11-29  
**Status:** Baseline for M1–M6  

## 1. Purpose

Personal Finance Hub is a **single-user** application to record investment activity across brokers and asset classes, maintain an investment **cash ledger**, compute holdings and P&amp;L with **lot-accurate cost basis**, and report **money-weighted returns (XIRR)** without corrupting cash-flow classification.

It is **not** a trading terminal, not a tax-filing product (tax lots may later *inform* tax reports), and not a multi-tenant SaaS in v1.

## 2. Scope

### 2.1 In scope (product vision, M2+)

- Configurable **platforms** (Zerodha, Kotak Neo, INDmoney, crypto venues, banks-as-platforms, manual).
- Investment **accounts** (demat, trading, crypto wallets, mutual fund folios) belonging to one user.
- **Assets** (equity, ETF, mutual fund, bond, crypto, cash-equivalent) with identifiers.
- **Transactions** with a closed type set (see §6).
- **Atomic cash ledger** postings for every transaction that moves cash.
- Holdings, FIFO cost basis, realized/unrealized P&amp;L.
- Account-level and consolidated XIRR, with incomplete-history status.
- Multi-currency native amounts with INR reporting base.
- Manual market prices in MVP; pluggable `MarketDataProvider` later.
- Session-authenticated React SPA.

### 2.2 Explicitly out of scope (v1)

- Multi-user collaboration, household sharing, advisor portals.
- Live broker OAuth trading or order placement.
- Automated tax computation (STCG/LTCG schedules) — data must remain *tax-ready*, not tax-authoritative.
- Personal banking (salary, rent, credit cards) as a first-class ledger — **future bounded context**, documented only.
- Mobile native apps.
- Microservices / event mesh.

### 2.3 This workspace

Implemented as `personal-finance-hub/` inside the existing ReviewMate git workspace. ReviewMate remains independent.

## 3. Users and personas

| Persona | Description | v1 support |
| --- | --- | --- |
| Owner | The single authenticated person who owns all data | Yes |
| Future household member | Separate login sharing books | No — schema is user-scoped to allow it later |
| Import operator | Same owner using CSV/statement import | Same user |

**Default:** one user row. All financial tables include `user_id`. There is no “global” holding.

## 4. Operating environment

| Item | Baseline |
| --- | --- |
| OS (dev) | Windows 10, PowerShell |
| Backend | Spring Boot 3.5, Java 21 bytecode |
| Frontend | Chromium-class browsers; Vite 6 / React 18 |
| Database | PostgreSQL 16 |
| Deploy (later) | Single VM or container pair; SPA static + API |

## 5. Product perspectives

```mermaid
flowchart LR
  subgraph Client
    SPA[React SPA]
  end
  subgraph Monolith["Modular monolith"]
    API[Spring MVC /api/v1]
    Dom[Feature modules]
    Fly[Flyway]
  end
  PG[(PostgreSQL)]
  SPA -->|HTTPS cookie session| API
  API --> Dom
  Dom --> Fly
  Dom --> PG
```

The SPA is a **separate origin** in development (`localhost:5173` → `localhost:8080`) with CORS allow-list from configuration. Cookies use `SameSite=Lax` (or `None; Secure` if split across sites in production).

## 6. Transaction type catalog (normative)

These values are **enumerations stored as strings** (or PostgreSQL enums mapped 1:1). Business logic keys off type + cash-flow classification flags, **not** platform name.

| Type | Meaning | Typical cash effect |
| --- | --- | --- |
| `BUY` | Acquire quantity | Cash **out** (external or from account cash) |
| `SELL` | Dispose quantity | Cash **in to the investment account**; **not** a withdrawal from the portfolio |
| `DIVIDEND` | Cash dividend / interest classified as income | Cash **in** (usually internal unless paid out) |
| `DEPOSIT` | External money **into** the investment account | External inflow |
| `WITHDRAWAL` | External money **out of** the investment account | External outflow |
| `INTERNAL_TRANSFER` | Between the user’s investment accounts | Net zero consolidated; account-level legs |
| `FEE` | Brokerage, DP, GST on charges, network fees | Cash out (usually internal expense) |
| `STOCK_SPLIT` | Quantity adjustment, cost reallocated | No cash |
| `BONUS` | Bonus issue / stock dividend | No cash (cost of new lots = 0 unless specified) |
| `STAKING_REWARD` | Crypto staking / similar | Quantity in; cash optional |
| `OPENING_POSITION` | Seed holding when history is incomplete | Optional reconstructed cash; flags incomplete XIRR |
| `OTHER` | Explicit escape hatch with required memo | User-classified cash flags |

Platform-specific labels from statements (“EQ delivery”, “CNC”, “UPI payout”) **map to these types in an importer**, never in core services.

## 7. Key capabilities (traceability)

| ID | Capability | Detail doc |
| --- | --- | --- |
| C-AUTH | Register/login/logout, session cookie | API, security architecture |
| C-PLAT | CRUD platforms as master data | Module boundaries |
| C-ACCT | Investment accounts per platform | Database design |
| C-ASSET | Asset master + identifiers | Database design |
| C-TXN | Transaction capture + atomic cash postings | Portfolio rules |
| C-HOLD | Holdings from lots | Cost basis |
| C-XIRR | Account and consolidated XIRR | XIRR doc |
| C-FX | Native + INR reporting | Multi-currency |
| C-MKT | Manual prices; provider SPI | Backend architecture |
| C-PF | Personal bank ledger (future) | Assumptions |

## 8. Assumptions (reversible defaults)

Documented fully in `docs/decisions/ASSUMPTIONS_AND_OPEN_QUESTIONS.md`. Headline defaults:

- Base reporting currency **INR**.
- Lot method **FIFO** for realized P&amp;L; weighted average is **display-only**.
- Calendar **UTC storage**, display in `Asia/Kolkata` unless user setting exists.
- Quantity scale: 8 decimal places; INR money scale: 2; crypto quote coins may use 8.
- Opening positions mark the account (or asset) as **incomplete history** for XIRR until the user confirms a full reconstruction.

## 9. Constraints

- No secrets in source control.
- No `float`/`double` for money or FX rates used in valuation (rates stored as `NUMERIC`).
- No Hibernate `ddl-auto=update/create` in production.
- Modular **monolith**, not microservices.
- Controllers do not expose JPA entities.

## 10. Acceptance for M0/M1

- This SRS and sibling docs exist with real content (not headings-only).
- Backend boots, Flyway applies `users` (+ optional audit skeleton), health is UP.
- Frontend boots with navigation placeholders and empty/loading/error dashboard states **without fake portfolio figures**.
- Session auth foundation compiles and has smoke tests.
