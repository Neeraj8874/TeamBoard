# ADR-0021: Org-scoped API keys

- Status: Accepted
- Date: 2026-11-25

## Context
The spec asks for API keys that are:

- org-scoped and shown once (`tb_live_<prefix>_<secret>`);
- stored hashed (SHA-256, looked up by prefix);
- limited to explicit scopes that are a subset of the creator's own permissions;
- optionally expiring and revocable;
- checked by the same permission check as users, with "the key's scopes taking the place of a
  role".

Several details are left open: the header, what a key acts *as*, what happens when its creator
changes role or leaves, which permissions a key may hold, and how a key is found when RLS hides
every key from a request that has no tenant yet.

## Decision

### Format and storage
- `tb_live_` + 12-character prefix + `_` + 52-character secret, all lower-case base32. The prefix
  carries 60 random bits and the secret 256.
- Only `SHA-256(full key)` is stored. Plain SHA-256 is enough for a 256-bit random secret: there
  is nothing to brute-force, and the hash must be deterministic to be compared. Comparison is
  constant-time.
- The prefix is stored in clear. It is a lookup handle, it lets an admin match a leaked key to
  its row, and secret scanners can recognise the `tb_live_` scheme.

### Transport
- Keys are sent in their own header: `X-API-Key: tb_live_...`, not `Authorization: Bearer`. The
  two credential types can then never be confused by the bearer-token parser.
- A request with **both** an API key and an `Authorization` header is rejected with 401, because
  it is ambiguous which identity should win.
- Every failure (malformed, unknown prefix, wrong secret, revoked, expired, creator gone) gives
  the same 401.

### Lookup under RLS
- The request has no tenant, so RLS hides every key. A `SECURITY DEFINER` function
  `api_key_org_id(prefix)` returns the org of a usable key, and nothing else. This is the same
  pattern as invitations (ADR-0016).
- The key is then loaded **under RLS in that org** and its hash compared there.

### What a key acts as
- A key acts as **the member who created it, narrowed to its scopes**.
- Its effective permissions are `scopes ∩ permissions of the creator's current role`, resolved
  from the database (with the cache) on every request, exactly like a user's role.
- Consequences:
  - **Demoting the creator** shrinks the key on its next request.
  - **Removing the creator** from the org kills the key: it gets 401 at authentication and 404 in
    the permission check.
  - **Ownership rules** ("own" tasks, which roles may be assigned) apply to the creator. Rows the
    key creates have `created_by` = the creator.
- The audit log records both the creator (`actor_user_id`) and the key (`actor_api_key_id`), so
  the two can be told apart.

### Which permissions a key may hold
- **Only permissions the creator holds** at creation time (`403 api-key-scope-not-held`).
- **Never `apikey:manage`, `org:delete` or `org:transfer-ownership`** (`400
  invalid-api-key-scope`): a key must not mint keys, delete the org or give it away. Those actions
  also need sudo mode, which a key cannot satisfy.

### Where keys are accepted
- Only on **org-scoped endpoints** (`@RequirePermission`), and only in the key's own org. Another
  org gives 404.
- Account-level endpoints carry `@RequireUser`, which refuses keys with 403: `/api/users/me`,
  `/api/orgs` (list and create), sessions, MFA, invitation acceptance and the admin API.
- An ArchUnit rule forbids `@AuthenticationPrincipal` on `@RequirePermission` methods. The caller
  must come from `CurrentActor`, which is correct for users and keys alike. This rule was added
  after it caught a real bug: `ProjectController.create` returned 500 for keys.

### Lifecycle
- **Creating** a key needs `apikey:manage` (OWNER, ADMIN) plus sudo mode. The value is returned
  once and is never shown again.
- **Listing** shows prefix, scopes, creator, status and `last_used_at`. Usage is written at most
  once a minute.
- **Revoking** takes effect on the key's next request.
- The runtime database role can update only `last_used_at` and `revoked_at`; keys are never
  deleted by the application.

## Consequences
- The same `@RequirePermission` code path serves users and keys, so the authorization matrix
  covers both (232 cases).
- A key never outlives its creator's membership. This is deliberate, but an org that wants keys to
  survive staff changes must recreate them under another member. A service-account concept is out
  of scope.
- Keys are not rate-limited per key yet (see "Open risks" in PLAN.md).
