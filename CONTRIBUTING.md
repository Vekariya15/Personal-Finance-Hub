# Contributing to Personal Finance Hub

This repository subtree is designed for years of extension. Prefer small, reviewable changes that respect module boundaries and financial invariants.

## Before you write code

1. Read `docs/decisions/IMPLEMENTATION_ROADMAP.md` and the relevant ADR.
2. If you change money, lots, XIRR, or FX behaviour, update the matching file under `docs/financial-calculations/` in the **same change**.
3. Do not introduce broker-specific business logic. Add or configure a **platform** row and optional import adapter instead.

## Local development

- Package manager for the SPA: **npm** (use `frontend/package-lock.json`; do not mix in pnpm/yarn lockfiles).
- Backend: Maven Wrapper only (`backend/mvnw` / `backend/mvnw.cmd`).
- Copy variables from `.env.example`. Never commit secrets.
- PostgreSQL via `docker compose up -d postgres` from `personal-finance-hub/`.

## Code layout

| Area | Convention |
| --- | --- |
| Backend packages | Feature modules under `com.personalfinancehub.*` |
| API types | Request/response DTOs only — JPA entities never leave the persistence layer |
| Controllers | Thin: validate HTTP, call application services, map errors |
| Money | `BigDecimal` + explicit `MathContext` / scale; never `double` |
| Frontend | Feature folders under `src/features/*`; shared UI in `src/components` |

## Tests

- Backend: JUnit 5. Health and security smoke tests must stay green. Prefer Testcontainers when Docker is available; tests must skip cleanly otherwise.
- Frontend: Vitest + React Testing Library. Cover layout chrome and empty/error states. **Do not** invent portfolio numbers in tests that pretend to be calculation outputs.
- No mock prices in calculation engines. Fixtures used only in unit tests of math, labeled as such.

## Pull requests

- One milestone slice or one invariant per PR when possible.
- Include Flyway migrations as new versioned files; never rewrite applied versions.
- Production profile must keep `spring.jpa.hibernate.ddl-auto=none`.

## What not to do

- JWT in `localStorage` / `sessionStorage`
- Hibernate schema generation in production
- Treating SELL proceeds as `WITHDRAWAL`
- Scattering Zerodha/Kotak/INDmoney conditionals through services
- Committing `.env`, credentials, or live brokerage statements
