# Deployment

## Spring profiles

| Profile | Used for | Differences from the secure defaults in `application.yml` |
|---------|----------|---------------------------------------------------|
| *(none)* | base | HTTPS required, `Secure` refresh cookie, Swagger off, only `health`/`info` exposed, JSON logs, no stack traces in responses |
| `dev` | local (Modes A and B) | `require-https: false`, Swagger UI on, default CORS origin `http://localhost:5173`, readable console logs, DEBUG for `com.teamboard` |
| `test` | integration tests | like `dev`. Infrastructure and keys are injected by Testcontainers support |
| `prod` | production | `forward-headers-strategy: native` (correct client IPs for rate limits and the sessions page), graceful shutdown, SMTP `STARTTLS` required, and **`ProductionReadinessVerifier`**: start-up fails unless the refresh cookie is `Secure`, `require-https` is true, every CORS origin is `https://` and the frontend base URL (email links) is `https://` |

Independent of profile, the app refuses to start if any secret is missing or malformed:
DB/Redis passwords, the JWT key files (active private + every public key readable, safe
key IDs), or an MFA key that isn't base64 of exactly 32 bytes. It also refuses unsafe
auth settings (password minimum below 12, reset links over 2 h, a rate-limit policy
without a limit, …).

Auth tuning lives in `teamboard.auth.*` and `teamboard.rate-limit.*` (see application.yml
and docs/AUTHENTICATION.md). In particular, `teamboard.auth.minimum-response-time`
(default 400 ms) must exceed the slowest login/signup path on your hardware, or response
timing can reveal whether an account exists.

## Environment variables

| Name | Purpose | Example | Required |
|------|---------|---------|----------|
| `SPRING_PROFILES_ACTIVE` | Spring profile | `prod` | yes (prod) |
| `TEAMBOARD_DB_HOST` | Postgres host | `db.internal` | no (default `localhost`) |
| `TEAMBOARD_DB_PORT` | Postgres port | `5432` | no (default `5432`) |
| `TEAMBOARD_DB_NAME` | Database name | `teamboard` | no (default `teamboard`) |
| `TEAMBOARD_DB_APP_USER` | Runtime role (non-owner, NOBYPASSRLS) | `teamboard_app` | no (default `teamboard_app`) |
| `TEAMBOARD_DB_APP_PASSWORD` | Runtime role password | *(secret)* | **yes** |
| `TEAMBOARD_DB_OWNER_USER` | Migration/owner role used by Flyway | `teamboard_owner` | no (default `teamboard_owner`) |
| `TEAMBOARD_DB_OWNER_PASSWORD` | Owner role password | *(secret)* | **yes** |
| `TEAMBOARD_REDIS_HOST` / `_PORT` | Redis address | `redis.internal` / `6379` | no (defaults `localhost` / `6379`) |
| `TEAMBOARD_REDIS_PASSWORD` | Redis `requirepass` | *(secret)* | **yes** |
| `TEAMBOARD_PORT` | HTTP port | `8080` | no |
| `TEAMBOARD_ALLOWED_ORIGINS` | Comma-separated exact CORS origins | `https://app.example.com` | **yes** (dev has a default) |
| `TEAMBOARD_JWT_ISSUER` | `iss` claim | `https://api.example.com` | no (default `https://teamboard.local`) |
| `TEAMBOARD_JWT_AUDIENCE` | `aud` claim | `teamboard-api` | no |
| `TEAMBOARD_JWT_KEY_DIR` | Directory holding `<kid>.private.pem` / `<kid>.public.pem` | `/run/secrets/teamboard/jwt` | **yes** |
| `TEAMBOARD_JWT_ACTIVE_KEY_ID` | `kid` that signs new tokens | `key-20260101120000` | **yes** |
| `TEAMBOARD_JWT_PREVIOUS_KEY_IDS` | Comma-separated verify-only `kid`s | `key-20251201090000` | no |
| `TEAMBOARD_MFA_ENCRYPTION_KEY` | Base64 AES-256 key for TOTP secrets at rest | *(secret, 44 chars)* | **yes** |
| `TEAMBOARD_FRONTEND_BASE_URL` | Origin of the SPA; links in emails point here | `https://app.example.com` | **yes** (dev has a default) |
| `TEAMBOARD_MAIL_HOST` / `_PORT` | SMTP server | `smtp.example.com` / `587` | no (defaults `localhost` / `1025`) |
| `TEAMBOARD_MAIL_USERNAME` / `_PASSWORD` | SMTP credentials | *(secret)* | no (empty = no auth) |
| `TEAMBOARD_MAIL_FROM` | Sender address | `no-reply@example.com` | no (default `no-reply@teamboard.local`) |
| `TEAMBOARD_OAUTH_GOOGLE_CLIENT_ID` / `_SECRET` | Google OAuth client; empty = Google sign-in off | *(secret)* | no |
| `TEAMBOARD_OAUTH_GITHUB_CLIENT_ID` / `_SECRET` | GitHub OAuth app; empty = GitHub sign-in off | *(secret)* | no |
| `FRONTEND_PORT` | Host port of the nginx frontend (Docker Compose only) | `5173` | no (default `5173`) |

OAuth callback URLs are `https://<api host>/login/oauth2/code/{google|github}`. Behind a proxy,
`forward-headers-strategy: native` (prod profile) makes Spring build them with the public
scheme and host. A client id without a secret stops the application at startup.

Docker-compose-only variables (`POSTGRES_SUPERUSER_PASSWORD`, `TEAMBOARD_DOCKER_PROFILE`,
`*_PORT` host-port mappings) are documented in `.env.example`.

## Docker image

`backend/Dockerfile` is a multi-stage build: a JDK 21 builder, then a `eclipse-temurin:21-jre-alpine`
runtime with Spring Boot layered extraction, running as **uid 10001**, with a liveness
`HEALTHCHECK`. Tests are not run during the image build; CI gates them.

```bash
docker build -t teamboard-backend ./backend
```

Recommended runtime flags (as used in `docker-compose.yml`): `--read-only --tmpfs /tmp
--cap-drop ALL --security-opt no-new-privileges`. Mount the key directory read-only.

### Frontend image

`frontend/Dockerfile` builds the SPA with Node 20 (`npm ci --ignore-scripts`) and serves it from
`nginxinc/nginx-unprivileged` (non-root, port 8080) with `frontend/nginx.conf`:

- SPA fallback to `index.html`; hashed `/assets/` cached for a year, `index.html` never;
- `/api`, `/oauth2`, `/login/oauth2` proxied to `backend:8080` with the original `Host`, so the
  SPA and API share one origin (ADR-0024): no CORS, first-party cookies;
- headers: a CSP without `'unsafe-inline'` (`default-src 'self'`, `frame-ancestors 'none'`,
  `object-src 'none'`), `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy: no-referrer`,
  `Permissions-Policy`, `Cross-Origin-Opener-Policy`. HSTS belongs on the TLS ingress.

In production, put TLS in front of this container, set `TEAMBOARD_FRONTEND_BASE_URL` and
`TEAMBOARD_ALLOWED_ORIGINS` to its public origin, and register OAuth callbacks on that origin.

## Key rotation (JWT)

(Full procedure, including emergency rotation: docs/AUTHENTICATION.md §8.)

1. Generate a new key pair into the key directory (`scripts/keys.sh --rotate` does steps
   1–3 for file-based setups).
2. Set `TEAMBOARD_JWT_ACTIVE_KEY_ID` to the new kid and append the old kid to
   `TEAMBOARD_JWT_PREVIOUS_KEY_IDS`. Remove the old private key file.
3. Roll out. Tokens signed by the old key keep verifying until they expire (≤ 15 min).
4. After at least one access-token lifetime, drop the old kid from `PREVIOUS_KEY_IDS`.

## Super-admins (ADR-0022)

The application cannot create super-admins: the runtime role has no write grant on
`users.is_super_admin`. A DBA grants and revokes the flag as the owner role, and each change is a
reviewed operational step:

```sql
-- as teamboard_owner
UPDATE users SET is_super_admin = true  WHERE email = 'ops-lead@example.com' AND deleted_at IS NULL;
UPDATE users SET is_super_admin = false WHERE email = 'former-admin@example.com';
```

Revoking the flag takes effect on the admin's next request. Impersonations they already
started end at their expiry (at most 30 minutes), or at once if their sessions are revoked.
Super-admins should have MFA enabled; this is policy, not yet enforced by the application.

## Audit log retention (ADR-0023)

`audit_log` is append-only for **every** role: triggers reject `UPDATE`, `DELETE` and
`TRUNCATE`. Purging entries older than the retention period is therefore a deliberate owner-run
maintenance step, done in one transaction and recorded in the change log:

```sql
-- as teamboard_owner, after exporting the rows to the archive
BEGIN;
ALTER TABLE audit_log DISABLE TRIGGER audit_log_append_only_rows;
DELETE FROM audit_log WHERE created_at < now() - interval '400 days';
ALTER TABLE audit_log ENABLE TRIGGER audit_log_append_only_rows;
COMMIT;
```

## Production checklist

- [ ] TLS terminated at the ingress. `SPRING_PROFILES_ACTIVE=prod`. Ingress sets
      `X-Forwarded-Proto` and the app trusts only internal proxies (`native` strategy).
- [ ] `ProductionReadinessVerifier` passes (Secure cookie, HTTPS, https-only CORS).
- [ ] Secrets come from a secret manager, never from the image or the repository.
- [ ] JWT keys mounted read-only. A rotation procedure is scheduled.
- [ ] The DB runtime role is `teamboard_app` (non-owner, `NOBYPASSRLS`). Flyway uses the owner role.
- [ ] Redis requires a password and is not publicly reachable. Authentication depends on it
      (revoked sessions, rate limits) and fails closed when it is down: monitor it.
- [ ] SMTP over STARTTLS with credentials; SPF/DKIM/DMARC set up for the sender domain.
- [ ] `minimum-response-time` checked against measured login latency on production hardware.
- [ ] Actuator: only `health`/`info` reachable anonymously (the default); `metrics` needs a
      super-admin. Never expose `env`, `heapdump`, `threaddump`, `loggers` or `shutdown`.
- [ ] Super-admins: as few as possible, each with MFA. The flag is granted by a DBA only (above).
- [ ] Demo data off: `teamboard.seed.enabled` is false outside `dev` (the `prod` profile refuses
      to start otherwise); never deploy the `dev` profile.
- [ ] Audit log: retention period agreed, archive + purge procedure scheduled (above).
- [ ] Swagger UI disabled (the default outside `dev`/`test`).
- [ ] SPA and API on one public origin behind TLS (the nginx image); HSTS set at the ingress;
      OAuth callback URLs registered on that origin.
- [ ] Backups: daily Postgres base backup + WAL archiving. Restores tested quarterly.
- [ ] Log retention per policy (e.g. 30 days hot, 1 year archive). Logs are JSON and secrets masked.
- [ ] OWASP dependency-check job green. Base images rebuilt regularly.
