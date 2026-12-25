# Retailviya
Capture once. Create everything. Sell everywhere.

A multi-tenant retail cataloguing application. **Built so far: Phase 0 and most of Phase 1** of the
[specification](docs/PRODUCT_MASTER_SPECIFICATION.md): capture a product on a phone, check price and stock, review,
approve and publish it to a shareable catalogue. See the [tracker](docs/MASTER_IMPLEMENTATION_TRACKER.md) and
[known limitations](docs/KNOWN_LIMITATIONS.md).

## Start and stop
| Environment | What runs | Start / stop | Address |
|---|---|---|---|
| dev | backend + Vite hot reload, PostgreSQL | `scripts/start.sh dev` / `scripts/stop.sh dev` | http://localhost:5173 |
| test | built app, separate database | `scripts/start.sh test` / `scripts/stop.sh test` | http://localhost:8180 |
| staging | Docker: PostgreSQL, app, HTTPS proxy | `scripts/start.sh staging` / `scripts/stop.sh staging` | https://localhost:8443 |
| prod | same as staging, own data | `scripts/start.sh prod` / `scripts/stop.sh prod` | https://localhost |

On Windows use the `.ps1` scripts with the same argument, for example `.\scripts\start.ps1 dev`.
`status`, `backup` and `restore` scripts sit beside them. All tests: `scripts/test.sh` (Linux, macOS or Git Bash/WSL).

Needs: Docker for staging and prod; Java 21 and Node.js 22 as well for dev and test.
To use a phone camera scanner the site must be HTTPS: see the [deployment guide](docs/DEPLOYMENT_GUIDE.md).
