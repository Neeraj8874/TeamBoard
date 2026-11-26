# ADR-0016: Accepting an invitation across the tenant boundary

- Status: Accepted
- Date: 2026-11-25

## Context
Invitations are tenant rows (`org_id`, RLS). The person accepting one is, by definition, not a
member yet, so the permission check cannot bind a tenant for them, and RLS hides the invitation.
Something has to map an invitation token to its org without opening a general cross-tenant read.

## Decision
- **Only the token's hash** is stored (SHA-256 of 256 random bits, like every emailed token).
  The link carries the token in the URL fragment (`/invitations/accept#token=…`), which browsers
  never send to servers.
- A **`SECURITY DEFINER` function `invitation_org_id(token_hash)`** owned by the schema owner
  returns the org id of a *pending* invitation with that exact hash, and nothing else. Its
  `search_path` is pinned, `PUBLIC` has no `EXECUTE`, and only the runtime role may call it.
- The application then binds that org (`TenantContext`) and runs the acceptance as an ordinary
  tenant transaction: the invitation is loaded with `findByTokenHashAndOrgId … FOR UPDATE` under
  the Hibernate filter and RLS, and the membership insert passes the RLS `WITH CHECK`.
- Acceptance requires, in order: a pending invitation (locked, so two accepts cannot both win);
  a **verified** email on the caller's account (`403 email-not-verified`); that email equal to
  the invited one after normalisation (`403 invitation-email-mismatch`, which does not reveal
  the invited address); and no existing membership (`409 already-member`). Only then is the
  invitation consumed. A failed check leaves the invitation usable by the right person.
- Unknown, expired, revoked and used tokens all answer `400 invalid-invitation`.
- Re-inviting an address revokes its outstanding invitation first (partial unique index: one
  outstanding invitation per org and address), so only the newest link works.
- Inviting is rate-limited per inviter (30 per hour), because each invitation emails an arbitrary
  address.

## Alternatives considered
- An RLS policy that exposes invitations whose email matches the current user's email: it would
  need the email in a session setting and would expose every pending invitation for that address,
  not just the one whose token the caller holds.
- Running the lookup as the schema owner from the application: the application would then hold a
  credential that bypasses RLS everywhere (ADR-0003 forbids it).

## Consequences
- The function is the only cross-tenant read path in the schema. `TenantIsolationIT` checks that
  it answers nothing for an unknown hash.
