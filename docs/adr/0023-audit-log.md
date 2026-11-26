# ADR-0023: The audit log

- Status: Accepted
- Date: 2026-11-25

## Context
The spec requires:

- an append-only audit log, written by an `@TransactionalEventListener` from events published
  through `ApplicationEventPublisher`;
- security failures written in `REQUIRES_NEW`, so they survive a rollback;
- no update or delete in the repository, and no UPDATE or DELETE grant for the database role;
- org admins able to view and filter their org's log, with no edit API.

Since Phase 1 every feature has published `SecurityEvent`s to the security log.

## Decision

### One event type, carrying its own audit details
- `SecurityEvent` moved to the shared kernel (`common.audit`). It has default methods that events
  override:
  - `auditOrgId`;
  - `auditSubjectUserId`;
  - `auditTarget`;
  - `auditMetadata`;
  - `auditedOnRollback`.

  A new auditable fact is one event class, and no central switch needs editing.
- **Who acted is not part of the event** when someone is signed in: the audit writer reads it
  from the security context (user, API key and impersonator), so a publisher cannot forget or
  forge it. `auditSubjectUserId` stands in only when nobody is authenticated (sign-in, emailed
  links).
- Metadata never contains emails, names, tokens or codes. Emails stay in the users table; the
  entry references the user id.

### When it is written
- `AuditEventListener` handles both cases:
  - **ordinary events** after commit; a rolled-back action is not recorded;
  - **failures** (`LOGIN_FAILURE`, `ACCOUNT_LOCKED`, `SECURITY_TOKEN_REUSE`,
    `IMPERSONATED_REQUEST`) after completion, commit or rollback alike.
- Events published outside a transaction are written immediately (`fallbackExecution`).
- Every entry is written by `AuditLogWriter` in its **own `REQUIRES_NEW` transaction**, bound to
  the event's org (or to none).
- A failed audit write cannot undo an action that already committed. It is logged at ERROR, and
  the event is already in the `teamboard.security` log.

### What is recorded
- Logins (success and failure) and logouts.
- Token reuse and lockouts.
- MFA enable, disable and backup-code changes.
- Password and email changes.
- Role changes, removals and ownership transfers.
- Invitations: created, revoked and accepted.
- API keys: created and revoked.
- Impersonation: started and ended, plus every impersonated request.
- All deletes: org, project, task and comment.

### Append-only, three times over
1. **Code:** `AuditRecorder` has only `append`, and the entity is `@Immutable`. An ArchUnit rule
   forbids update, delete, save, merge and similar methods anywhere in `audit`.
2. **Grants:** the runtime role has `SELECT, INSERT` only.
3. **Trigger:** a trigger rejects `UPDATE`, `DELETE` and `TRUNCATE` for **every** role, the owner
   included. Only a migration that drops the trigger could change history.

### Tenancy
- `org_id` is nullable (platform entries) and has **no foreign key**, so a deleted org's record
  survives.
- The entity is not a `TenantScopedEntity`. RLS policy `org_id IS NOT DISTINCT FROM
  app_current_org_id()`:
  - a tenant transaction sees and writes only its org's entries;
  - a transaction with no tenant sees only platform entries.
- Org admins read `GET /api/orgs/{orgId}/audit-log` (`audit:read`: OWNER and ADMIN). The filters
  are `action`, `actorUserId`, `resourceType`, `resourceId`, `from` and `to`, newest first, with a
  maximum page size of 100.
- Super-admins read `GET /api/admin/audit-log` for platform entries, or `?orgId=` for one org,
  including a deleted one. The org is bound *before* the read transaction, so RLS still confines
  the query.

## Consequences
- The writes are synchronous: each audited action costs one extra small transaction on the
  request thread. That is simple and consistent, at a small latency cost.
- There is no retention or purge job. The runtime role cannot delete entries, so retention needs
  an owner-run, trigger-aware procedure (DEPLOYMENT.md).
