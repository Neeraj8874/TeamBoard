package com.teamboard.org.application;

import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.Permission;
import java.util.List;
import java.util.UUID;

/**
 * The caller's effective permissions in one org: what the SPA uses to show or hide controls.
 *
 * @param orgId organization
 * @param role caller's role
 * @param permissions permission codes, sorted
 */
public record PermissionsView(UUID orgId, String role, List<String> permissions) {

  public static PermissionsView of(Actor actor) {
    return new PermissionsView(
        actor.orgId(),
        actor.role().name(),
        actor.permissions().stream().map(Permission::code).sorted().toList());
  }
}
