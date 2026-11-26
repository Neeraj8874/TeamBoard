package com.teamboard.audit.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.common.audit.AuditTarget;
import com.teamboard.common.audit.SecurityEvent;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuditEntryTest {

  private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
  private final UUID subject = UUID.randomUUID();
  private final UUID orgId = UUID.randomUUID();

  private final SecurityEvent event =
      new SecurityEvent() {
        @Override
        public String action() {
          return "THING_DONE";
        }

        @Override
        public Optional<UUID> auditOrgId() {
          return Optional.of(orgId);
        }

        @Override
        public Optional<UUID> auditSubjectUserId() {
          return Optional.of(subject);
        }

        @Override
        public Optional<AuditTarget> auditTarget() {
          return Optional.of(new AuditTarget("task", "t-1"));
        }

        @Override
        public Map<String, String> auditMetadata() {
          return Map.of("k", "v");
        }
      };

  @Test
  void shouldTakeTheActorFromTheAuthenticatedCaller() {
    UUID caller = UUID.randomUUID();
    UUID key = UUID.randomUUID();
    UUID impersonator = UUID.randomUUID();

    AuditEntry entry =
        AuditEntry.of(
            UUID.randomUUID(),
            event,
            new AuditCaller(
                Optional.of(caller),
                Optional.of(key),
                Optional.of(impersonator),
                Optional.of("10.0.0.1"),
                Optional.of("curl")),
            NOW);

    assertThat(entry.actorUserId()).contains(caller);
    assertThat(entry.actorApiKeyId()).contains(key);
    assertThat(entry.impersonatorId()).contains(impersonator);
    assertThat(entry.orgId()).contains(orgId);
    assertThat(entry.target()).contains(new AuditTarget("task", "t-1"));
    assertThat(entry.metadata()).containsEntry("k", "v");
    assertThat(entry.ipAddress()).contains("10.0.0.1");
    assertThat(entry.createdAt()).isEqualTo(NOW);
  }

  @Test
  void shouldFallBackToTheEventSubject_whenNobodyIsSignedIn() {
    AuditEntry entry =
        AuditEntry.of(
            UUID.randomUUID(),
            event,
            new AuditCaller(
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty()),
            NOW);

    assertThat(entry.actorUserId()).contains(subject);
    assertThat(entry.actorApiKeyId()).isEmpty();
    assertThat(entry.ipAddress()).isEmpty();
  }

  @Test
  void shouldRecordOnlyOnCommit_unlessTheEventIsASecurityFailure() {
    assertThat(event.auditedOnRollback()).isFalse();
  }
}
