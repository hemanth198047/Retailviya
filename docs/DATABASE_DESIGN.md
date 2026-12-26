# Database design
Source of truth: `backend/src/main/resources/db/migration`.

| Table | Purpose | Isolation |
|---|---|---|
| tenant, app_user, user_session | business, people, logins | filtered in code (read before a tenant is known) |
| category, product, product_image, work_task | catalogue and work | RLS |
| stock_movement | append-only inventory ledger | RLS, no update or delete grant |
| audit_event | who did what | RLS, no update or delete grant |

Unique per tenant: SKU, barcode, capture `clientRef`, stock `request_id`, category name. Email is unique across tenants.
`product.stock_qty` is the balance, changed only together with a ledger row, under a row lock, never below zero.
Lifecycle: DRAFT → VERIFICATION_PENDING → APPROVED → PUBLISHED, with CORRECTION_REQUIRED and ARCHIVED.
Retention: nothing is purged automatically; a deleted photograph is removed from disk.

Phases 8 to 12 (V7 to V11): `channel_event`, `ad_plan`, `automation`, `supplier_link`, `supplier_upload` (all with forced
row security); new columns for brand, order channel, plan limits, suspension, photo hash and privacy notice.
