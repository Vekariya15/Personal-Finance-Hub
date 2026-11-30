# Frontend Architecture

**App:** Vite 6 + React 18 + TypeScript **strict**  
**Styling:** Tailwind CSS + shadcn/ui  
**Data:** TanStack Query + Axios (cookies)  
**Forms:** React Hook Form + Zod  
**Routing:** React Router 6  

Package manager: **npm** (`package-lock.json`).

## 1. Folder layout

```
frontend/src/
  app/                 # providers, router
  components/          # shadcn + layout (AppShell, Sidebar, Topbar)
  features/
    dashboard/
    portfolio/
    holdings/
    transactions/
    brokers/
    assets/
    analytics/
    cash/
    crypto/
    reports/
    personal-finance/  # coming soon
    settings/
    auth/
  lib/                 # api client, queryClient, cn()
  hooks/
  types/
  test/
```

Pages are thin; feature folders own their queries and widgets.

## 2. Routing (M1)

| Path | Page | Data |
| --- | --- | --- |
| `/` | Dashboard | empty/loading/error only |
| `/portfolio` | Placeholder | — |
| `/holdings` | Placeholder | — |
| `/transactions` | Placeholder | — |
| `/brokers` | Placeholder | — |
| `/assets` | Placeholder | — |
| `/analytics` | Placeholder | — |
| `/cash` | Placeholder | — |
| `/crypto` | Placeholder | — |
| `/reports` | Placeholder | — |
| `/personal-finance` | Coming soon | — |
| `/settings` | Placeholder | — |
| `/login`, `/register` | Auth | session |

## 3. API client

- Axios instance: `baseURL` from `VITE_API_BASE_URL` (default `http://localhost:8080/api/v1`).
- `withCredentials: true`.
- Request interceptor: attach CSRF header from cookie when present (`X-XSRF-TOKEN` / Spring default).
- Response interceptor: map RFC 7807 `title`/`detail` to `ApiError`.
- TanStack Query: no retries on 401/403/422; 401 redirects to login.

## 4. State

- **Server state:** React Query only.
- **Session user:** `useMe()` query on `/auth/me`.
- **No global store** in M1 (Zustand/Redux later if needed).
- **Never** put JWT or passwords in `localStorage`.

## 5. UI states

Dashboard (and later money widgets) implement:

1. **Loading** — skeletons, not zeros pretending to be NAV.
2. **Empty** — “No accounts yet” CTA.
3. **Error** — problem detail message + retry.
4. **Ready** — real numbers from API (not before M4).

Copy must not show `₹0.00` as if it were a computed portfolio.

## 6. Component conventions

- shadcn primitives in `components/ui`.
- Feature components do not import other features’ internals; share via `components/` or `lib/`.
- Format money only through a `formatMoney(stringAmount, ccy)` helper (later); M1 has no money display.

## 7. Testing

Vitest + jsdom + Testing Library. M1: AppShell renders nav labels; Dashboard empty state copy is asserted.

## 8. Env

| Variable | Meaning |
| --- | --- |
| `VITE_API_BASE_URL` | Versioned API root |
