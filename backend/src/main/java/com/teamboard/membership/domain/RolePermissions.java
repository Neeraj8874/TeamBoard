package com.teamboard.membership.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The role → permission matrix: the single source of truth, documented as a table in
 * docs/AUTHORIZATION.md and pinned by {@code RolePermissionsTest}.
 *
 * <ul>
 *   <li>OWNER: everything, including org deletion and ownership transfer.
 *   <li>ADMIN: everything except org deletion and ownership transfer. (Which roles an admin may
 *       assign is a role-management rule, Phase 3, not a permission.)
 *   <li>MEMBER: read everything; create tasks and comments; update and delete only their own.
 *   <li>VIEWER: read only.
 * </ul>
 */
public final class RolePermissions {

  private static final Set<Permission> READ =
      EnumSet.of(
          Permission.ORG_READ,
          Permission.MEMBER_READ,
          Permission.PROJECT_READ,
          Permission.TASK_READ);

  private static final Map<Role, Set<Permission>> MATRIX = buildMatrix();

  private RolePermissions() {}

  /** The permissions {@code role} grants; an unmodifiable set. */
  public static Set<Permission> of(Role role) {
    return MATRIX.get(role);
  }

  /** Whether {@code role} grants {@code permission}. */
  public static boolean grants(Role role, Permission permission) {
    return MATRIX.get(role).contains(permission);
  }

  private static Map<Role, Set<Permission>> buildMatrix() {
    Map<Role, Set<Permission>> matrix = new EnumMap<>(Role.class);
    matrix.put(Role.OWNER, Set.copyOf(EnumSet.allOf(Permission.class)));
    Set<Permission> admin = EnumSet.allOf(Permission.class);
    admin.removeAll(EnumSet.of(Permission.ORG_DELETE, Permission.ORG_TRANSFER_OWNERSHIP));
    matrix.put(Role.ADMIN, Set.copyOf(admin));
    Set<Permission> member = EnumSet.copyOf(READ);
    member.addAll(
        EnumSet.of(
            Permission.TASK_CREATE,
            Permission.TASK_UPDATE_OWN,
            Permission.TASK_DELETE_OWN,
            Permission.COMMENT_CREATE,
            Permission.COMMENT_DELETE_OWN));
    matrix.put(Role.MEMBER, Set.copyOf(member));
    matrix.put(Role.VIEWER, Set.copyOf(READ));
    return Map.copyOf(matrix);
  }
}
