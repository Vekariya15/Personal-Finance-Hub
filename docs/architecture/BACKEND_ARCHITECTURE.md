# Backend Architecture

**Root package:** `com.personalfinancehub`  
**Build:** Maven Wrapper, Java 21 `--release`, Spring Boot **3.5.16** (last OSS 3.x line; see assumptions for 4.1 upgrade path).

## 1. Package layout (feature modules)

```
com.personalfinancehub
  PersonalFinanceHubApplication
  common          # Money, Quantity, errors, ids, time
  config          # Security, CORS, OpenAPI, JPA, Jackson
  security        # Session, UserDetails, current user
  user            # registration, profile
  platform        # stub M1 / real M2
  account
  asset
  transaction
  cash
  portfolio
  performance
  marketdata      # MarketDataProvider
  currency
```

Each feature package (once implemented) follows:

```
<feature>/
  api/            # controllers, request/response records
  application/    # use cases
  domain/         # entities, value objects, domain services
  infrastructure/ # JPA repos, adapters
```

M1 implements `common`, `config`, `security`, `user` plus **empty packages** (package-info) for the rest so imports and architecture tests have a home.

## 2. Layering

| Layer | May depend on | Must not |
| --- | --- | --- |
| `api` | application, DTOs | JPA entities in method signatures |
| `application` | domain, repositories (interfaces) | HttpServlet, JSON |
| `domain` | common | Spring Web, JPA annotations *preferred avoided* on true VOs; entities may use JPA |
| `infrastructure` | domain, Spring | Controllers |

## 3. Cross-cutting

### 3.1 Errors

`GlobalExceptionHandler` (`@ControllerAdvice`) maps to RFC 7807 `application/problem+json`. See `docs/api/API_ERROR_CONVENTIONS.md`.

### 3.2 Validation

Jakarta Validation on request DTOs. Domain invariants throw `DomainException` → 422.

### 3.3 JSON

Jackson: `WRITE_BIGDECIMAL_AS_PLAIN`, dates as ISO-8601 UTC (`OffsetDateTime` or `Instant`). Money as **string** on the wire (e.g. `"1234.56"`) to avoid JS number issues — default for M3; M1 auth APIs have no money.

### 3.4 Persistence

- Spring Data JPA + Flyway.
- `ddl-auto=validate` when a schema exists (local); `none` in `prod`.
- IDs: UUID (`uuid`) generated in app (`UuidCreator` or `UUID.randomUUID()`).
- Auditing: `created_at` / `updated_at` timestamptz; optional `created_by` = user id.

### 3.5 Security (M1)

- `SecurityFilterChain`: permit `/actuator/health`, `/v3/api-docs/**`, `/swagger-ui/**`, `POST /api/v1/auth/register`, `POST /api/v1/auth/login`.
- Authenticate all other `/api/**`.
- `DaoAuthenticationProvider` + BCrypt.
- Session cookie via servlet container; CSRF cookie repository.
- CORS from `pfh.cors.allowed-origins`.

### 3.6 OpenAPI

springdoc-openapi. Title: Personal Finance Hub API. Version path prefix `/api/v1`.

## 4. MarketDataProvider (planned)

```java
public interface MarketDataProvider {
    Optional<Quote> latest(AssetId assetId, Instant asOf);
    List<Quote> history(AssetId assetId, Instant from, Instant to);
}
```

M1: interface documented; M4: `ManualMarketDataProvider` reading `market_prices`. No HTTP client in domain.

## 5. Money types (pattern from M1)

Even before financial tables exist:

```java
public record Money(BigDecimal amount, CurrencyCode currency) { /* factory + add/subtract same ccy */ }
public record Quantity(BigDecimal value) { /* non-null, scale 8 */ }
```

No operators on `double`.

## 6. Testing

- Slice tests for security filter (MockMvc).
- `@SpringBootTest` + Testcontainers PostgreSQL when Docker is reachable.
- `@EnabledIf` / JUnit assumption to skip Testcontainers if Docker daemon is down — documented in test logs.

## 7. Profiles

| Profile | ddl-auto | cookie Secure | session |
| --- | --- | --- | --- |
| `local` (default) | validate | false | servlet memory |
| `test` | validate (TC) | false | memory |
| `prod` | **none** | true | JDBC (when added) |
