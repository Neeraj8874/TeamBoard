# ADR-0014: Tenant isolation in three layers: org-scoped lookups, Hibernate filter, PostgreSQL RLS

- Status: Accepted
- Date: 2026-11-25

## Context
A single missed `where org_id = ?` would leak another tenant's data. The spec requires a
tenant-aware data layer **and** Row-Level Security as defence in depth.

## Decision
1. **Repositories:** tenant repositories expose `findByIdAndOrgId` only and extend Spring
   Data's bare `Repository`. ArchUnit forbids `findById`, `findAllById`, `getReferenceById`
   and `CrudRepository` for entities extending `TenantScopedEntity`, and `findById` on
   tenant application ports.
2. **Hibernate filter** `tenantFilter` on `TenantScopedEntity` (`org_id = :orgId`).
3. **RLS policies** on every tenant table reading `app_current_org_id()` and
   `app_current_user_id()`. These are SQL functions over `current_setting(..., true)` that
   return NULL (match nothing) when unset.
- Layers 2 and 3 are switched on in one place: `TenantAwareTransactionManager.doBegin`.
  Right after the transaction starts it calls
  `set_config('app.current_org_id', <org>, true)` / `app.current_user_id` and enables the
  filter. `is_local = true` ties the settings to the transaction, so a pooled connection can
  never carry a previous request's tenant. Hooking the transaction manager (rather than an
  aspect on `@Transactional`) also covers `TransactionTemplate` and `REQUIRES_NEW`.
- The tenant is bound (`TenantContext`) only by the permission check, after membership has
  been verified, and cleared by a servlet filter at both ends of every request.
- Composite foreign keys keep children in their parent's org at the database level.
- `organizations` and `memberships` have policies that also allow reads by the current user
  (org switcher, authorization before a tenant is bound). Writes always require the tenant.

## Consequences
- One extra round trip (`select set_config(...)`) per transaction for authenticated requests.
- Work without a bound tenant (async jobs, the purge job) sees no tenant rows. Future
  cross-tenant jobs must bind each tenant explicitly or run as a dedicated role.
- Org creation binds the new org id before its transaction, so the inserts pass `WITH CHECK`
  like every other tenant write.
- `TenantIsolationIT` proves layer 3 alone: raw SQL inside tenant A returns no B rows, an
  UPDATE of B's rows affects nothing, and an INSERT into B fails with an RLS error.
