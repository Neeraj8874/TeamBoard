# Authorization

What an authenticated caller may do. Who the caller is comes from [AUTHENTICATION.md](AUTHENTICATION.md).

> Status: **complete.** RBAC, the permission check, ownership policies, three-layer tenant
> isolation, invitations, role management, ownership transfer, org deletion, API-key scopes,
> super-admin impersonation and the audit log are implemented and tested.

## 1. Model

- **Organization = tenant.** Every tenant-owned row carries `org_id`.
- A user may belong to many orgs with a **different role in each** (`memberships`).
- Roles never appear in tokens (ADR-0008). Each org-scoped request resolves the caller's
  role from the database, cached in Redis for at most 60 s and evicted on every membership
  change.
- Permissions are a closed catalogue (`Permission` enum, codes like `task:update`). Roles
  map to permissions in **one** class, `RolePermissions`.

## 2. Role × permission matrix

Pinned by `RolePermissionsTest`; enforced end to end by `AuthorizationMatrixIT`.

| Permission | Code | OWNER | ADMIN | MEMBER | VIEWER |
|------------|------|:-----:|:-----:|:------:|:------:|
| ORG_READ | `org:read` | ✅ | ✅ | ✅ | ✅ |
| ORG_UPDATE | `org:update` | ✅ | ✅ | | |
| ORG_DELETE | `org:delete` | ✅ | | | |
| ORG_TRANSFER_OWNERSHIP | `org:transfer-ownership` | ✅ | | | |
| MEMBER_READ | `member:read` | ✅ | ✅ | ✅ | ✅ |
| MEMBER_INVITE | `member:invite` | ✅ | ✅ | | |
| MEMBER_UPDATE_ROLE | `member:update-role` | ✅ | ✅¹ | | |
| MEMBER_REMOVE | `member:remove` | ✅ | ✅¹ | | |
| PROJECT_CREATE | `project:create` | ✅ | ✅ | | |
| PROJECT_READ | `project:read` | ✅ | ✅ | ✅ | ✅ |
| PROJECT_UPDATE | `project:update` | ✅ | ✅ | | |
| PROJECT_DELETE | `project:delete` | ✅ | ✅ | | |
| TASK_CREATE | `task:create` | ✅ | ✅ | ✅ | |
| TASK_READ | `task:read` | ✅ | ✅ | ✅ | ✅ |
| TASK_UPDATE | `task:update` | ✅ | ✅ | | |
| TASK_UPDATE_OWN | `task:update-own` | ✅ | ✅ | ✅ | |
| TASK_DELETE | `task:delete` | ✅ | ✅ | | |
| TASK_DELETE_OWN | `task:delete-own` | ✅ | ✅ | ✅ | |
| COMMENT_CREATE | `comment:create` | ✅ | ✅ | ✅ | |
| COMMENT_DELETE_OWN | `comment:delete-own` | ✅ | ✅ | ✅ | |
| COMMENT_DELETE_ANY | `comment:delete-any` | ✅ | ✅ | | |
| APIKEY_MANAGE | `apikey:manage` | ✅ | ✅ | | |
| AUDIT_READ | `audit:read` | ✅ | ✅ | | |

¹ Narrowed by the role-management rules (§6): an ADMIN may grant only MEMBER or VIEWER and
may change or remove only MEMBERs and VIEWERs; nobody changes their own role; an org always
has exactly one OWNER.

Each role's permissions are a superset of the role below it.

## 3. Enforcement layers

```mermaid
flowchart TD
    R["GET /api/orgs/{orgId}/tasks/{taskId}<br/>Bearer token or X-API-Key"] --> A["API filter chain<br/>JWT valid, session not revoked → AuthenticatedUser<br/>or key verified → ApiKeyPrincipal"]
    A --> P["@RequirePermission(TASK_READ)<br/>PermissionAuthorizationManager"]
    P -->|"role of (user or key creator, orgId)<br/>Redis → DB; key: ∩ scopes"| M{member?}
    M -->|no| N404["404 org-not-found"]
    M -->|"yes, lacks permission"| N403["403 access-denied"]
    M -->|"yes, has permission"| B["bind TenantContext(orgId) + CurrentActor"]
    B --> S["TaskService<br/>TaskPolicy for *_OWN"]
    S -->|"not own"| X403["403 access-denied"]
    S --> Q["TaskRepository.findByIdAndOrgId(taskId, orgId)"]
    Q --> TX["TenantAwareTransactionManager<br/>Hibernate tenantFilter(orgId)<br/>set_config('app.current_org_id', orgId, true)"]
    TX --> DB[("PostgreSQL RLS<br/>org_id = app_current_org_id()")]
    DB -->|"no row (other tenant / unknown)"| T404["404 task-not-found"]
```

### 3.1 Permission check: `@RequirePermission`

```java
@PutMapping("/tasks/{taskId}")
@RequirePermission({Permission.TASK_UPDATE, Permission.TASK_UPDATE_OWN}) // any of
public TaskResponse update(@PathVariable UUID orgId, @PathVariable UUID taskId, ...)
```

- Implemented by `PermissionAuthorizationManager`, an `AuthorizationManager<MethodInvocation>`
  registered as a method-security interceptor next to Spring's `@PreAuthorize`.
- It reads the `UUID orgId` argument (ArchUnit: every `@RequirePermission` method has one),
  looks up the caller's role, and checks that the role grants **any** listed permission.
- On success it binds `TenantContext` (the org) and `CurrentActor` (org, user, role) for the
  rest of the request. `OrgContextCleanupFilter` clears both at the start and end of every
  request.
- User-scoped endpoints (`/api/sessions`, `/api/users/me`, `POST|GET /api/orgs`) use
  `@PreAuthorize("isAuthenticated()")` and take no user id from the request. Public ones
  use `@PublicEndpoint`. ArchUnit fails the build if a controller method has none of the
  three.

### 3.2 Ownership: policies

`*_OWN` permissions need the loaded resource, so the service applies a policy after the
lookup (ADR-0013):

| Policy | Rule |
|--------|------|
| `TaskPolicy.canUpdate` | `task:update`, or `task:update-own` and the caller **created or is assigned** the task |
| `TaskPolicy.canDelete` | `task:delete`, or `task:delete-own` and the caller **created** the task |
| `CommentPolicy.canDelete` | `comment:delete-any`, or `comment:delete-own` and the caller **wrote** the comment |

A policy refusal is `403 access-denied`. The caller can already read the resource, so
there is nothing left to hide.

### 3.3 Tenant isolation at the data layer (ADR-0014)

Three independent layers. Any one of them would stop a cross-tenant read on its own.

1. **Org-scoped lookups.** Tenant repositories (application ports and Spring Data
   interfaces) offer `findByIdAndOrgId`, never `findById`. They extend Spring Data's bare
   `Repository`, not `CrudRepository`. ArchUnit (`TenancyRulesTest`) fails the build on a
   tenant repository that exposes `findById`, `findAllById` or `getReferenceById`.
2. **Hibernate filter.** Tenant entities extend `TenantScopedEntity`, which declares
   `@Filter(name = "tenantFilter", condition = "org_id = :orgId")`.
   `TenantAwareTransactionManager` enables it at the start of every transaction that runs
   inside a tenant. (Filters do not apply to loads by primary key, which is why layer 1
   exists.)
3. **PostgreSQL Row-Level Security.** The same transaction hook runs
   `set_config('app.current_org_id', …, true)` and `app.current_user_id`. They are
   transaction-local, so pooled connections cannot leak them. Every tenant table has a
   policy `USING (org_id = app_current_org_id()) WITH CHECK (org_id = app_current_org_id())`.
   The app connects as `teamboard_app`, which owns no table and has `NOBYPASSRLS`, so the
   policies always apply (ADR-0003). With no tenant bound, `app_current_org_id()` is NULL
   and matches nothing.

The database also keeps children in their parent's org with composite foreign keys:
`tasks (project_id, org_id) → projects (id, org_id)`,
`comments (task_id, org_id) → tasks (id, org_id)`, and
`tasks (org_id, assignee_id) → memberships (org_id, user_id)` (the assignee must be a
member; leaving the org unassigns).

| Table | `USING` (read/update/delete) | `WITH CHECK` (insert/update) |
|-------|------------------------------|------------------------------|
| `organizations` | SELECT: `id = current org` **or** the current user is a member (org switcher). UPDATE, DELETE: `id = current org` only | `id = current org` |
| `memberships` | SELECT: `org_id = current org` **or** `user_id = current user` (authorizing before a tenant is bound). UPDATE, DELETE: `org_id = current org` only | `org_id = current org` |
| `projects`, `tasks`, `comments`, `invitations` | `org_id = current org` | `org_id = current org` |

`memberships` (V4) and `organizations` (V5) have one policy per command, so an org is
deletable only inside its own tenant context, and a user's own membership in another org is
readable from anywhere but writable only inside that org. The runtime role may update only the
`role` column. The one deliberate cross-tenant read is the `invitation_org_id(token_hash)`
function (§7).

## 4. 404 versus 403 (ADR-0012)

| Situation | Status |
|-----------|--------|
| Not authenticated | 401 |
| Authenticated, not a member of `{orgId}` (or the org doesn't exist) | **404** `org-not-found` |
| Member, but the role lacks the permission | 403 `access-denied` |
| Member with permission, resource id belongs to another org or doesn't exist | **404** `<resource>-not-found` |
| Member with `*_OWN` only, resource visible but not theirs | 403 `access-denied` |
| Member with the permission, but a role-management rule refuses (§6) | 403 with the rule's code |
| Sensitive action without a recent password check (§8) | 403 `reauthentication-required` |
| Request body fails validation | 400, *before* the membership check (identical for every org id, so it reveals nothing) |

Rule of thumb: the caller learns nothing about data outside their tenants. Inside their
tenant, they get honest answers about what they may do.

## 5. Effective permissions for the UI

`GET /api/orgs/{orgId}/me/permissions` →
`{"orgId": "…", "role": "MEMBER", "permissions": ["comment:create", …]}`. The SPA hides or
disables controls with it (`<Can permission="task:delete">`, Phase 6). It is a convenience
only: the server enforces everything above regardless.

## 6. Role management (ADR-0015)

All rules live in `RoleAssignmentPolicy` and apply on top of the permission check.

| Rule | Refusal (403) |
|------|---------------|
| Nobody changes or removes their own membership | `cannot-change-own-membership` |
| OWNER is never assigned or invited, and the owner is never changed or removed: ownership moves only by transfer | `owner-requires-transfer` |
| OWNER may grant ADMIN, MEMBER, VIEWER; ADMIN may grant MEMBER, VIEWER (role changes **and** invitations) | `role-not-assignable` |
| OWNER manages every other member; ADMIN manages only MEMBERs and VIEWERs | `member-not-manageable` |
| Only the current owner transfers, and not to themselves | `not-owner`, `ownership-transfer-to-self` |

| Who acts ↓ / on whom → | OWNER | ADMIN | MEMBER | VIEWER |
|------------------------|:-----:|:-----:|:------:|:------:|
| OWNER | transfer only | change, remove | change, remove | change, remove |
| ADMIN | – | – | change (to MEMBER/VIEWER), remove | change (to MEMBER/VIEWER), remove |
| MEMBER, VIEWER | – | – | – | – |

- **Checked on current data.** The permission check uses the cached role. The service then
  locks both membership rows (`FOR UPDATE`, in user-id order, so there is no deadlock) and
  re-applies the rules to the roles as they are now. An admin demoted mid-request cannot act
  on the role they held a moment ago.
- **Ownership transfer** (`org:transfer-ownership` + `@RequiresRecentAuth`): in one
  transaction the owner becomes ADMIN, the target becomes OWNER (demote first: the
  one-OWNER index holds at every statement), and `organizations.owner_id` follows.
- **Cache coherence.** Every membership write goes through `MembershipRegistry`, which evicts
  the cached role immediately and again when the transaction completes. A concurrent request
  cannot re-cache the old role in between. A removed member's next request is already a 404.
- **Removal** deletes the membership. Tasks assigned to the member become unassigned (foreign
  key); tasks and comments they wrote stay.

## 7. Invitations (ADR-0016)

- Sent by `member:invite` holders, for ADMIN (owner only), MEMBER or VIEWER. Valid 72 h,
  single use, emailed as `…/invitations/accept#token=…`; only the SHA-256 hash is stored. A
  new invitation to the same address revokes the previous one. Rate-limited to 30 per inviter
  per hour.
- **Accepting** (`POST /api/invitations/accept`) is user-scoped: the invitee is not a member,
  so nothing binds a tenant for them. `invitation_org_id(token_hash)`, a `SECURITY DEFINER`
  function, maps the hash of a *pending* token to its org id and reveals nothing else. The
  application then binds that org and runs the acceptance as a normal tenant transaction
  under the Hibernate filter and RLS.
- The caller's email must be **verified** and **equal** to the invited address. A mismatch
  answers `403 invitation-email-mismatch` without naming the invited address, and leaves the
  invitation usable by the right person. Unknown, expired, revoked and used tokens all answer
  `400 invalid-invitation`.

## 8. Sudo mode

`@RequiresRecentAuth` runs after the permission check: a non-member still gets 404 and a
member without the permission 403 before anyone is asked for a password. See
[AUTHENTICATION.md §11](AUTHENTICATION.md). ArchUnit requires a real authorization annotation
next to it.

| Endpoint | Authorization | Sudo |
|----------|---------------|------|
| `POST /api/orgs/{orgId}/ownership-transfer` | `org:transfer-ownership` (OWNER) | ✔ |
| `DELETE /api/orgs/{orgId}` | `org:delete` (OWNER) | ✔ |
| `PUT /api/users/me/password`, `POST /api/users/me/email-change` | own account | ✔ |
| `POST /api/users/me/mfa/enrollment`, `…/enrollment/confirm`, `…/backup-codes`, `DELETE /api/users/me/mfa` | own account | ✔ |
| `DELETE /api/users/me/oauth-accounts/{provider}` | own account | ✔ |

### Org deletion (ADR-0020)

Hard delete by the OWNER in sudo mode; foreign keys cascade to everything in the tenant.
`MembershipRegistry.forgetOrganization` locks and evicts every member's cached role before the
delete and again after commit, so nobody keeps access through the cache
(`OrganizationDeletionIT`). Like ownership transfer, it is not in the authorization matrix (a
successful call would remove the org every later case needs); its IT covers each caller type.

## 9. API keys (ADR-0021)

Org-scoped machine credentials: `X-API-Key: tb_live_<prefix>_<secret>`. They go through the
**same** `@RequirePermission` check as users; the scopes narrow the creator's role.

| Rule | Behaviour |
|------|-----------|
| Acts as | The member who created it: `created_by` of rows it creates, ownership rules, role-assignment rules |
| Effective permissions | `scopes ∩ permissions(creator's current role)`, resolved per request |
| Creator demoted | The key shrinks on its next request |
| Creator removed from the org | 401 (authentication); 404 (permission check) |
| Other org | 404, like a non-member |
| Scopes allowed | Only permissions the creator holds (`403 api-key-scope-not-held`) |
| Never delegable | `apikey:manage`, `org:delete`, `org:transfer-ownership` (`400 invalid-api-key-scope`) |
| Account-level endpoints (`@RequireUser`) | 403: `/api/users/**`, `/api/orgs` list/create, sessions, invitation acceptance, admin API |
| Sudo-mode endpoints | 403: a key can never re-authenticate |
| Key plus `Authorization` header | 401 (ambiguous credentials) |
| Revoked, expired, malformed, wrong secret | 401, identical responses |

Creating a key needs `apikey:manage` (OWNER, ADMIN) **and** sudo mode. The value is shown once.
Only the SHA-256 of the whole key is stored, and the prefix is the lookup handle. Because the
request has no tenant yet, the definer function `api_key_org_id(prefix)` finds the org, and the
key is then loaded under RLS in that org. `GET /api/orgs/{orgId}/me/permissions` called with a
key returns the key's effective permissions.

Org-scoped controllers must take the caller from `CurrentActor`, never from
`@AuthenticationPrincipal`: for a key that principal is not a user. ArchUnit enforces this.

## 10. Super-admin and impersonation (ADR-0022)

**Super-admin** is a platform flag (`users.is_super_admin`), read from the database on every
check and never put in a token. The runtime DB role cannot write that column, so it is granted
by a DBA only (DEPLOYMENT.md). `@RequireSuperAdmin` grants a user signed in **as themselves**:
never an impersonation token or an API key. It guards:

- `/api/admin/**`: the user list, impersonation and the platform audit log;
- Actuator endpoints other than `health` and `info` (currently `metrics`).

**Impersonation:**

| Rule | Behaviour |
|------|-----------|
| Start | `POST /api/admin/users/{userId}/impersonation {reason}`: super-admin + sudo mode + a reason of 10–500 characters |
| Who | Any live account except oneself (`cannot-impersonate-self`) and other super-admins (`cannot-impersonate-super-admin`) |
| Token | An access token with `sub` = user, a fresh `sid`, and RFC 8693 `act: {sub: admin, sid: admin's session}`; at most 30 minutes; never refreshed |
| Acts as | The user, in the user's orgs with the user's roles |
| Blocked (`403 not-allowed-while-impersonating`) | `@NotWhileImpersonating` controllers and methods (sessions, MFA, password, email, linked providers, API keys, invitation acceptance, admin API) and every `@RequiresRecentAuth` endpoint |
| Ends | `DELETE /api/impersonation/current`, expiry, or the super-admin's own session ending (logout or revocation) |
| Banner | `GET /api/impersonation/current`: user, impersonator and expiry; 404 `not-impersonating` for an ordinary token |
| Audit | `IMPERSONATION_STARTED` (with the reason), `IMPERSONATION_ENDED`, an `IMPERSONATED_REQUEST` entry for every request (method, path, status), and `impersonator_id` on every other entry |

## 11. Audit log (ADR-0023)

`GET /api/orgs/{orgId}/audit-log` needs `audit:read` (OWNER and ADMIN; delegable to API keys).
Filters: `action`, `actorUserId`, `resourceType`, `resourceId`, `from`, `to`. There is no edit API,
and the table is append-only for every database role. RLS shows a tenant transaction only its own
org's entries.

## 12. Checklists

### Adding a permission

1. Add the constant with its code to `Permission`.
2. Grant it to roles in `RolePermissions`.
3. Update `RolePermissionsTest` and the matrix table above.
4. Use it on an endpoint (below).

### Adding an org-scoped endpoint

1. Put it under `/api/orgs/{orgId}/…` with a `@PathVariable UUID orgId` parameter.
2. Annotate it with `@RequirePermission(...)`; ArchUnit fails the build otherwise. Take the
   caller from `CurrentActor`, never `@AuthenticationPrincipal`: API keys call these endpoints too.
3. Request DTO: a record with only the client-settable fields (never `orgId`,
   `createdBy`, `role`).
4. Service: take the org from the path or `CurrentActor`. Look resources up with
   `findByIdAndOrgId`, apply a policy for `*_OWN` permissions, and throw
   `XxxNotFoundException` (404) for missing ids.
5. New tenant table: `org_id NOT NULL`, `(org_id, …)` indexes, composite FKs to the
   parent, `ENABLE ROW LEVEL SECURITY`, a `*_tenant` policy, and minimal grants. The
   entity extends `TenantScopedEntity`.
6. Sensitive action? Add `@RequiresRecentAuth` as well. Does it change how someone
   authenticates, or create a credential? Add `@NotWhileImpersonating`.
7. Destructive or security-relevant? Publish a `SecurityEvent` so it is audited.
8. Add a row to `AuthorizationMatrix` (with its permission, for the API-key callers) and to
   `docs/API.md`. Add an IDOR case to
   `TenantIsolationIT` if it exposes a new resource type.
