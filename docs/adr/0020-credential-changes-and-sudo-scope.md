# ADR-0020: Password and email changes, and what sudo mode covers

- Status: Accepted
- Date: 2026-11-25

## Context
The spec requires sudo mode for:

- changing the email or password;
- disabling MFA;
- deleting an org;
- transferring ownership;
- creating an API key.

The re-authentication must be a "password/MFA check". Changing the email "requires verifying the
new address and sends a notice to the old one". Accounts created through OAuth may have no password
at all.

## Decision

### What re-authentication requires
`POST /api/sessions/current/reauthenticate {password?, code?}` requires **every factor the account
has**:

| Account | Needed |
|---------|--------|
| password, no MFA | password |
| password + MFA | password **and** TOTP or backup code |
| OAuth only, MFA | TOTP or backup code |
| OAuth only, no MFA | not possible here: sign in again through the provider (a fresh sign-in counts) |

- A missing or wrong factor gives `403 reauthentication-failed`, without saying which factor was
  wrong.
- Wrong passwords and codes count towards the lockout.
- `GET /api/users/me` exposes `hasPassword` and `mfaEnabled`, so the SPA knows what to ask for.
- Password *or* code alone would let a stolen access token plus one stolen factor reach
  everything that sudo mode protects. Requiring every factor matches what sign-in requires.

### Where `@RequiresRecentAuth` applies
- **From the spec:**
  - ownership transfer;
  - org deletion;
  - password change;
  - email change;
  - MFA disable;
  - API-key creation (Phase 5).
- **Added here** (same threat: a stolen access token must not change how the account
  authenticates):
  - MFA enrollment and confirmation;
  - regenerating backup codes;
  - unlinking an OAuth account.
- Reading MFA status or linked accounts does not need it.

### Password change: `PUT /api/users/me/password {newPassword}`
- No "current password" field: sudo mode already proved the credentials within 10 minutes. This
  also lets an OAuth-only account set its first password.
- Effects:
  - the usual policy check;
  - every **other** session ends; the current one is kept;
  - outstanding reset links are invalidated;
  - the owner is emailed.

### Email change: `POST /api/users/me/email-change {newEmail}` → `202`
- The account keeps its old address until the user follows a link sent to the **new** address.
  The link is an `EMAIL_CHANGE` verification token carrying the new address, valid 1 hour.
- **The answer is always 202.** If the new address already has an account, its owner gets a
  notice and no link is sent, so the endpoint reveals nothing about which addresses are
  registered. A free address and a taken one go through the same response-time padding.
- `POST /api/auth/email-change/confirm {token}` is public, because the link may be opened in
  another browser. It:
  - switches the address, now verified;
  - invalidates every outstanding emailed link, including reset links sent to the old address,
    which would otherwise let the previous mailbox take the account back;
  - sends a notice to the **old** address, with the new one masked (`j***@example.com`).
- If someone else registered the address meanwhile, the confirmation gives `409 email-in-use`.
  Only the holder of that mailbox's link can see this.

### Organization deletion: `DELETE /api/orgs/{orgId}`
- Requires `ORG_DELETE` (OWNER only) plus sudo mode.
- It is a **hard delete**: foreign keys cascade to memberships, invitations, projects, tasks and
  comments, so nothing of the tenant is left behind to leak. The audit log (Phase 5) records it.
- Every member's cached role is evicted, immediately and again after commit, so no one keeps
  access through the cache.
- RLS is split per command, as for memberships in V4: an org is visible to its members from any
  tenant context, but updated or deleted only inside its own (tested with raw SQL).

## Consequences
- Someone at an unlocked laptop within the 10-minute window can change the password without
  typing the old one. That is sudo mode's documented trade-off, and other sessions end.
- Email-change requests are rate-limited (3 per hour per user): each one emails an address of the
  requester's choosing.
- Deleting an org cannot be undone. The SPA should make the owner type the org name; the server
  does not require it, because sudo mode is the security control.
