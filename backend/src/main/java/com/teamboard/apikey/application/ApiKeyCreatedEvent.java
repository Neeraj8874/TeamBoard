package com.teamboard.apikey.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * An API key was created.
 *
 * @param orgId organization
 * @param keyId the key
 * @param prefix its public handle
 * @param scopes its scope codes
 */
public record ApiKeyCreatedEvent(UUID orgId, UUID keyId, String prefix, List<String> scopes)
    implements SecurityEvent {

  public ApiKeyCreatedEvent {
    scopes = List.copyOf(scopes);
  }

  @Override
  public String action() {
    return "API_KEY_CREATED";
  }

  @Override
  public Optional<UUID> auditOrgId() {
    return Optional.of(orgId);
  }

  @Override
  public Optional<AuditTarget> auditTarget() {
    return Optional.of(AuditTarget.of("api_key", keyId));
  }

  @Override
  public Map<String, String> auditMetadata() {
    return Map.of("prefix", prefix, "scopes", String.join(",", scopes));
  }
}
