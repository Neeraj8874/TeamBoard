package com.teamboard.auth.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamboard.auth.domain.RefreshToken;
import com.teamboard.auth.domain.SessionOrigin;
import com.teamboard.common.web.ClientContext;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class SessionRevokerTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

  private final RefreshTokenStore store = mock(RefreshTokenStore.class);
  private final RevokedSessions revokedSessions = mock(RevokedSessions.class);
  private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
  private final SessionRevoker revoker =
      new SessionRevoker(store, revokedSessions, events, Clock.fixed(NOW, ZoneOffset.UTC));
  private final UUID userId = UUID.randomUUID();

  @Test
  void shouldRevokeInDatabaseAndDenyListTogether() {
    UUID sessionId = UUID.randomUUID();

    revoker.revokeSession(userId, sessionId, SessionRevocationReason.LOGOUT);

    verify(store).revokeFamily(sessionId, NOW);
    verify(revokedSessions).revoke(List.of(sessionId));
  }

  @Test
  void shouldDenyListEveryRevokedSession_whenRevokingAll() {
    List<UUID> sessions = List.of(UUID.randomUUID(), UUID.randomUUID());
    when(store.revokeAllOfUser(userId, NOW)).thenReturn(sessions);

    revoker.revokeAllSessions(userId, SessionRevocationReason.PASSWORD_RESET);

    verify(revokedSessions).revoke(sessions);
    verify(events)
        .publishEvent(
            new SessionsRevokedEvent(userId, sessions, SessionRevocationReason.PASSWORD_RESET));
  }

  @Test
  void shouldPublishSecurityTokenReuse_whenFamilyIsCompromised() {
    RefreshToken reused =
        RefreshToken.startSession(
            UUID.randomUUID(),
            userId,
            "h",
            new SessionOrigin("ip", "ua"),
            NOW,
            NOW.plusSeconds(60));
    ClientContext attacker = new ClientContext("203.0.113.66", "evil");

    revoker.revokeCompromisedSession(reused, attacker);

    verify(store).revokeFamily(reused.familyId(), NOW);
    verify(events)
        .publishEvent(
            new RefreshTokenReuseDetectedEvent(userId, reused.familyId(), "203.0.113.66", "evil"));
    verify(events).publishEvent(any(SessionsRevokedEvent.class));
  }
}
