# Production readiness assessment (2026-12-26)

**Verdict: ready for a supervised trial in the shop. Not yet ready to open to the public or to other businesses.**

## What was checked
| Area | Check | Result |
|---|---|---|
| Tenant isolation | Server tests per feature; a test fails if a new table with `tenant_id` lacks forced row security (exceptions: `app_user`, `ai_worker`) | Pass |
| Performance | `scripts/perf.sh`, 15,000 products, one user, a 2-core Linux sandbox | Product list, shop and insights medians under 0.06 s. Channel page median 0.18 s, slowest 2 s |
| Backup and recovery | Backup then restore of the test environment; row counts compared. CI repeats a restore with containers | Pass |
| Accessibility | axe-core in a 390 px browser, light and dark, on the sign-in, staff and public pages visited by the walkthrough | No violations after fixes. Not tried with a screen reader |
| Dependencies | `npm audit` for the web app | 0 reported |
| Security review | Read-through by the author of the code, below | Not an independent review |

## Security review
In place: hashed passwords and session tokens, SameSite cookie plus required header, content security and permissions
policies, HSTS behind Caddy, row-level security, role permissions, upload type and size checks, spreadsheet formula
neutralising, rate limit on anonymous writes, audit trail, separate database roles.

Open: no multi-factor sign-in or password reset; no dependency or image scan for the Java and Python parts in CI;
no malware scan of supplier files (open them with care); rate limit is per address and in memory; backups are not
encrypted and not copied off the machine; no monitoring or alerting; no independent penetration test.

## Before the public shop is switched on
1. A real domain with HTTPS.
2. A privacy notice written and checked for the law that applies (Settings).
3. Decide on payments. None are taken online.
4. Set `ALLOW_REGISTRATION=false` once the accounts exist.
5. Schedule backups and copy them elsewhere; practise a restore on the real machine.

## Before selling it to other businesses
Independent security review, monitoring, password reset, billing, terms and a data processing agreement, and a
licence review of the AI models.

## Pilot execution (not done: needs the shop)
Follow `STAFF_TRAINING.md`, then measure for two weeks: products captured per hour, share needing correction,
failed uploads, barcode scan failures, and stock differences found at recount.
