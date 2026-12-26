# Architectural decisions

| # | Decision | Reason |
|---|---|---|
| 1 | Modular monolith, Spring Boot 4.1 on Java 21 | One thing to deploy and back up; the spec prefers it |
| 2 | Gradle, Groovy DSL | Owner's instruction. The Boot plugin comes from Maven Central, not the plugin portal |
| 3 | Plain SQL through `JdbcClient`, Flyway | Tenant and locking behaviour stays visible |
| 4 | PostgreSQL row-level security plus composite foreign keys | Isolation holds even if a query forgets its filter |
| 5 | Separate owner and application database roles | The app cannot alter the schema, bypass RLS, or rewrite the stock ledger |
| 6 | Opaque sessions in the database, HttpOnly SameSite=Strict cookie, required custom header | Revocable, not readable by scripts, CSRF-resistant |
| 7 | React PWA before a native app | Quickest route to camera capture; revisit if background upload proves necessary |
| 8 | Photos on local disk behind `ImageStore` | Enough for one server; object storage can replace it |
| 9 | Keep originals; serve re-encoded copies | Preserves evidence, strips camera location from what is shown |
| 10 | No Redis, queue, search engine or pgvector yet | Nothing built so far needs them |
| 11 | Docker for staging and prod, native processes for dev and test | Repeatable servers, fast local iteration |

Made without owner guidance: 3, 6, 7, 8, 11; role permissions (in `Role.java`); SKU format `SKU-000001`.

## Local AI (Phase 2)
- The queue is a PostgreSQL table claimed with `for update skip locked`; no separate broker.
- `ai_worker` has no row-level security, like `user_session`: the token is looked up before the business is known.
  Each worker belongs to one business, and the isolation test covers it.
- Nothing is queued until a worker is paired.
- AI output is stored as suggestions. Only a person with review rights can apply one.
- Background removal is a separate copy, shown publicly only when a reviewer chooses it.
- Default vision model `qwen3-vl:8b` through Ollama (chosen for licence and 12 GB card; untested here).

## Phases 3 to 7
- A supplier's quantity is never stock. Imports create drafts.
- Supplier photographs need a recorded permission before they are public or used in posters and video.
- Posters and video are drawn and encoded in the browser: no render server, no paid service, photographs are not recoloured.
- The online shop is off by default. Stock changes when staff confirm an order, through `StockLedger` (`SALE`, `RETURN`).

## Phases 8 to 12
- Channels get downloadable files; no adapter pretends to be connected. A live connection is added only with approval.
- Advice and forecasts are fixed rules that show their reason. Nothing spends money or contacts anyone.
- Plan limits are database triggers, so every way of adding a record obeys them. Only the operator script changes them.
- Supplier files wait in an inbox and go through the normal import after a person has looked.
- Public-shop translations are off until `APP_PUBLIC_LANGUAGES` turns them on.
