package com.teamboard.admin.application;

import com.teamboard.common.audit.SecurityEvent;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Any API request made with an impersonation token, reads included: the spec requires every action
 * of an impersonator to be audited. The audit entry's actor is the impersonated user and its {@code
 * impersonator_id} the super-admin. Only the method, path and status are kept, never the query
 * string or body.
 *
 * @param orgId the org the request was authorized for, if any
 * @param method HTTP method
 * @param path request path
 * @param status response status, or 0 if the request ended in an exception
 */
public record ImpersonatedRequestEvent(Optional<UUID> orgId, String method, String path, int status)
    implements SecurityEvent {

  @Override
  public String action() {
    return "IMPERSONATED_REQUEST";
  }

  @Override
  public Optional<UUID> auditOrgId() {
    return orgId;
  }

  @Override
  public Map<String, String> auditMetadata() {
    return Map.of("method", method, "path", path, "status", Integer.toString(status));
  }

  /** Recorded whatever the outcome: a denied attempt by an impersonator is just as relevant. */
  @Override
  public boolean auditedOnRollback() {
    return true;
  }
}
