# TeamBoard

A multi-tenant project and task manager. Its real purpose is to show **complete, correct
authentication and authorization** with Spring Boot 3.5 and Spring Security 6. Security is
the primary feature.

> **Status: all phases (0–7) complete.** Authentication (Argon2, RS256 JWT + rotating refresh
> tokens, OAuth with PKCE, TOTP MFA, sudo mode), authorization (DB-resolved RBAC, policies,
> Hibernate filter + PostgreSQL RLS), scoped API keys, an append-only audit log, super-admin
> impersonation, a React SPA with in-memory tokens, an attack-test catalogue, Playwright E2E,
> demo data and a threat model ([docs/SECURITY.md](docs/SECURITY.md)). Plan and deviations:
> [docs/PLAN.md](docs/PLAN.md).

## Features

| | Phase |
|---|---|
| Deny-by-default filter chains, RFC 7807 errors, security headers, secret-masking JSON logs | ✅ 0 |
| Non-owner DB runtime role (RLS-ready), Flyway, fail-fast `prod` configuration | ✅ 0 |
| Signup / login, Argon2, RS256 JWT access tokens + rotating opaque refresh tokens, sessions, lockout, rate limits | ✅ 1 |
| Orgs (tenants), RBAC with a central permission catalogue, Hibernate filter + PostgreSQL RLS | ✅ 2 |
| Invitations, role management, ownership transfer with sudo mode (password re-authentication) | ✅ 3 |
| Google/GitHub OAuth (SPA code handoff), TOTP MFA, sudo mode for the remaining sensitive actions | ✅ 4 |
| Scoped API keys, audit log, super-admin impersonation | ✅ 5 |
| React SPA (in-memory tokens, silent refresh, permission-aware UI) | ✅ 6 |
| Attack test suite, E2E, coverage gate, threat model, seed data, demo | ✅ 7 |

## Quick start (everything in Docker)

Requires Docker with Compose v2.20+ and OpenSSL.

```bash
cp .env.example .env      # replace the "change-me" passwords
make keys                 # JWT signing keys + MFA key into ./.secrets (gitignored)
make up                   # build and start frontend, backend, Postgres, Redis, Mailpit
```

Open **http://localhost:5173** and sign up. The verification email (and every other email)
appears in Mailpit at http://localhost:8025. The API can also be driven with curl
([docs/LOCAL_DEVELOPMENT.md](docs/LOCAL_DEVELOPMENT.md#try-the-auth-api-with-curl)).

Without Make: `scripts/keys.sh && scripts/up.sh` (Windows: `scripts/keys.ps1`, `scripts/up.ps1`).

For IDE development (hot reload, debugger), see [docs/LOCAL_DEVELOPMENT.md](docs/LOCAL_DEVELOPMENT.md).

**Demo credentials** (seeded automatically in the `dev` profile; password `TeamBoard-demo-2026`
for all): `owner@acme.example.com`, `admin@…`, `member@…`, `viewer@acme.example.com`, the same for
`globex.example.com`, `mfa@acme.example.com` (TOTP secret `JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP`) and
`superadmin@teamboard.example.com`. Full table:
[docs/LOCAL_DEVELOPMENT.md](docs/LOCAL_DEVELOPMENT.md#6-demo-accounts). Then try
**`make demo`** (a 20-step self-checking security tour, [docs/DEMO.md](docs/DEMO.md)) and
**`make e2e`** (Playwright).

## Common commands

`make help` lists everything. The most used: `make test` (fast, no Docker), `make test-it`,
`make build` (all tests and gates), `make lint`, `make format`, `make infra`,
`make backend`, `make frontend`, `make seed`, `make demo`, `make e2e`, `make logs`, `make down`, `make reset-db`, `make rotate-keys`.

## Documentation

| Doc | Contents |
|-----|----------|
| [docs/PLAN.md](docs/PLAN.md) | Phase plan, assumptions, checklist, deviations |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | C4 diagrams, package structure, filter chains, request lifecycle |
| [docs/AUTHENTICATION.md](docs/AUTHENTICATION.md) | Token formats, cookie flags, sequence diagrams for every auth flow, rate limits, key rotation |
| [docs/AUTHORIZATION.md](docs/AUTHORIZATION.md) | Role × permission matrix, enforcement layers, RLS policies, 404 vs 403, how to add an endpoint |
| [docs/API.md](docs/API.md) | Every endpoint with its access rule and error codes |
| [docs/LOCAL_DEVELOPMENT.md](docs/LOCAL_DEVELOPMENT.md) | Prerequisites, Modes A/B, IntelliJ, ports, troubleshooting |
| [docs/DATABASE.md](docs/DATABASE.md) | ER diagram, tables, RLS policies, roles and grants, migrations workflow |
| [docs/TESTING.md](docs/TESTING.md) | Test suites (unit, integration, frontend, E2E), coverage gate, attack catalogue, authorization matrix |
| [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) | Profiles, environment variables, images, key rotation, super-admins, audit retention, production checklist |
| [docs/SECURITY.md](docs/SECURITY.md) | STRIDE threat model, OWASP Top 10, secrets and key rotation, dependencies, vulnerability reporting, residual risks |
| [docs/DEMO.md](docs/DEMO.md) | Guided security tour on the demo data; what `make demo` checks |
| [docs/adr/](docs/adr/) | Architecture Decision Records |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Engineering rules and workflow |
| [CHANGELOG.md](CHANGELOG.md) | Changes per phase |

