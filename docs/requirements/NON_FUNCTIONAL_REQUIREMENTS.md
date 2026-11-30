# Non-Functional Requirements

## NFR-01 Accuracy and precision

- Monetary values: `java.math.BigDecimal` / PostgreSQL `NUMERIC`. **Forbidden:** `float`, `double`, JavaScript `number` for money in calculation paths.
- Rounding: documented per operation in ADR-003. Default INR cash: scale 2, `HALF_EVEN` (bankers) for FX conversion; brokerage-style `HALF_UP` for fee lines matching statements when importing.
- XIRR rates stored as `NUMERIC(18, 10)` (decimal, not percent) plus a display percent at scale 4.
- Quantity: `NUMERIC(28, 8)` default.

## NFR-02 Integrity

- ACID transactions for “instrument + cash ledger”.
- Foreign keys and `user_id` isolation on every financial table.
- Flyway is the only schema mutator in deployed environments.

## NFR-03 Security

- Session cookie: `HttpOnly`, `Secure` in production, `SameSite` configurable (`Lax` default).
- CSRF: Cookie token (double-submit) for cookie-authenticated browsers; SPA reads the CSRF cookie and sends the header.
- Password hashing: BCrypt cost ≥ 12 (M1). Argon2id is an allowed upgrade (ADR).
- CORS origin allow-list from environment; no `* ` with credentials.
- Secrets only via env / secret manager.
- SQL via bind parameters (JPA/JDBC). No string-concatenated queries.

## NFR-04 Performance (guidance, not SLAs yet)

- Single-user: p95 read of holdings for ≤ 5,000 transactions &lt; 500 ms locally on PostgreSQL 16.
- XIRR computed on demand or cached with invalidation on new transactions/prices — cache is optional until M5.
- No N+1 on holdings screens: fetch lots in bulk.

## NFR-05 Availability and operations

- Health endpoint for compose/k8s probes.
- Stateless app processes (session in JDBC or server memory for M1 local; JDBC session recommended before multi-instance).
- Backups: PostgreSQL volume; RPO/RTO undefined for personal v1 (default: nightly dump — operator choice).

## NFR-06 Usability

- Empty states explain *what to do next* (add account, import, enter price) without fake charts.
- Incomplete XIRR is visually distinct from a precise rate.
- Keyboard-accessible sidebar navigation (M1 structure).

## NFR-07 Maintainability

- Feature packages; no cyclic module dependencies toward `common`.
- OpenAPI generated from controllers.
- Calculation engines are pure Java, unit-tested with fixtures, independent of Spring where practical.

## NFR-08 Portability

- Java 21 language level.
- PostgreSQL 16; no vendor-incompatible JSONB *required* in M1 (JSONB allowed later for import raw payloads).

## NFR-09 Compliance / privacy

- Personal financial data never logged at INFO in full.
- GDPR-like export/delete is FUTURE; user_id scoping is the prerequisite.

## NFR-10 Quality gates (M1)

- `./mvnw test` and `npm test` pass in CI.
- Production profile: `spring.jpa.hibernate.ddl-auto=none`.
