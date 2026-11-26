package com.teamboard.apikey.application;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * An API key was revoked.
 *
 * @param orgId organization
 * @param keyId the key
 * @param prefix its public handle
 */
public record ApiKeyRevokedEvent(UUID orgId, UUID keyId, String prefix) implements SecurityEvent {

  @Override
  public String action() {
    return "API_KEY_REVOKED";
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
    return Map.of("prefix", prefix);
  }
}
