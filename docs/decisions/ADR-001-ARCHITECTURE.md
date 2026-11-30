# ADR-001: Modular monolith + separate React SPA

**Status:** Accepted  
**Date:** 2026-11-29  

## Context

The product needs clear financial module boundaries, a modern UI, and years of extension, but a single operator (the owner) and a single database. Microservices would add ops cost without scaling need.

## Decision

1. One Spring Boot application (modular packages by feature).
2. One React SPA (Vite) as a separate build, talking HTTP `/api/v1`.
3. One PostgreSQL database.

## Consequences

- Independent UI deploy/static hosting later.
- CORS and cookie configuration required in local split-origin mode.
- In-process transactions for atomic cash+lots.
- Module boundaries are social/package-level, not network; enforce with reviews and (later) ArchUnit.

## Alternatives rejected

- Next.js full-stack: couples UI to Node; Java is preferred for `BigDecimal` domain.
- Microservices per module: operationally unjustified.
- Server-rendered Thymeleaf only: weaker long-term UI velocity.
