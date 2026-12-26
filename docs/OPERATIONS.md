# Operations
- Start, stop, status: `scripts/start.sh|stop.sh|status.sh <dev|test|staging|prod>`.
- Daily: check `status.sh`, take `backup.sh prod` and copy it to another device.
- Businesses: `scripts/tenant.sh <env> list | limits <slug> <plan> <users> <products> <ai-jobs> | suspend <slug> | resume <slug>`
  (`none` means no limit; on Windows `tenant.ps1` needs Git for Windows bash and has not been run there).
- Settings: `deploy/env/README.md`.
- Speed check: `scripts/start.sh test && scripts/perf.sh`.
- Trouble: logs are in `.runtime/<env>/` (dev, test) or `docker compose logs` (staging, prod). Each API response
  carries `X-Request-Id`, which also appears in the server log.
- Upgrading: take a backup, pull, run `start.sh`; database migrations apply on start. To go back, restore the backup
  with the previous version of the code.
