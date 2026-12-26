`scripts/start` creates `<environment>.env` here on first run, with random passwords. These files are
git-ignored. Keep a copy of `prod.env` somewhere safe: the database volume keeps the passwords it was created with.

| Setting | Used by | Meaning |
|---|---|---|
| POSTGRES_PASSWORD, DB_OWNER_PASSWORD, DB_APP_PASSWORD | all | database superuser, schema owner, application |
| APP_PORT, WEB_PORT, DB_PORT | dev, test | local ports |
| DB_MODE | dev, test | `docker` or `local` (installed PostgreSQL) |
| SITE_ADDRESS, HTTP_PORT, HTTPS_PORT | staging, prod | domain name or LAN address served over HTTPS |
| ALLOW_REGISTRATION | all | set to `false` once your business is registered on a public server |
| APP_PRODUCT_NAME | all | the displayed product name |
| APP_SUPPORT_CONTACT | all | who to contact for help, shown on the Help page |
| APP_PUBLIC_LANGUAGES | all | languages on the public shop: `en`, or `en,hi,kn` once the translations are checked |
