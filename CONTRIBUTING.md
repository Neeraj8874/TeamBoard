# Contributing

## Workflow

1. `make hooks` once (needs Node 20): the Husky pre-commit hook runs `spotlessCheck` on staged
   backend files and ESLint + Prettier (lint-staged) on staged frontend files.
2. Before pushing: `make build`. It runs every test, static check and the coverage gate,
   and needs Docker.
3. Every significant decision gets an ADR in `docs/adr/` (`NNNN-kebab-title.md`: context,
   decision, consequences). When a requirement is ambiguous, pick the most secure
   reasonable default and record it.
4. Update the docs in the same change: `docs/PLAN.md` checklist, plus `API.md` and the authz
   test matrix for every new endpoint, plus `CHANGELOG.md`.

## Security rules (non-negotiable)

- **Deny by default.** Every public method on a `@RestController` carries
  `@RequirePermission`, `@RequireUser`, `@RequireSuperAdmin`, `@PreAuthorize` or
  `@PublicEndpoint` (ArchUnit fails the build otherwise). A new route that matches no chain is denied by the catch-all.
- A public auth endpoint needs three things: its path in `AuthEndpoints`, a `permitAll()`
  rule in `AuthSecurityConfig` (everything else under `/api/auth` is denied), and
  `@PublicEndpoint("why")` + `@RateLimited(...)` on the controller method.
- Responses must not reveal whether an account exists: same status, body and (via
  `ResponseTimeEqualizer`) timing. Email is sent through events, after commit.
- Cross-tenant lookups return **404**, never 403. Tenant repositories expose
  `findByIdAndOrgId`, not `findById`.
- Request DTOs are records listing only the bindable fields: no `role`, `orgId` or
  `isSuperAdmin` from bodies.
- Never log secrets: passwords, tokens, codes, full API keys. The masker is a safety net,
  not a licence.
- Compare secrets with `MessageDigest.isEqual`. Store only hashes of tokens and codes.
- No secrets in the repository. Configuration goes in `.env` / `.secrets/` (gitignored);
  tests generate key material at runtime.

## Frontend rules (enforced by `npm run verify`, CI and the pre-commit hook)

- Tokens live in memory only: never `localStorage`, `sessionStorage` or `document.cookie`
  (ESLint). All HTTP goes through `shared/api/http.ts`, which owns the refresh logic.
- `features/x` imports only from `shared/`; `shared/` never imports a feature or `app/`
  (ESLint `import/no-restricted-paths`).
- No hand-written DTO types: use `Api<'XxxResponse'>` from the generated `schema.d.ts`. After a
  backend API change, refresh `openapi/openapi.json` and run `npm run gen:api` (see
  docs/LOCAL_DEVELOPMENT.md).
- `<Can>` / `usePermission` only hide UI; never rely on them for security.
- Forms: a visible label for every field, errors announced through `aria-describedby`
  (`TextField`, `SelectField`); `jsx-a11y` strict must pass.

## Code rules (enforced in the build)

| Rule | Enforced by |
|------|-------------|
| google-java-format | Spotless |
| Methods target ≤ 20 lines (hard limit 30); classes target ≈ 200 lines (hard limit 300) | Checkstyle `MethodLength`, `FileLength` |
| ≤ 6 parameters, cyclomatic complexity ≤ 8, nested `if` depth ≤ 1 (use guard clauses) | Checkstyle |
| No magic numbers (constants or typed `*Properties`), no `TODO`/`FIXME`, no `System.out`, no field `@Autowired` | Checkstyle + ArchUnit |
| One top-level type per file, file name = type name | Checkstyle |
| Javadoc on public interfaces and annotations | Checkstyle `MissingJavadocType` |
| Bug patterns and security bugs | SpotBugs + find-sec-bugs (effort max, threshold low) |
| Best practices, error-prone, design, performance, security rules | PMD 7 (each exclusion is justified in `config/pmd-ruleset.xml`) |
| Layering and feature boundaries, `@Transactional` only in `application` | ArchUnit |
| ≥ 85 % line coverage on `auth`, `security`, `membership`, `apikey` | JaCoCo |

Conventions that reviewers check:

- Constructor injection only. `final` fields. Records for DTOs, commands, events and
  properties. Unmodifiable collections (`List.copyOf`).
- Controllers: HTTP mapping, validation, delegation, nothing else. Services: orchestration
  and transactions. Policies: authorization decisions. Repositories: persistence. Mappers:
  conversion.
- Public methods never return `null`. Use `Optional` for lookups and domain exceptions
  (`extends DomainException`) for failures. No swallowed exceptions.
- No boolean flag parameters: write two intention-revealing methods instead.
- Comments explain **why**, not what.
- Tests: Arrange–Act–Assert, `shouldX_whenY` names; `*Test` = unit, `*IT` = integration.

A suppression (`@SuppressWarnings("PMD.…")`, a SpotBugs exclude, a Checkstyle suppression)
must state its reason next to it and be as narrow as possible.

## Commits

Small, focused commits with imperative subjects, e.g. `Add refresh token reuse detection`.
