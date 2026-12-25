# Multi-tenancy
- The tenant is taken from the signed-in session only.
- `TenantTx` sets `app.tenant_id` for one transaction; forced RLS policies compare every row with it.
- The app refuses to start if its database role is a superuser or has BYPASSRLS.
- Photographs are stored under a per-tenant folder and served only after an RLS-checked lookup.
- Browser offline queue entries are tied to the user who captured them.
- Tested in `FoundationTest.oneTenantCannotSeeOrTouchAnother`.
- Not covered by RLS: `tenant`, `app_user`, `user_session`. Review every new query on them.
- Not yet built: per-store and per-warehouse scopes.
