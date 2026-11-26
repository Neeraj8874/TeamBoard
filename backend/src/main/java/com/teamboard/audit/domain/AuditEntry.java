package com.teamboard.audit.domain;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * One immutable audit-log record. There is no way to change or delete one, in code or in the
 * database (V6).
 *
 * @param id identifier
 * @param orgId the org it belongs to; empty for platform (account-level) entries
 * @param actorUserId who acted (see {@link AuditCaller#userId()})
 * @param actorApiKeyId the API key that acted
 * @param impersonatorId the super-admin impersonating {@code actorUserId}
 * @param action stable action code, e.g. {@code MEMBER_ROLE_CHANGED}
 * @param target the object acted on
 * @param metadata extra non-sensitive facts
 * @param ipAddress client address
 * @param userAgent client user agent
 * @param createdAt when it was recorded
 */
public record AuditEntry(
    UUID id,
    Optional<UUID> orgId,
    Optional<UUID> actorUserId,
    Optional<UUID> actorApiKeyId,
    Optional<UUID> impersonatorId,
    String action,
    Optional<AuditTarget> target,
    Map<String, String> metadata,
    Optional<String> ipAddress,
    Optional<String> userAgent,
    Instant createdAt) {

  public AuditEntry {
    metadata = Map.copyOf(metadata);
  }

  /**
   * The entry for {@code event} raised by {@code caller}. The actor is the authenticated caller;
   * only when there is none (a sign-in, an emailed link) does the event's subject stand in.
   */
  public static AuditEntry of(UUID id, SecurityEvent event, AuditCaller caller, Instant now) {
    Optional<UUID> actor = caller.userId().or(event::auditSubjectUserId);
    return new AuditEntry(
        id,
        event.auditOrgId(),
        actor,
        caller.apiKeyId(),
        caller.impersonatorId(),
        event.action(),
        event.auditTarget(),
        event.auditMetadata(),
        caller.ipAddress(),
        caller.userAgent(),
        now);
  }
}
