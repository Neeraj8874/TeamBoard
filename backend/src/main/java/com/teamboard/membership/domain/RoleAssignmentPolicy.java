package com.teamboard.membership.domain;

import java.util.Optional;
import java.util.UUID;

/**
 * Who may give which role to whom: the role-management rules of the spec, in one place.
 *
 * <ul>
 *   <li>OWNER is never <em>assigned</em>: there is exactly one, and it changes hands only through
 *       an ownership transfer.
 *   <li>Nobody changes or removes their own membership.
 *   <li>An OWNER manages every other member and may grant ADMIN, MEMBER or VIEWER.
 *   <li>An ADMIN manages only MEMBERs and VIEWERs and may grant only MEMBER or VIEWER: they cannot
 *       promote anyone to ADMIN or OWNER, nor demote or remove another ADMIN.
 *   <li>Invitations follow the same assignment rule (ADR-0015).
 * </ul>
 *
 * <p>These rules sit on top of the permission check: the caller already holds {@code
 * member:invite}, {@code member:update-role} or {@code member:remove}.
 */
public final class RoleAssignmentPolicy {

  private RoleAssignmentPolicy() {}

  /** Whether {@code actorRole} may give someone {@code role} (by invitation or role change). */
  public static boolean mayAssign(Role actorRole, Role role) {
    return switch (role) {
      case OWNER -> false;
      case ADMIN -> actorRole == Role.OWNER;
      case MEMBER, VIEWER -> actorRole == Role.OWNER || actorRole == Role.ADMIN;
    };
  }

  /** Whether {@code actorRole} may change or remove a member who holds {@code targetRole}. */
  public static boolean mayManage(Role actorRole, Role targetRole) {
    return mayAssign(actorRole, targetRole);
  }

  /**
   * Why {@code actor} may not give {@code newRole} to the member {@code target}, if they may not.
   */
  public static Optional<MembershipChangeForbiddenException> checkRoleChange(
      Actor actor, UUID target, Role targetRole, Role newRole) {
    return checkManage(actor, target, targetRole).or(() -> checkAssign(actor.role(), newRole));
  }

  /** Why {@code actor} may not remove the member {@code target}, if they may not. */
  public static Optional<MembershipChangeForbiddenException> checkRemoval(
      Actor actor, UUID target, Role targetRole) {
    return checkManage(actor, target, targetRole);
  }

  /** Why {@code actorRole} may not invite someone as {@code role}, if it may not. */
  public static Optional<MembershipChangeForbiddenException> checkAssign(
      Role actorRole, Role role) {
    if (role == Role.OWNER) {
      return Optional.of(
          new MembershipChangeForbiddenException(
              MembershipChangeForbiddenException.Reason.OWNER_REQUIRES_TRANSFER));
    }
    return mayAssign(actorRole, role)
        ? Optional.empty()
        : Optional.of(
            new MembershipChangeForbiddenException(
                MembershipChangeForbiddenException.Reason.ROLE_NOT_ASSIGNABLE));
  }

  private static Optional<MembershipChangeForbiddenException> checkManage(
      Actor actor, UUID target, Role targetRole) {
    if (actor.is(target)) {
      return Optional.of(
          new MembershipChangeForbiddenException(
              MembershipChangeForbiddenException.Reason.OWN_MEMBERSHIP));
    }
    if (targetRole == Role.OWNER) {
      return Optional.of(
          new MembershipChangeForbiddenException(
              MembershipChangeForbiddenException.Reason.OWNER_REQUIRES_TRANSFER));
    }
    return mayManage(actor.role(), targetRole)
        ? Optional.empty()
        : Optional.of(
            new MembershipChangeForbiddenException(
                MembershipChangeForbiddenException.Reason.MEMBER_NOT_MANAGEABLE));
  }
}
