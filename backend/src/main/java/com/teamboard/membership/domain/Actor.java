package com.teamboard.membership.domain;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * The caller of an org-scoped request, as resolved from the database for this request: who, in
 * which org, with which role, and what they may therefore do. Never derived from token claims.
 *
 * <p>An API key acts as the member who created it, narrowed to its scopes: its permissions are the
 * intersection of the key's scopes and what the creator's <em>current</em> role grants. Demoting
 * the creator therefore shrinks every key they made, and ownership rules ("own" tasks, which roles
 * may be assigned) apply to the creator.
 *
 * @param orgId the organization the request targets
 * @param userId the caller, or for an API key the member who created it
 * @param role that user's role in the organization
 * @param permissions what this request may do; never more than {@code role} grants
 */
public record Actor(UUID orgId, UUID userId, Role role, Set<Permission> permissions) {

  public Actor {
    Set<Permission> granted = EnumSet.noneOf(Permission.class);
    granted.addAll(permissions);
    granted.retainAll(RolePermissions.of(role));
    permissions = Set.copyOf(granted);
  }

  /** A signed-in member: everything their role grants. */
  public Actor(UUID orgId, UUID userId, Role role) {
    this(orgId, userId, role, RolePermissions.of(role));
  }

  /** An API key created by {@code creatorId}: its scopes, within the creator's current role. */
  public static Actor forApiKey(
      UUID orgId, UUID creatorId, Role creatorRole, Set<Permission> scopes) {
    return new Actor(orgId, creatorId, creatorRole, scopes);
  }

  public boolean has(Permission permission) {
    return permissions.contains(permission);
  }

  /** Whether the caller is {@code userId}. */
  public boolean is(UUID otherUserId) {
    return userId.equals(otherUserId);
  }
}
