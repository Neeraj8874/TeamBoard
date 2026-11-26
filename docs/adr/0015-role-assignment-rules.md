# ADR-0015: Role-assignment rules for invitations, role changes and transfers

- Status: Accepted
- Date: 2026-11-25

## Context
The spec sets four rules: an org always has exactly one OWNER; nobody changes their own role;
an ADMIN cannot promote anyone to ADMIN or OWNER; ownership transfer needs re-authentication.
It also says ADMIN has "everything except org deletion, ownership transfer, and changing
OWNER/ADMIN roles", and that admins invite "with a role no higher than their own".

Read literally, the invitation rule would let an ADMIN invite a new ADMIN, which is exactly the
promotion the role-change rule forbids. Several other cases are not covered: may an ADMIN remove
another ADMIN, may anyone invite an OWNER, and what does the old owner become after a transfer?

## Decision
One rule set, `RoleAssignmentPolicy`, applied to invitations, role changes and removals alike:

- **Assigning a role** (inviting or changing): OWNER may grant ADMIN, MEMBER or VIEWER; ADMIN
  may grant MEMBER or VIEWER. OWNER is never granted this way: it only changes hands by
  transfer. So an ADMIN cannot invite an ADMIN. This reads "no higher than their own" together
  with "cannot promote anyone to ADMIN", and is the more restrictive reading.
- **Managing a member** (changing their role or removing them): OWNER manages everyone else;
  ADMIN manages only MEMBERs and VIEWERs. The OWNER can be neither changed nor removed.
- **Nobody changes or removes their own membership.** There is no "leave organization" endpoint:
  the spec does not ask for one, and it would interact with the one-OWNER rule.
- **Revoking an invitation** follows the assignment rule: an ADMIN cannot revoke an ADMIN
  invitation sent by the OWNER.
- **Ownership transfer**: only the OWNER, only to another existing member, and only in sudo mode
  (ADR-0017). The new owner becomes OWNER and the old owner becomes ADMIN, in one transaction.
  ADMIN keeps the previous owner able to manage the org without being able to undo the transfer.
- **Rules run on current data.** Each use case locks the caller's and the target's membership
  rows (`SELECT … FOR UPDATE`, in user-id order so two requests cannot deadlock) and re-applies
  the rules to the roles *as they are now*, not to the role cached at the permission check.
  The partial unique index `memberships_one_owner_per_org` stays the final guarantee; a transfer
  demotes before it promotes so the index holds at every statement.
- Each refusal has its own problem type (`cannot-change-own-membership`,
  `owner-requires-transfer`, `role-not-assignable`, `member-not-manageable`, `not-owner`,
  `ownership-transfer-to-self`), all 403. The caller already holds the permission and can list
  the members, so a specific answer reveals nothing.

## Consequences
- An org whose OWNER account disappears cannot be recovered through the API. Account deletion is
  not in scope; a super-admin path would be needed (Phase 5 at the earliest).
- Two concurrent transfers by the same owner: exactly one succeeds, the other gets `403 not-owner`
  (tested).
