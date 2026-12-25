# Retailviya: working notes for Claude Code

Read `docs/MASTER_IMPLEMENTATION_TRACKER.md` and `docs/ARCHITECTURAL_DECISIONS.md` first.
The full product specification is `docs/PRODUCT_MASTER_SPECIFICATION.md`.

## Layout
- `backend/` Spring Boot 4, Java 21, **Gradle with the Groovy DSL** (owner's choice; never add Maven)
- `web/` React, TypeScript, Vite
- `deploy/` Docker Compose, Caddy, database roles; `scripts/` start, stop, backup, restore, test

## Commands
- `scripts/test.sh` runs everything. Set `GRADLE_CMD=gradle` if the wrapper cannot download Gradle.
- `scripts/start.sh dev`, `scripts/stop.sh dev`

## Rules
- Every tenant-owned table gets `tenant_id`, a composite key, forced row-level security, and an isolation test.
- Touch tenant tables only inside `TenantTx.run`. The tenant comes from the session, never from the request.
- Stock changes only through `StockLedger`. Publishing never changes stock.
- Never edit an applied migration; add `V<n>__name.sql`.
- No fake data, no dead buttons, no "verified" claim without evidence in the tracker.
- Never commit `deploy/env/*.env`, tokens or passwords.
- Product name, and other branding, come from configuration.
