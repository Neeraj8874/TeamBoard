# ADR-0012: Cross-tenant access answers 404, not 403

- Status: Accepted
- Date: 2026-11-25

## Context
A 403 for "this exists but is not yours" confirms that an org, project or task id is valid.
That helps attackers enumerate tenants and verify leaked ids (IDOR reconnaissance). The spec
requires 404.

## Decision
- A caller who is not a member of `{orgId}` gets `404 org-not-found`, the same as for an org
  that does not exist. This is decided in the permission check, before any controller code.
- Inside an org, resource lookups are `findByIdAndOrgId`; another tenant's id is
  indistinguishable from a random one (`404 <resource>-not-found`).
- 403 is reserved for callers who can already see the resource or the org: a member whose
  role lacks the permission, or a `*_OWN` permission on someone else's item.
- Body validation runs before the membership check, so an invalid body answers 400 for any
  org id. That is the same for existing and non-existent orgs, so it reveals nothing.

## Consequences
- Clients cannot tell "not a member" from "no such org"; the SPA shows "not found".
- Debugging access problems relies on server logs (request id) rather than the status code.
