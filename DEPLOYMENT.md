# OLGAX HR Deployment Guide

## Prerequisites

- Docker Engine with the Docker Compose v2 plugin (`docker compose`).
- Git, if deploying from the repository.
- Ports `3000` (web), `8080` (API, bound to loopback by default), and `5433` (PostgreSQL, loopback only) available, or configure alternate host ports in `.env`.
- A strong, unique PostgreSQL password. Keep `.env` and database backups out of source control.

The Compose stack builds the Next.js frontend and Spring Boot backend images and runs PostgreSQL 16. Host Java, Gradle, Node.js, and npm are not required for a Docker deployment.

## Environment setup

From the repository root, copy `.env.example` and replace the password placeholder:

```powershell
Copy-Item .env.example .env
notepad .env
```

```bash
cp .env.example .env
${EDITOR:-vi} .env
```

At minimum, set `POSTGRES_PASSWORD` to a long random secret. `.env` is ignored by Git. Do not commit credentials or paste them into deployment logs.

Common settings:

| Variable | Purpose | Default |
| --- | --- | --- |
| `POSTGRES_DB` / `POSTGRES_USER` | Database name and application role | `olgax_hr` / `olgax_user` |
| `POSTGRES_PASSWORD` | PostgreSQL password; required | No default |
| `POSTGRES_PORT` | Host port for local database administration | `5433`, loopback only |
| `BACKEND_BIND_ADDRESS` / `BACKEND_PORT` | Host binding and port for the API | `127.0.0.1:8080` |
| `FRONTEND_BIND_ADDRESS` / `FRONTEND_PORT` | Host binding and port for Next.js | `0.0.0.0:3000` |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | Hibernate schema mode | `update` |
| `SPRING_JPA_SHOW_SQL` | SQL logging | `false` |
| `HR_ORGANIZATION_NAME` | Payslip heading | `OLGAX HR` |
| `HR_ORGANIZATION_LOGO` | Optional Spring resource location for a logo | Empty |

For an existing `olgax_postgres_data` volume, PostgreSQL does not reinitialize users or passwords from changed `POSTGRES_*` environment values. Keep the existing database name, user, and password in `.env`, or perform an intentional database-role password rotation before changing the application configuration. Changing `.env` alone does not rotate a password stored in PostgreSQL.

## Initial startup

Run from the repository root after setting `.env`:

```bash
docker compose up -d --build
docker compose ps
```

Compose starts PostgreSQL first and waits for its health check before starting the backend. The frontend waits for the backend health check. The named database volume is `olgax_postgres_data`.

The browser uses the same-origin `/api/v1` path. Next.js proxies it over the Compose network to `http://backend:8080`; `backend` is a Docker service name and is not a browser-accessible hostname.

## Database configuration and persistence

PostgreSQL is available to other Compose services as `postgres:5432`. Its host port is bound to `127.0.0.1` by default; it is not exposed on public interfaces. Backend JDBC settings are supplied through environment variables and use the `postgres` service name.

`docker compose down` stops and removes containers and the Compose network but **preserves** `olgax_postgres_data`. `docker compose down -v` removes named volumes and destroys the database; do not use it for routine updates or shutdowns.

The current application uses Hibernate `update` to preserve its existing schema behavior. For production schema changes, add and test a versioned migration process before switching to a stricter schema mode.

### Payroll deduction migration requirement

The payroll deduction entity now has an explicit `tax` boolean used instead of deduction-name matching. Before deploying that code to an existing PostgreSQL database, add a migration that:

1. Adds `tax` to the `deductions` table.
2. Sets existing deductions to `false`.
3. Adds a `false` default and `NOT NULL` constraint.

The migration must be run and backed up before the application is upgraded. The repository currently uses Hibernate `update`, so it does not provide a versioned migration framework or a tested, ordered production migration yet.

Example PostgreSQL migration statement:

```sql
ALTER TABLE deductions ADD COLUMN IF NOT EXISTS tax boolean;
UPDATE deductions SET tax = false WHERE tax IS NULL;
ALTER TABLE deductions ALTER COLUMN tax SET DEFAULT false;
ALTER TABLE deductions ALTER COLUMN tax SET NOT NULL;
```

## Application URLs

- Web application: <http://localhost:3000>
- Backend API: <http://localhost:8080/api/v1> (host loopback binding)
- PostgreSQL: `127.0.0.1:5433` (local administration only)

The API port is not required by the frontend and remains loopback-bound by default. To expose it on another interface, set `BACKEND_BIND_ADDRESS` deliberately and restrict access with a firewall.

## Logs and troubleshooting

```bash
docker compose ps
docker compose logs --tail=200 postgres
docker compose logs --tail=200 backend
docker compose logs --tail=200 frontend
docker compose logs -f
```

- If Compose reports that `POSTGRES_PASSWORD` is missing, edit `.env`; there is intentionally no insecure password fallback.
- If PostgreSQL becomes unhealthy, check its logs, host port conflicts, and that `.env` credentials match the existing database volume.
- If the backend is unhealthy, check the backend logs and confirm it can resolve `postgres` and authenticate to the configured database.
- If the frontend is unhealthy or API calls fail, check both frontend and backend health. Browser requests should use `/api/v1`; the frontend container proxies them to `backend:8080`.
- For port conflicts, choose unused `*_PORT` values in `.env`. PostgreSQL and the backend default to loopback bindings.
- To rebuild after changing configuration used at frontend build time, rerun `docker compose up -d --build`.

## Database backup and restore

Keep backups in a protected location outside the repository. The following commands create a PostgreSQL custom-format dump inside the database container and copy it to the host, avoiding shell binary-redirection issues on Windows.

### Backup

PowerShell:

```powershell
New-Item -ItemType Directory -Force .\backups | Out-Null
$backup = ".\backups\olgax-$(Get-Date -Format yyyyMMdd-HHmmss).dump"
docker compose exec -T postgres sh -c 'pg_dump -Fc -U "$POSTGRES_USER" -d "$POSTGRES_DB" -f /tmp/olgax-backup.dump'
docker compose cp postgres:/tmp/olgax-backup.dump $backup
docker compose exec -T postgres rm -f /tmp/olgax-backup.dump
```

Linux/macOS:

```bash
mkdir -p backups
backup="backups/olgax-$(date +%Y%m%d-%H%M%S).dump"
docker compose exec -T postgres sh -c 'pg_dump -Fc -U "$POSTGRES_USER" -d "$POSTGRES_DB" -f /tmp/olgax-backup.dump'
docker compose cp postgres:/tmp/olgax-backup.dump "$backup"
docker compose exec -T postgres rm -f /tmp/olgax-backup.dump
```

Verify that the backup file exists and has non-zero size, then copy it to protected off-host storage. A Docker volume is not a backup.

### Restore

**Restore overwrites database objects. Take a fresh backup first and verify the target database.** Copy the archive into the container and restore it:

```bash
docker compose cp ./backups/olgax-backup.dump postgres:/tmp/olgax-restore.dump
docker compose exec -T postgres sh -c 'pg_restore --clean --if-exists --no-owner -U "$POSTGRES_USER" -d "$POSTGRES_DB" /tmp/olgax-restore.dump'
docker compose exec -T postgres rm -f /tmp/olgax-restore.dump
```

Run from PowerShell with the same commands, replacing the source path with the selected backup file. Confirm application health after restore.

## Update and rebuild

```bash
git pull --ff-only
docker compose up -d --build
docker compose ps
```

The update recreates changed images while retaining the named PostgreSQL volume. For routine shutdown and restart, use `docker compose down` followed by `docker compose up -d`; do not add `-v`.

## VPS deployment considerations

- Use unique, high-entropy secrets and a protected `.env` or deployment secret manager. Restrict file permissions and access to the Docker daemon.
- Terminate HTTPS at a maintained reverse proxy. Set `FRONTEND_BIND_ADDRESS=127.0.0.1` when a host-level proxy should be the only public entry point.
- Keep PostgreSQL loopback-only and do not open port `5433` in the VPS firewall. Keep the API loopback-only unless an explicit external client requires it.
- Allow public inbound traffic only for the reverse proxy (normally `80/443`); use the proxy for TLS, request limits, and access controls.
- Configure automated off-host backups and periodically test restores. Persistent volumes protect against ordinary container replacement, not disk or host failure.
- Pin and update base images and dependencies, monitor health/logs, and schedule maintenance windows for database or application upgrades.
- The Compose file retains fixed OLGAX container/network/volume names for compatibility with the current installation; deploy only one copy of this stack per Docker host unless those names are intentionally changed.
