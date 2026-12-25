# Backup and recovery
- Back up: `scripts/backup.sh prod` (Windows `.\scripts\backup.ps1 prod`). Writes `backups/prod/<time>/`.
- Restore: `scripts/restore.sh prod backups/prod/<time>` then start. It replaces the data and asks for confirmation.
- Backups are not encrypted and stay on the same machine: copy them elsewhere. Also keep `deploy/env/prod.env`.
- Nothing is scheduled. Use Windows Task Scheduler or cron for a daily backup.
- Proposed objectives (not yet agreed): lose at most one day, restore within two hours.
- Restore has been exercised on the test environment with a local PostgreSQL; rehearse it on your own server.
