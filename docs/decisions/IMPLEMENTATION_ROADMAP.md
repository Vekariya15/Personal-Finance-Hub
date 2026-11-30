# Implementation Roadmap

| Milestone | Goal | Deliverables |
| --- | --- | --- |
| **M0** | Design | This `docs/` tree |
| **M1** | Foundation | Spring Boot + React shells, users, session, Flyway, health, CI |
| **M2** | Reference data | Platforms, accounts, assets APIs + UI CRUD |
| **M3** | Ledger | Transactions + cash_entries atomic posting; types; opening flags |
| **M4** | Positions | Lots FIFO, holdings UI, manual prices, `MarketDataProvider` |
| **M5** | Performance & FX | XIRR, INR reporting, incomplete status, valuation |
| **M6** | Imports & polish | CSV adapters per platform (mapping only), reports, hardening |
| **FUTURE** | Personal finance | Bank ledger, income/expense/liabilities, transfer-to-broker |
| **FUTURE** | Live quotes | Provider adapters; still no broker-specific *core* logic |
| **FUTURE** | Spring Session JDBC, ArchUnit, tax reports | |

## M1 exit criteria

- `backend` starts against compose Postgres; Flyway `V1` applied.
- `frontend` starts; nav placeholders; dashboard empty/error/loading without fake NAV.
- Auth register/login/logout/me work with cookies.
- Tests green (Testcontainers skipped only if Docker down).
- Prod profile `ddl-auto=none`.

## Sequencing constraint

Do not implement income/expense/liability modules before the investment ledger is trustworthy (after M3–M5).
