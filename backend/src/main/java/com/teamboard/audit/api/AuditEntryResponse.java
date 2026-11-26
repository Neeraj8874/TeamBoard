package com.teamboard.audit.api;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * One audit-log entry. Null fields were not applicable (no API key, no impersonation, ...).
 *
 * @param id identifier
 * @param orgId org, or null for a platform entry
 * @param action action code
 * @param actorUserId acting user
 * @param actorApiKeyId acting API key
 * @param impersonatorId impersonating super-admin
 * @param resourceType target type
 * @param resourceId target id
 * @param metadata extra facts
 * @param ip client address
 * @param userAgent client user agent
 * @param createdAt time
 */
public record AuditEntryResponse(
    UUID id,
    @Nullable UUID orgId,
    String action,
    @Nullable UUID actorUserId,
    @Nullable UUID actorApiKeyId,
    @Nullable UUID impersonatorId,
    @Nullable String resourceType,
    @Nullable String resourceId,
    Map<String, String> metadata,
    @Nullable String ip,
    @Nullable String userAgent,
    Instant createdAt) {

  public AuditEntryResponse {
    metadata = Map.copyOf(metadata);
  }
}
