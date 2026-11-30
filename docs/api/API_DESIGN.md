# API Design

**Base path:** `/api/v1`  
**Style:** JSON REST, resource names plural  
**Auth:** Session cookie (`JSESSIONID` or Spring Session id) + CSRF header for unsafe methods  
**Errors:** RFC 7807 — `docs/api/API_ERROR_CONVENTIONS.md`  
**Entities:** never returned; DTO records only  

Content type: `application/json; charset=UTF-8`.  
Money (from M3): JSON **string** decimal, with sibling `currency`.

## Versioning

URL version `/v1`. Breaking changes increment version; additive fields allowed in v1 with OpenAPI changelog.

## M1 endpoints (implemented)

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| GET | `/actuator/health` | public | Liveness/readiness (Spring Actuator, not under `/api`) |
| GET | `/v3/api-docs` | public (dev) | OpenAPI |
| POST | `/api/v1/auth/register` | public | Create user, does **not** auto-login (reversible: may later) |
| POST | `/api/v1/auth/login` | public | Establish session |
| POST | `/api/v1/auth/logout` | session | Invalidate |
| GET | `/api/v1/auth/me` | session | Current user |

### Monthly income and expense summary

`GET /api/v1/financial-transactions/summary/monthly?year=2026&month=3`
returns totals, counts, and the month's income and expense entries in separate
lists. Each entry uses the same fields as a financial transaction response.

```json
{
  "year": 2026,
  "month": 3,
  "income": "5000.00",
  "expense": "125.50",
  "savings": "4874.50",
  "incomeCount": 1,
  "expenseCount": 1,
  "incomeTransactions": [
    {
      "id": 1,
      "transactionType": "INCOME",
      "category": "SALARY",
      "description": "Monthly salary",
      "amount": "5000.00",
      "currencyCode": "INR",
      "transactionDate": "2026-03-05",
      "paymentMethod": "BANK_TRANSFER",
      "accountName": "Main account",
      "notes": null,
      "createdAt": "2026-03-05T10:00:00Z",
      "updatedAt": "2026-03-05T10:00:00Z"
    }
  ],
  "expenseTransactions": []
}
```

### POST `/api/v1/auth/register`

```json
{ "email": "owner@example.com", "password": "plain-text-once", "displayName": "Owner" }
```

Response `201`:

```json
{ "id": "uuid", "email": "owner@example.com", "displayName": "Owner" }
```

### POST `/api/v1/auth/login`

```json
{ "email": "owner@example.com", "password": "…" }
```

Response `204` + `Set-Cookie`. Body optional `200` + user — **default 200 + user** for SPA convenience.

### GET `/api/v1/auth/me`

```json
{ "id": "uuid", "email": "owner@example.com", "displayName": "Owner" }
```

## Planned v1 resources (M2+)

Prefix all with `/api/v1`.

| Resource | Methods | Notes |
| --- | --- | --- |
| `/platforms` | GET, POST, PATCH | Master data |
| `/accounts` | GET, POST, PATCH | |
| `/assets` | GET, POST, PATCH | |
| `/transactions` | GET, POST, GET by id | POST is atomic with cash |
| `/cash/balances` | GET | Derived |
| `/holdings` | GET | Query `accountId` optional |
| `/portfolio/summary` | GET | Account or consolidated |
| `/performance/xirr` | GET | Query window, scope |
| `/market-prices` | GET, PUT | Manual |
| `/fx-rates` | GET, PUT | |

Query conventions: `accountId`, `from`, `to`, `asOf` as ISO-8601.

Idempotency: `Idempotency-Key` header for POST transactions (M3) — optional but recommended.

## Pagination

`?page=0&size=50` Spring pageable. Response envelope later:

```json
{ "content": [], "page": 0, "size": 50, "totalElements": 0 }
```

M1 has no lists.

## Health vs API

Actuator remains outside `/api/v1` so probes are not confused with domain versioning.
