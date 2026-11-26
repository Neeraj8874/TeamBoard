# ADR-0001: Package by feature, hexagonal layers inside each feature

- Status: Accepted
- Date: 2026-11-24

## Context
TeamBoard has a dozen features (auth, org, membership, task, …), each with HTTP, use-case,
domain and persistence code. Package-by-layer scatters a feature across the tree, and nothing
stops a controller from reaching into another feature's repository. The spec requires
searchability, SOLID boundaries, and domain code free of framework imports.

## Decision
- Top-level packages are features (`com.teamboard.<feature>`), plus a shared kernel
  (`common`) and cross-cutting `security`.
- Inside a feature: `api` → `application` (use cases, **ports** it owns) → `domain` (pure
  Java) ← `infrastructure` (JPA, Redis, Nimbus, SMTP adapters implementing the ports).
- Cross-feature access only through another feature's `application` (or `domain` types);
  `api` and `infrastructure` are feature-private. `common` depends on no feature.
- Predictable type suffixes (`*Controller`, `*Service`, `*Policy`, `*Properties`, …).
- ArchUnit enforces all of the above in `./gradlew build`.

## Consequences
- A feature can be found, reviewed and deleted as a unit; adapters are swappable (O/C, DIP).
- Some indirection: services call ports, not Spring Data repositories directly.
- Rules for layers that do not exist yet use `allowEmptyShould(true)` and activate
  automatically when the first class appears.
