# ADR-0004: Deny by default from Phase 0; actuator and API-docs exposure

- Status: Accepted
- Date: 2026-11-24

## Context
With `spring-boot-starter-security` on the classpath, Boot's default chain enables form
login and a generated in-memory user. The spec requires deny-by-default and super-admin-only
actuator access, but the super-admin role only arrives in Phase 5. Swagger UI exposes the
full API map.

## Decision
- `UserDetailsServiceAutoConfiguration` is excluded; no default user ever exists.
- Ordered `SecurityFilterChain` beans with explicit `securityMatcher`s; the last is a
  catch-all `denyAll()`.
- Actuator: `health` and `info` are `permitAll`, with `show-details: never`. **Every other
  actuator endpoint is `denyAll` until Phase 5**, when it becomes super-admin-only. Only
  `health,info` are exposed over HTTP at all.
- Swagger/OpenAPI: a chain is registered **only when `springdoc.api-docs.enabled=true`**
  (the `dev`/`test` profiles) and allows `GET` only. Otherwise the paths hit the catch-all.
- 401/403 are RFC 7807 problems with generic details (no hint of *why* authentication
  failed, no permission names). Problem `type` URIs are URNs (`urn:teamboard:problem:<code>`)
  so no documentation host is implied.

## Consequences
- In Phases 0–4, operators cannot use actuator metrics over HTTP. This is acceptable and safer.
- Each new chain must be added with an explicit order (`SecurityChainOrder`) ahead of the
  catch-all.
