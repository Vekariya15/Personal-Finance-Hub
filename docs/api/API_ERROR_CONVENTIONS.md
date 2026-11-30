# API Error Conventions (RFC 7807)

All error responses use `Content-Type: application/problem+json` and the Spring `ProblemDetail` shape (RFC 7807).

## Envelope

```json
{
  "type": "https://personalfinancehub.local/problems/validation",
  "title": "Validation failed",
  "status": 400,
  "detail": "email must be a well-formed email address",
  "instance": "/api/v1/auth/register",
  "code": "VALIDATION_ERROR",
  "errors": [
    { "field": "email", "message": "must be a well-formed email address" }
  ]
}
```

| Member | Required | Notes |
| --- | --- | --- |
| `type` | yes | URI; use `about:blank` only if no code exists |
| `title` | yes | Short, stable |
| `status` | yes | HTTP status |
| `detail` | no | Human, safe (no stack traces) |
| `instance` | no | Request path |
| `code` | yes (extension) | Machine code |
| `errors` | no | Field errors |
| `traceId` | no | When tracing enabled |

## Status mapping

| HTTP | When | `code` examples |
| --- | --- | --- |
| 400 | Malformed JSON / validation | `VALIDATION_ERROR`, `BAD_REQUEST` |
| 401 | No/invalid session | `UNAUTHENTICATED` |
| 403 | CSRF or forbidden | `FORBIDDEN`, `CSRF_REJECTED` |
| 404 | Unknown id **for this user** (no leak) | `NOT_FOUND` |
| 409 | Duplicate email, optimistic lock | `CONFLICT` |
| 422 | Domain invariant (e.g. SELL qty > lots) | `INVARIANT_VIOLATION` |
| 500 | Bug | `INTERNAL_ERROR` (generic detail) |

## Security

- 404 for other users’ resources (same as missing).
- Never put SQL, stack traces, or password hashes in `detail`.
- Logs may include exception server-side at ERROR.

## SPA handling

Axios interceptor reads `title`, `detail`, `code`. Query mutations surface `detail` in UI error state.
