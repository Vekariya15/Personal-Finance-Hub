# ADR-003: BigDecimal, NUMERIC, rounding

**Status:** Accepted  
**Date:** 2026-11-29  

## Context

Binary floating point cannot represent decimal money. XIRR solvers traditionally use doubles internally.

## Decision

| Kind | Storage | Runtime | Rounding |
| --- | --- | --- | --- |
| Money | `NUMERIC(20,8)` (INR cash displayed at 2) | `BigDecimal` | Scale 2 INR `HALF_EVEN` after FX; statement import may `HALF_UP` to match broker |
| Quantity | `NUMERIC(28,8)` | `BigDecimal` | Scale 8 `DOWN` only when broker truncates; default `HALF_EVEN` |
| FX rate | `NUMERIC(20,8)` | `BigDecimal` | As published |
| XIRR inputs | INR scale 2 | `BigDecimal` → `double` **inside solver only** | Documented |
| XIRR result | `NUMERIC(18,10)` decimal | `BigDecimal` | Display ×100 scale 4 |

**Forbidden:** entity fields `double`/`float`; JSON numbers for money (use strings from M3).

Jackson: `WRITE_BIGDECIMAL_AS_PLAIN`.

## Consequences

- Slightly more verbose Java.
- Solver may differ from Excel in the 1e-8 relative region; tests use tolerance.

## Alternatives rejected

- Integer minor units only: crypto qty and FX make a single minor-unit awkward; NUMERIC is clearer.
- `java.money` (JSR-354) in M1: extra dependency; may adopt later behind `Money` VO.
