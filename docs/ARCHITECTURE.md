# Architecture

A modular monolith with one relational database and file storage. The AI worker (Phase 2) will be a separate
Python process that pulls jobs over outbound HTTPS.

```mermaid
flowchart LR
  Phone["Phone or PC browser (PWA)"] -->|HTTPS| Proxy[Caddy]
  Shopper[Shopper] -->|HTTPS| Proxy
  Proxy --> App["Spring Boot app + built web files"]
  App --> DB[(PostgreSQL, row-level security)]
  App --> Files[(Photo storage volume)]
  Worker["AI worker (Phase 2, not built)"] -.->|pulls jobs| Proxy
```

## Modules (`backend/src/main/java/com/retailviya`)
`platform` (sessions, permissions, tenant transaction, audit, errors), `identity`, `catalog` (products, workflow),
`inventory` (stock ledger), `media` (photographs), `storefront` (public catalogue), `workforce` (tasks, dashboard, export).

## Capture data flow
1. The phone stores the capture in IndexedDB, then the form is free for the next product.
2. It sends the product (idempotent by `clientRef`), then photographs (idempotent by content hash), then submits.
3. A reviewer approves; a manager or owner publishes. Only published rows reach `/api/public`.

## Trust boundaries
Browser to app (session cookie), anonymous shopper to `/api/public` (published data only), app to database
(restricted role), uploads (untrusted bytes, size-checked before decoding).

## Failure recovery
A phone without network keeps captures and retries. Each request commits in one transaction. Containers restart
automatically. Database and photographs are recovered from backups.
