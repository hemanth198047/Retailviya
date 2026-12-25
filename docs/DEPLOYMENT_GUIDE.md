# Deployment
## Windows 10
Install Docker Desktop (and, for dev or test, Java 21 and Node.js 24). Then in PowerShell:
`.\scripts\start.ps1 prod`. If scripts are blocked: `powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1 prod`.

## Phones in the shop
Set `SITE_ADDRESS` in `deploy/env/prod.env` to the computer's LAN address (for example `192.168.1.10`), allow ports
80 and 443 through the firewall, and start again. The certificate is issued by Caddy's own local authority, so each
phone must trust it: copy it with
`docker compose -p retailviya-prod --env-file deploy/env/prod.env -f deploy/compose.yml cp proxy:/data/caddy/pki/authorities/local/root.crt .`
and install it on the phone.

## Public server
Point a domain at the server, set `SITE_ADDRESS` to it, keep ports 80 and 443; the certificate is automatic.
Set `ALLOW_REGISTRATION=false` once your business exists.

## Update and roll back
`git pull`, back up, `scripts/start.sh prod`. To roll back, check out the previous commit and start again. Database
migrations only move forward: if a release changed the schema, restore the backup taken before it.

## CI
`.github/workflows/ci.yml` runs the tests and a container start, backup and restore on every push.
