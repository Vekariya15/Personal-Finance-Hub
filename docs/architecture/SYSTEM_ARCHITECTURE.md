# System Architecture

## 1. Style

**Modular monolith** (Spring Boot) + **separate React SPA**. One deployable API, one database, in-process module boundaries. This is ADR-001.

Not used: microservices, Kafka, CQRS-as-default, GraphQL (REST `/api/v1` only in v1).

## 2. Context

```mermaid
flowchart TB
  User[Owner in browser]
  SPA[Vite React SPA]
  API[Personal Finance Hub API]
  PG[(PostgreSQL 16)]
  MDP[MarketDataProvider SPI]
  Manual[Manual prices table]
  FutureAPI[Future NSE / Yahoo / crypto APIs]

  User --> SPA
  SPA -->|HTTPS + session cookie| API
  API --> PG
  API --> MDP
  MDP --> Manual
  MDP -.-> FutureAPI
```

Personal bank ledger (salary, EMIs) is a **future context** sharing `users` and possibly `fx_rates`, not the investment cash ledger.

## 3. Runtime (local M1)

```mermaid
flowchart LR
  subgraph host [Developer machine]
    FE[Node Vite :5173]
    BE[Spring Boot :8080]
  end
  subgraph docker [docker compose]
    PG[(postgres:16)]
  end
  FE -->|proxy or CORS + cookies| BE
  BE --> PG
```

## 4. Logical modules

```mermaid
flowchart TB
  subgraph api [HTTP]
    C[Controllers / DTOs]
  end
  subgraph app [Application]
    U[user]
    S[security]
    P[platform]
    A[account]
    AS[asset]
    T[transaction]
    CA[cash]
    PO[portfolio]
    PE[performance]
    M[marketdata]
    FX[currency]
  end
  subgraph shared [Shared]
    CM[common: Money, ids, errors]
    CFG[config]
  end
  C --> app
  T --> CA
  PO --> T
  PE --> CA
  PE --> PO
  PO --> M
  PO --> FX
  app --> CM
  app --> CFG
```

Rules:

- `performance` depends on cash-flow classification, not on raw SELL = outflow.
- `platform` is reference data. `transaction` does not import `zerodha` packages.
- `cash` (investment) must not call a future `personalfinance` bank module; the reverse may later *transfer* via an explicit anti-corruption service.

## 5. Transaction + cash atomicity

```mermaid
sequenceDiagram
  participant UI as SPA
  participant API as TransactionService
  participant DB as PostgreSQL
  UI->>API: POST transaction (BUY)
  API->>DB: BEGIN
  API->>DB: insert transactions
  API->>DB: insert lots / quantity legs
  API->>DB: insert cash_entries (debit cash)
  alt insufficient data or invariant fail
    API->>DB: ROLLBACK
    API-->>UI: 422 Problem Details
  else
    API->>DB: COMMIT
    API-->>UI: 201 TransactionResponse
  end
```

## 6. Authn/z

```mermaid
sequenceDiagram
  participant B as Browser
  participant API as Spring Security
  B->>API: POST /api/v1/auth/login
  API-->>B: Set-Cookie JSESSIONID HttpOnly
  B->>API: GET /api/v1/auth/me Cookie
  API-->>B: 200 UserResponse
```

Authorization in v1: **the session user owns all rows**. Every query filters `user_id = principal.id`. No role model beyond `ROLE_USER` (optional `ROLE_BOOTSTRAP`).

## 7. Configuration

| Concern | Source |
| --- | --- |
| DB URL, user | env |
| CORS origins | `PFH_CORS_ORIGINS` |
| Cookie secure/same-site | profile + env |
| Hibernate ddl-auto | `validate` (local), `none` (prod) |
| Market provider | `pfh.market.provider=manual` |

## 8. Deployment sketch (post-M1)

Single JVM + nginx/caddy for SPA static files, PostgreSQL managed or compose. Horizontal scale requires Spring Session JDBC (planned; M1 may use servlet memory sessions with a documented limit).
