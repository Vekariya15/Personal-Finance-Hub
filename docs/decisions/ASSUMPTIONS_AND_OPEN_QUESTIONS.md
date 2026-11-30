# Assumptions and Open Questions

Ambiguities are given **reversible defaults** so implementation is not blocked.

## Assumptions (defaults)

| ID | Assumption | Reversal path |
| --- | --- | --- |
| A1 | Single user, user-scoped rows | Add household later via membership table |
| A2 | Reporting currency INR | `pfh.reporting-currency` |
| A3 | Display timezone Asia/Kolkata; storage UTC | User setting |
| A4 | FIFO per account, not global | Flag later |
| A5 | Capitalize buy commissions into lots | Settings |
| A6 | Dividends internal (stay in broker cash) | `cash_flow_override` |
| A7 | Register does not auto-login | Change API |
| A8 | Servlet memory sessions in M1 | Spring Session JDBC |
| A9 | Spring Boot **3.5.16** (last OSS 3.x). Current OSS line on 2026-11-29 is **4.1.x**; stay on 3.5 for alignment with “3.x + Java 21” request | Bump parent POM |
| A10 | Java **language 21**; authoring JDK may be 23 | Install Temurin 21 for CI |
| A11 | npm not pnpm | Delete lockfile and switch |
| A12 | CSRF on for cookie API | Tighten SPA |
| A13 | Opening position synthesizes contribution cash by default | User checkbox |
| A14 | Excel XIRR sign convention | Document in UI help |
| A15 | Platforms user-scoped copies of seeds | Global catalog table |
| A16 | No demo financial seed in M1 | Labeled `DEMO` profile later |
| A17 | Health endpoint unauthenticated | Lock down in prod via actuator security |
| A18 | OpenAPI unauthenticated in local | Disable in prod |

## Open questions (non-blocking)

| ID | Question | Interim |
| --- | --- | --- |
| Q1 | India tax lot vs FIFO vs we-and-they | Engine FIFO; tax reports FUTURE |
| Q2 | Mutual fund average vs FIFO | FIFO engine; show average |
| Q3 | Corporate action fractional cash | OTHER + memo |
| Q4 | US stocks on INDmoney vs independent account | User creates accounts |
| Q5 | Peg USDT to USD 1:1 | Yes until USDTUSD rate exists |
| Q6 | Multi-instance deploy | Not M1 |
| Q7 | Argon2 vs BCrypt | BCrypt M1 |
| Q8 | Spring Boot 4 migration | Track as chore after M1 |

## Environment snapshot (authoring, 2026-11-29)

See root README. Java was not on PATH; OpenJDK 23.0.2 used to compile `--release 21`.
