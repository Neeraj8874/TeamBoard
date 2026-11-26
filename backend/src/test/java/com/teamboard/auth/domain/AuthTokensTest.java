package com.teamboard.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthTokensTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
  private static final SessionOrigin ORIGIN = new SessionOrigin("10.0.0.1", "test");

  @Test
  void shouldUseFirstTokenIdAsSessionId() {
    UUID id = UUID.randomUUID();

    RefreshToken first = RefreshToken.startSession(id, UUID.randomUUID(), "h", ORIGIN, NOW, NOW);

    assertThat(first.familyId()).isEqualTo(id);
    assertThat(first.sessionStartedAt()).isEqualTo(NOW);
  }

  @Test
  void shouldKeepFamilyAndSessionStart_acrossRotation() {
    RefreshToken first = token();
    UUID successorId = UUID.randomUUID();
    Instant later = NOW.plusSeconds(60);

    RefreshToken successor =
        first.successor(successorId, "h2", new SessionOrigin("10.0.0.2", "other"), later, later);
    RefreshToken rotated = first.rotatedTo(successorId, later);

    assertThat(successor.familyId()).isEqualTo(first.familyId());
    assertThat(successor.sessionStartedAt()).isEqualTo(NOW);
    assertThat(successor.origin().ipAddress()).isEqualTo("10.0.0.2");
    assertThat(rotated.isRevoked()).isTrue();
    assertThat(rotated.wasRotated()).isTrue();
    assertThat(successor.isRevoked()).isFalse();
  }

  @Test
  void shouldBeExpired_atItsExpiryInstant() {
    RefreshToken token = token();

    assertThat(token.isExpiredAt(token.expiresAt().minusMillis(1))).isFalse();
    assertThat(token.isExpiredAt(token.expiresAt())).isTrue();
  }

  @Test
  void shouldBeUsableOnlyOnce_onlyForItsPurposeAndOnlyBeforeExpiry() {
    VerificationToken token =
        VerificationToken.issue(
            UUID.randomUUID(),
            UUID.randomUUID(),
            VerificationTokenType.PASSWORD_RESET,
            "h",
            NOW,
            NOW.plus(Duration.ofMinutes(30)));

    assertThat(token.isUsableFor(VerificationTokenType.PASSWORD_RESET, NOW)).isTrue();
    assertThat(token.isUsableFor(VerificationTokenType.EMAIL_VERIFY, NOW)).isFalse();
    assertThat(
            token.isUsableFor(
                VerificationTokenType.PASSWORD_RESET, NOW.plus(Duration.ofMinutes(30))))
        .isFalse();
    assertThat(token.markUsed(NOW).isUsableFor(VerificationTokenType.PASSWORD_RESET, NOW))
        .isFalse();
  }

  @Test
  void shouldSlideExpiry_untilTheAbsoluteSessionCap() {
    SessionLifetime lifetime = new SessionLifetime(Duration.ofDays(7), Duration.ofDays(30));

    assertThat(lifetime.expiryFor(NOW, NOW)).isEqualTo(NOW.plus(Duration.ofDays(7)));
    assertThat(lifetime.expiryFor(NOW, NOW.plus(Duration.ofDays(25))))
        .isEqualTo(NOW.plus(Duration.ofDays(30)));
  }

  private static RefreshToken token() {
    UUID id = UUID.randomUUID();
    return RefreshToken.startSession(
        id, UUID.randomUUID(), "h", ORIGIN, NOW, NOW.plus(Duration.ofDays(7)));
  }
}
