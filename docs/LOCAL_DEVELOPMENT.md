# Local development

There are two ways to run TeamBoard locally:

- **Mode A, everything in Docker.** For trying the app out. No JDK or Node needed.
- **Mode B, hybrid.** Infrastructure runs in Docker; the backend and the frontend dev server
  run on your machine, so you get the IDE debugger, hot reload and fast restarts.

> Demo accounts are seeded automatically in the `dev` profile (§6). `make demo` runs a
> self-checking security tour, and `make e2e` runs the Playwright suite against the stack.

## 1. Prerequisites

| Tool | Version | Check | Notes |
|------|---------|-------|-------|
| JDK | **21** (Temurin recommended) | `java -version` | Mode B only. Gradle needs Java 17+ *to start*; it then downloads JDK 21 into `~/.gradle/jdks` if none is installed. Point `JAVA_HOME` at a JDK 21. |
| Node.js | **20 LTS** (20.11+) with npm 10 | `node --version` | Mode B frontend, `make test`/`lint`/`format`/`hooks`. The scripts refuse older versions. |
| Docker | Engine 24+ / Desktop 4.25+, with Compose v2.20+ (`include:` support) | `docker compose version` | Both modes. Give Docker at least **4 GB** of RAM. |
| Make | GNU Make 3.81+ | `make --version` | Optional: every target has a `scripts/*.sh` and a `scripts/*.ps1` equivalent. |
| OpenSSL | 1.1.1+ / 3.x | `openssl version` | Used by `make keys` (the PowerShell version uses .NET instead). |
| PowerShell | 7.4+ | `pwsh --version` | Windows users only. |

## 2. One-time setup (both modes)

```bash
cp .env.example .env    # then replace every "change-me" value
make keys               # JWT signing key pair + MFA encryption key → ./.secrets (gitignored)
make hooks              # optional: pre-commit hook (Spotless + ESLint/Prettier on staged files; needs Node 20)
```

Windows: `Copy-Item .env.example .env`, then `./scripts/keys.ps1`, then `./scripts/install-hooks.ps1`.

`make keys` is idempotent. To rotate the signing key, run `make rotate-keys`. The old key
stays in the verification set, so tokens it already signed remain valid until they expire.

## 3. Mode A: everything in Docker

```bash
make up                                     # builds the images, starts everything, waits for health
open http://localhost:5173                  # the app (nginx serves the SPA and proxies /api)
curl http://localhost:8080/actuator/health  # → {"status":"UP",...}
make logs                                   # follow logs (Ctrl-C to stop following)
make down                                   # stop (data is kept)
```

The backend and frontend containers run as non-root users, on read-only filesystems, with all
Linux capabilities dropped. The frontend container is nginx: it serves the built SPA with a strict
CSP and proxies `/api`, `/oauth2` and `/login/oauth2` to the backend, so the browser only ever
talks to one origin. It uses the `dev` profile by default (`TEAMBOARD_DOCKER_PROFILE` in `.env`).

## 4. Mode B: hybrid (IDE debugger, fast restarts)

```bash
make infra      # Postgres, Redis and Mailpit in Docker (waits until healthy)
make backend    # ./gradlew bootRun with the dev profile, using .env and .secrets/keys.env
make frontend   # in a second terminal: npm install (first time) + Vite dev server on :5173
```

Open http://localhost:5173. The Vite dev server proxies `/api`, `/oauth2` and
`/login/oauth2` to `http://localhost:$BACKEND_PORT`, exactly like nginx in Mode A, so cookies are
first-party and CORS never applies. The SPA reloads on save. Sign up, then open the verification
email in Mailpit (http://localhost:8025): its link points at the SPA.

API types are generated from the backend's OpenAPI document: after changing a controller or DTO,
run `./gradlew integrationTest --tests '*OpenApiContractIT' -Dteamboard.openapi.update=true` in
`backend/`, then `npm run gen:api` in `frontend/` (CI fails if either is stale).

`make backend` exports everything from `.env` and `.secrets/keys.env`, then sets
`TEAMBOARD_JWT_KEY_DIR` to `./.secrets/jwt`. It also maps `POSTGRES_PORT`, `REDIS_PORT`,
`BACKEND_PORT` and `MAILPIT_SMTP_PORT` from `.env` onto the backend's own variables.

### Try the auth API with curl

Adjust the port if you changed `BACKEND_PORT`. Emails appear in Mailpit at
http://localhost:8025.

```bash
API=http://localhost:8080; ORIGIN=http://localhost:5173; JAR=$(mktemp)
curl -i -X POST $API/api/auth/signup -H 'Content-Type: application/json' \
     -d '{"email":"ada@example.com","password":"violet-tram-orbit-91","name":"Ada"}'   # 202
# Open the email in Mailpit, copy the token after "#token=":
curl -i -X POST $API/api/auth/verify-email -H 'Content-Type: application/json' -d '{"token":"<token>"}'
curl -s -c $JAR -X POST $API/api/auth/login -H 'Content-Type: application/json' \
     -d '{"email":"ada@example.com","password":"violet-tram-orbit-91"}'   # {"accessToken":...}
curl -s $API/api/users/me -H "Authorization: Bearer <accessToken>"
# Refresh like a browser: CSRF token first, then Origin + header + cookies.
CSRF=$(curl -s -b $JAR -c $JAR $API/api/auth/csrf | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])')
curl -s -b $JAR -c $JAR -X POST $API/api/auth/refresh -H "Origin: $ORIGIN" -H "X-XSRF-TOKEN: $CSRF"
```

### Run and debug in IntelliJ IDEA

1. Open `backend/` as a Gradle project. Set **Project SDK** = 21 and **Gradle JVM** = 21.
2. Create a **Spring Boot** run configuration with main class `com.teamboard.TeamBoardApplication`
   and active profile `dev`.
3. Environment: install the *EnvFile* plugin and add both `.env` and `.secrets/keys.env`.
   Then add `TEAMBOARD_JWT_KEY_DIR=<absolute path to repo>/.secrets/jwt`. If you changed the
   ports in `.env`, also add `TEAMBOARD_DB_PORT`/`TEAMBOARD_REDIS_PORT`/`TEAMBOARD_PORT`/
   `TEAMBOARD_MAIL_PORT`.
4. Start `make infra`, then **Debug** the configuration.

## 5. Ports

All Docker ports bind to `127.0.0.1` only. Change them in `.env` if they clash.

| Service | Default | `.env` variable | URL |
|---------|---------|-----------------|-----|
| Frontend (Vite in Mode B, nginx in Mode A) | 5173 | `FRONTEND_PORT` (Mode A) | http://localhost:5173 |
| Backend API | 8080 | `BACKEND_PORT` | http://localhost:8080 |
| Health | 8080 | – | http://localhost:8080/actuator/health |
| Swagger UI (`dev` profile only) | 8080 | – | http://localhost:8080/swagger-ui.html |
| PostgreSQL | 5432 | `POSTGRES_PORT` | `jdbc:postgresql://localhost:5432/teamboard` |
| Redis | 6379 | `REDIS_PORT` | – |
| Mailpit UI (all dev emails land here) | 8025 | `MAILPIT_UI_PORT` | http://localhost:8025 |
| Mailpit SMTP | 1025 | `MAILPIT_SMTP_PORT` | – |

## 6. Demo accounts

The `dev` profile seeds these on start-up (Mode A and Mode B), once: restarts change nothing.
`make seed` restarts the Docker backend to load them into an existing database. They exist only in
the `dev` profile; `prod` refuses to start if seeding is enabled. Turn seeding off with
`TEAMBOARD_SEED_DEMO_DATA=false`.

**Password for every account: `TeamBoard-demo-2026`** (public on purpose; dev only;
`TEAMBOARD_SEED_PASSWORD` changes it).

| Email | Org | Role | Notes |
|-------|-----|------|-------|
| `owner@acme.example.com` | Acme Corp | OWNER | |
| `admin@acme.example.com` | Acme Corp | ADMIN | |
| `member@acme.example.com` | Acme Corp | MEMBER | owns and is assigned tasks ("own" rules) |
| `viewer@acme.example.com` | Acme Corp | VIEWER | |
| `mfa@acme.example.com` | Acme Corp | MEMBER | **TOTP enabled**; secret `JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP` (add it to an authenticator app as a manual key, or `oathtool --totp -b JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP`) |
| `owner@globex.example.com` | Globex Inc | OWNER | a second tenant, for isolation checks |
| `admin@globex.example.com` | Globex Inc | ADMIN | |
| `member@globex.example.com` | Globex Inc | MEMBER | |
| `viewer@globex.example.com` | Globex Inc | VIEWER | |
| `superadmin@teamboard.example.com` | – | platform super-admin | user list, impersonation, platform audit log, Actuator `metrics` |

Each org has two projects with tasks in every column and a comment. A guided tour of what to try
with these accounts is in [DEMO.md](DEMO.md); `make demo` checks it automatically.

## 7. OAuth apps (Google, GitHub)

Optional. The app runs without them: `GET /api/auth/oauth/providers` returns `[]` and the
SPA hides the buttons. To enable a provider, register an OAuth app and put its credentials in
`.env`:

| Provider | Where | Callback (redirect) URL | Variables |
|----------|-------|-------------------------|-----------|
| Google | Google Cloud Console → APIs & Services → Credentials → OAuth client ID (Web application) | `http://localhost:5173/login/oauth2/code/google` | `TEAMBOARD_OAUTH_GOOGLE_CLIENT_ID`, `TEAMBOARD_OAUTH_GOOGLE_CLIENT_SECRET` |
| GitHub | GitHub → Settings → Developer settings → OAuth Apps | `http://localhost:5173/login/oauth2/code/github` | `TEAMBOARD_OAUTH_GITHUB_CLIENT_ID`, `TEAMBOARD_OAUTH_GITHUB_CLIENT_SECRET` |

Scopes are set by the app (Google `openid profile email`; GitHub `read:user user:email`).
The callback goes to the SPA's origin (port 5173), not to the backend port: the Vite proxy (Mode
B) or nginx (Mode A) forwards it, so the backend sets its OAuth cookies for the origin that later
calls `POST /api/auth/oauth/exchange`. After sign-in the browser lands on `/oauth/callback?code=…`
and the SPA exchanges the code. The integration tests use a local fake provider and need no real
app.

## 8. Tests

| What | Command | Docker? |
|------|---------|---------|
| Backend unit, slice and ArchUnit tests, then frontend Vitest | `make test` | no |
| Integration tests (Testcontainers: Postgres 16, Redis 7, Mailpit) | `make test-it` | yes |
| Everything + static analysis + coverage gate | `make build` | yes |
| Static analysis only (backend and frontend) | `make lint` | no |
| Auto-format (google-java-format, Prettier) | `make format` | no |
| Everything the frontend CI job checks | `cd frontend && npm run verify` | no |
| End-to-end (Playwright, real browser, Mailpit) against the running stack | `make up && make e2e` | yes |
| Self-checking security tour (20 checks) | `make demo` | yes (stack running) |

See [TESTING.md](TESTING.md) for details.

## 9. Resetting the database

```bash
make reset-db   # asks you to type "reset"; scripts/reset-db.sh --yes skips the prompt
```

This deletes the Postgres volume and starts a fresh, empty database (the init script
recreates the roles). Flyway migrates it the next time the backend starts.

## 10. Troubleshooting

| Symptom | Fix |
|---------|-----|
| `Bind for 127.0.0.1:5432 failed: port is already allocated` (or 8080, 6379 …) | Another service uses the port (often a local Postgres). Set `POSTGRES_PORT=55432` (or `BACKEND_PORT=18080`, …) in `.env`. Both modes honour it. Find the culprit with `ss -ltnp \| grep 5432` (Linux) or `lsof -i :5432` (macOS). |
| `error: Java 11 found; Gradle needs 17+` | `export JAVA_HOME=/path/to/jdk-21` (SDKMAN: `sdk install java 21-tem && sdk use java 21-tem`). |
| `Cannot find a Java installation … languageVersion=21` | The Foojay resolver needs internet access to download JDK 21. Install a JDK 21 locally instead. |
| Containers exit with code 137 / builds are killed | Docker is short of memory. Give Docker Desktop ≥ 4 GB (Settings → Resources). |
| `Could not find a valid Docker environment` (Testcontainers) | Docker isn't running, or your user can't reach the socket. **Docker Desktop (Linux):** `systemctl --user start docker-desktop`. **Docker Engine (Linux):** `sudo usermod -aG docker $USER`, then log out and in again. **Colima:** `export DOCKER_HOST=unix://$HOME/.colima/default/docker.sock TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock TESTCONTAINERS_RYUK_DISABLED=false`. |
| Backend fails with `activePrivateKeyReadable` / `everyPublicKeyReadable` | Keys are missing or unreadable: run `make keys`. In Docker, `.secrets/jwt` must be world-readable (the scripts set `755`/`644`; `.secrets` itself stays `700`). |
| `Runtime role "teamboard_app" does not exist` (Flyway V1) | The Postgres volume was created before the init script existed, or with other `.env` users. Run `make reset-db`. |
| `429 rate-limited` while experimenting | Auth endpoints are rate-limited per IP and per email (docs/AUTHENTICATION.md §7). Wait for `Retry-After`, or flush Redis: `docker compose exec redis redis-cli FLUSHALL`. |
| Login says "invalid email or password" although the password is right | The account is locked for 15 minutes after 5 failures (an email in Mailpit says so). Wait, or reset the password via "forgot password". |
| `403 csrf-rejected` on refresh | Fetch `GET /api/auth/csrf` first and send its token as `X-XSRF-TOKEN`, together with the `XSRF-TOKEN` cookie and an allowed `Origin` header. |
| Login works, then every refresh fails (stale refresh cookie) | The `tb_refresh` cookie belongs to an old session or old keys. Delete it in your browser's dev tools (Application → Cookies → localhost) or log out. Safari does not treat `http://localhost` as a secure context, so it drops `Secure` cookies; use Chrome or Firefox locally. |
| CORS error in the browser | You are calling the backend port directly. Use the SPA's origin (http://localhost:5173): the proxy makes every call same-origin. A different page origin must be listed exactly in `TEAMBOARD_ALLOWED_ORIGINS`. |
| `403 csrf-rejected` from the SPA after changing ports | The page origin must equal `TEAMBOARD_ALLOWED_ORIGINS` (the refresh endpoint checks `Origin`). |
| `error: Node.js v18… found; the frontend needs 20+` | Install Node 20 LTS (nvm: `nvm install 20 && nvm use 20`; fnm: `fnm use 20`). |
| `make frontend` shows the page but every call fails with 502/504 | The backend isn't running on `BACKEND_PORT`; start `make backend` (Mode B). |
