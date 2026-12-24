# Finora Production Deployment Guide

This guide covers two zero-cost / low-cost production deployment options for **Finora**, both meeting the SRS §13 acceptance criteria (Dockerized builds, HTTPS/TLS, database migrations via Flyway, automated backups, and strong secret hygiene).

---

## Option A — 100% Free Managed Cloud (Neon + Render + Vercel + Resend)

Best for a fast public production demo with zero server maintenance.

| Layer | Provider | Free Tier | Config File |
| --- | --- | --- | --- |
| Database | **Neon** (PostgreSQL 16) | 0.5 GB storage, branching, point-in-time recovery | Managed |
| Backend API | **Render** (Docker Web Service) | 750 hrs/mo, auto HTTPS | `render.yaml` |
| Frontend Web | **Vercel** (Nuxt 3 SSR/Edge) | Unlimited hobby deploys, global CDN, auto HTTPS | `frontend/vercel.json` |
| Transactional Email | **Resend** (SMTP) | 3,000 emails/month | Env vars |

### Step 1 — Provision PostgreSQL on Neon
1. Create a free PostgreSQL 16 project at [neon.tech](https://neon.tech) (choose the Singapore region to match `render.yaml`).
2. Copy the connection details and format your JDBC URL:
   ```
   jdbc:postgresql://<your-neon-host>/neondb?sslmode=require
   ```
3. Note your Neon `POSTGRES_USER` and `POSTGRES_PASSWORD`. Flyway runs `V1__init_schema.sql` and `V2__add_user_roles.sql` automatically on first backend startup.

### Step 2 — Deploy the Backend API on Render
1. Push this repository to GitHub.
2. In the [Render Dashboard](https://dashboard.render.com), click **New → Blueprint** and select your repo. Render reads `render.yaml` automatically (`./backend/Dockerfile`, health check `/actuator/health`, `SPRING_PROFILES_ACTIVE=prod`).
3. Fill in the prompted `sync: false` environment variables:
   - `DATABASE_URL`: your Neon JDBC URL (`jdbc:postgresql://...sslmode=require`)
   - `POSTGRES_USER`: Neon username
   - `POSTGRES_PASSWORD`: Neon password
   - `FINORA_ADMIN_PASSWORD`: strong initial password for `admin@finora.app`
   - `FRONTEND_ORIGIN`: your Vercel URL (e.g. `https://finora.vercel.app` — you can also set comma-separated origins such as `https://finora.vercel.app,https://finora.yourdomain.com`)
   - `MAIL_PASSWORD`: your Resend API key (or leave blank if testing without password-reset emails)
4. Verify `GET https://<your-render-service>.onrender.com/actuator/health` returns `{"status":"UP"}`.

> **Cross-Domain Refresh Cookie Note:** `render.yaml` sets `COOKIE_SECURE=true` and `COOKIE_SAME_SITE=None` so the `HttpOnly` refresh cookie (`finora_refresh_token`) works reliably between `*.vercel.app` and `*.onrender.com`.

> **Cold-Start Note:** Render's free tier spins down after 15 minutes of inactivity (~30–50 s cold start). If you run recurring transaction schedules on Render Free, use a free external uptime pinger (e.g., UptimeRobot or GitHub Actions cron) against `/actuator/health` or deploy Option B on a VPS.

### Step 3 — Deploy the Frontend on Vercel
1. Import the repository at [vercel.com/new](https://vercel.com/new).
2. Set **Root Directory** to `frontend`. Vercel automatically detects Nuxt 3 and applies `frontend/vercel.json` security headers.
3. Add the environment variable:
   - `NUXT_PUBLIC_API_BASE` = `https://<your-render-service>.onrender.com/api/v1`
4. Deploy, then confirm your final Vercel production domain matches `FRONTEND_ORIGIN` in Render.

---

## Option B — Self-Hosted VPS with Docker Compose + Caddy Automatic HTTPS

Best for always-on hosting (no cold starts, local receipt disk persistence, single domain with `SameSite=Lax` cookies, and automated `pg_dump` backups). Works on any Linux VPS (e.g., Oracle Cloud Always Free ARM VM, Hetzner, DigitalOcean).

### Prerequisites
- Linux server with Docker Engine & Docker Compose plugin installed.
- A domain name with an `A` (and optionally `AAAA`) DNS record pointing to the server's public IP.
- Ports `80` and `443` open in your firewall.

### Step 1 — Configure Production Secrets
```bash
git clone <your-repo-url> finora
cd finora
cp .env.prod.example .env.prod
chmod 600 .env.prod
```
Edit `.env.prod` and set:
- `DOMAIN` (e.g. `finora.yourdomain.com`)
- `POSTGRES_PASSWORD`
- `JWT_SECRET` (generate with `openssl rand -base64 48`)
- `FINORA_ADMIN_EMAIL` and `FINORA_ADMIN_PASSWORD`
- `MAIL_HOST` / `MAIL_PORT` / `MAIL_USERNAME` / `MAIL_PASSWORD` / `MAIL_FROM`

### Step 2 — Build and Start the Production Stack
```bash
docker compose -f docker-compose.prod.yml --env-file .env.prod up -d --build
```

What starts up:
- **`finora-caddy`**: Caddy 2 reverse proxy with automatic Let's Encrypt TLS certificates, HSTS/security headers, routing `/api/*` and `/actuator/health` to `backend:8080` and all web routes to `frontend:3000`.
- **`finora-postgres-prod`**: PostgreSQL 16 with persistent volume `finora_pgdata_prod`.
- **`finora-backend-prod`**: Spring Boot 3.4 fat JAR (`prod` profile) with persistent receipts volume `finora_receipts_prod`.
- **`finora-frontend-prod`**: Nuxt 3 Nitro Node server.

Check status and logs:
```bash
docker compose -f docker-compose.prod.yml --env-file .env.prod ps
curl -fsS https://finora.yourdomain.com/actuator/health
```

### Step 3 — Enable Automated Daily Database Backups
Make sure the backup script is executable and test it once:
```bash
chmod +x deploy/backup-postgres.sh
./deploy/backup-postgres.sh
```
Install a daily cron job (runs at 02:00 UTC and retains 14 days of gzipped SQL dumps in `./backups/`):
```bash
crontab -e
```
Add:
```cron
0 2 * * * /path/to/finora/deploy/backup-postgres.sh >> /var/log/finora-backup.log 2>&1
```

To restore a backup:
```bash
gunzip -c ./backups/finora_YYYYMMDD_HHMMSSZ.sql.gz \
  | docker exec -i finora-postgres-prod psql -U finora -d finora
```

---

## Pre-Launch Security Checklist (SRS §13)

- [ ] `JWT_SECRET` is a freshly generated random string (>= 32 bytes), never the dev default.
- [ ] `FINORA_ADMIN_PASSWORD` is rotated from the development seed (`AdminFinora2026`).
- [ ] `.env.prod` is not committed to git (covered by `.gitignore`) and has `600` file permissions.
- [ ] HTTPS is active and `COOKIE_SECURE=true` is enforced.
- [ ] `FRONTEND_ORIGIN` is restricted to your exact production origin(s) — no wildcards.
- [ ] `SWAGGER_ENABLED=false` unless public API documentation is intentionally exposed.
- [ ] `/actuator/health` returns `UP` and Flyway migrations `V1` and `V2` succeeded.
- [ ] Automated backups ran at least once and archive integrity (`gzip -t`) succeeded.
- [ ] Smoke-test login, account creation, transaction/transfer, budget alert, Khmer/English switcher, loan calculator, and `/admin/users` as an admin user.
