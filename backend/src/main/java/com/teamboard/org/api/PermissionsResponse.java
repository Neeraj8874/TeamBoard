package com.teamboard.org.api;

import java.util.List;
import java.util.UUID;

/**
 * @param orgId organization id
 * @param role the caller's role
 * @param permissions permission codes, e.g. {@code task:update}
 */
public record PermissionsResponse(UUID orgId, String role, List<String> permissions) {

  public PermissionsResponse {
    permissions = List.copyOf(permissions);
  }
}
