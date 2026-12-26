# API
All under `/api/v1`, JSON, session cookie. Changing requests need `X-Requested-With: retailviya`. Errors are
`application/problem+json`. In dev and test the OpenAPI description is at `/v3/api-docs` (sign in first).

| Method and path | Purpose |
|---|---|
| POST /auth/register, /auth/login, /auth/logout; GET /auth/me | accounts |
| GET, POST /users; PATCH /users/{id}; PUT /business | team and business |
| POST, GET /products; GET, PUT /products/{id} | catalogue |
| GET /barcodes?code= | find by barcode or SKU |
| POST /products/{id}/count, /products/{id}/movements | stock |
| POST, DELETE /products/{id}/images...; GET /images/{id}/{variant} | photographs |
| POST /workflow | SUBMIT, APPROVE, REJECT, PUBLISH, UNPUBLISH, ARCHIVE in bulk, each item separately |
| GET, POST /categories, /tasks; PATCH /tasks/{id}; GET /dashboard; GET /export/products.csv | operations |
| GET /api/public/meta, /api/public/catalogue/{slug} | anonymous, published only |

## AI
People (session): `GET /api/v1/ai/status`, `POST /api/v1/ai/workers`, `DELETE /api/v1/ai/workers/{id}`,
`POST /api/v1/ai/jobs/{id}`, `GET|POST /api/v1/products/{id}/ai`, `POST /api/v1/products/{id}/suggestions/{sid}`,
`POST /api/v1/products/{id}/images/{imageId}/cutout`.
Worker (bearer token): `POST /api/worker/v1/claim`, `GET /api/worker/v1/jobs/{id}/images/{imageId}`,
`POST /api/worker/v1/jobs/{id}/heartbeat|result|fail`.
