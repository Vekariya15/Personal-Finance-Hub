# ADR-002: PostgreSQL + Flyway; no Hibernate DDL in production

**Status:** Accepted  
**Date:** 2026-11-29  

## Context

Financial schemas evolve (lots, FX, imports). Hibernate `ddl-auto=update` drifts, cannot rename safely, and is dangerous in production.

## Decision

- PostgreSQL 16 as the system of record.
- Flyway versioned SQL is the **only** schema mutator in deployed environments.
- JPA `ddl-auto`:
  - `validate` in local/test once migrations exist
  - `none` in `prod` profile (**mandatory**)
- Never `create`, `create-drop`, or `update` in prod.

## Consequences

- Migrations are reviewed like code.
- Failed deploys do not silently reshape tables.
- Testcontainers applies the same Flyway scripts.

## Alternatives rejected

- Liquibase: Flyway is simpler for SQL-first.
- Schema-per-tenant: single-user start.
- NoSQL for transactions: weak invariants.
