package com.teamboard.membership.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * The central permission catalogue. Every org-scoped endpoint names the permission it needs
 * ({@code @RequirePermission}); roles map to permissions in exactly one place, {@link
 * RolePermissions}. A new capability is a new constant here plus a matrix entry.
 */
public enum Permission {
  ORG_READ("org:read"),
  ORG_UPDATE("org:update"),
  ORG_DELETE("org:delete"),
  ORG_TRANSFER_OWNERSHIP("org:transfer-ownership"),
  MEMBER_READ("member:read"),
  MEMBER_INVITE("member:invite"),
  MEMBER_UPDATE_ROLE("member:update-role"),
  MEMBER_REMOVE("member:remove"),
  PROJECT_CREATE("project:create"),
  PROJECT_READ("project:read"),
  PROJECT_UPDATE("project:update"),
  PROJECT_DELETE("project:delete"),
  TASK_CREATE("task:create"),
  TASK_READ("task:read"),
  TASK_UPDATE("task:update"),
  TASK_UPDATE_OWN("task:update-own"),
  TASK_DELETE("task:delete"),
  TASK_DELETE_OWN("task:delete-own"),
  COMMENT_CREATE("comment:create"),
  COMMENT_DELETE_OWN("comment:delete-own"),
  COMMENT_DELETE_ANY("comment:delete-any"),
  APIKEY_MANAGE("apikey:manage"),
  AUDIT_READ("audit:read");

  private final String code;

  Permission(String code) {
    this.code = code;
  }

  /** Stable external name, e.g. {@code task:update}; used by the API and the SPA. */
  public String code() {
    return code;
  }

  /** The permission with this code, if any. */
  public static Optional<Permission> fromCode(String code) {
    return Arrays.stream(values()).filter(p -> p.code.equals(code)).findFirst();
  }
}
