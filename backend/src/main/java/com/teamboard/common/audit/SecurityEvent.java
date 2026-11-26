package com.teamboard.common.audit;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A security-relevant fact, published with Spring's {@code ApplicationEventPublisher} by the
 * feature where it happened. It is written to the {@code teamboard.security} log and persisted in
 * the audit log. Every implementation's {@code toString()} and {@link #auditMetadata()} are safe to
 * log and to show to org admins: no tokens, passwords, codes, emails or names.
 *
 * <p>Who performed the action is <em>not</em> part of the event when the request has an
 * authenticated caller: the audit log takes it from the security context (user, API key and
 * impersonator alike), so a publisher cannot forget or forge it. {@link #auditSubjectUserId()}
 * covers the requests that have no authenticated caller yet, such as a login.
 */
public interface SecurityEvent {

  /** Stable audit action code, e.g. {@code SECURITY_TOKEN_REUSE}. */
  String action();

  /** The org the event belongs to; empty for account-level (platform) events. */
  default Optional<UUID> auditOrgId() {
    return Optional.empty();
  }

  /**
   * The account the event is about, recorded as the actor when the request has no authenticated
   * caller (sign-in, password reset, a link opened from an email).
   */
  default Optional<UUID> auditSubjectUserId() {
    return Optional.empty();
  }

  /** The object acted on, if any. */
  default Optional<AuditTarget> auditTarget() {
    return Optional.empty();
  }

  /** Extra, non-sensitive facts (old and new role, scopes, a revocation reason). */
  default Map<String, String> auditMetadata() {
    return Map.of();
  }

  /**
   * Whether the event must be recorded even if the transaction that published it rolls back. True
   * for security failures (a failed login usually ends in an exception): an attack must leave a
   * trace precisely when the attempt fails.
   */
  default boolean auditedOnRollback() {
    return false;
  }
}
