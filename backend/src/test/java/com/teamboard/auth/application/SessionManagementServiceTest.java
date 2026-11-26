package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamboard.auth.domain.RefreshToken;
import com.teamboard.auth.domain.SessionNotFoundException;
import com.teamboard.auth.domain.SessionOrigin;
import com.teamboard.support.PropertyFixtures;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class SessionManagementServiceTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

  private final RefreshTokenStore store = mock(RefreshTokenStore.class);
  private final SessionRevoker revoker = mock(SessionRevoker.class);
  private final SessionManagementService service =
      new SessionManagementService(
          store,
          revoker,
          new SessionClock(Clock.fixed(NOW, ZoneOffset.UTC), PropertyFixtures.auth()));
  private final UUID userId = UUID.randomUUID();

  @Test
  void shouldFlagTheCallersOwnSession() {
    RefreshToken mine = token();
    RefreshToken other = token();
    when(store.findActiveByUser(eq(userId), eq(NOW), any()))
        .thenReturn(new PageImpl<>(List.of(mine, other)));

    List<SessionView> sessions =
        service.listSessions(userId, mine.familyId(), PageRequest.of(0, 20)).getContent();

    assertThat(sessions).extracting(SessionView::current).containsExactly(true, false);
    assertThat(sessions.get(0).ipAddress()).isEqualTo("10.0.0.1");
  }

  @Test
  void shouldAnswer404_whenSessionIsNotTheCallers() {
    UUID someoneElsesSession = UUID.randomUUID();
    when(store.isActiveSessionOf(userId, someoneElsesSession, NOW)).thenReturn(false);

    assertThatThrownBy(() -> service.revokeSession(userId, someoneElsesSession))
        .isInstanceOf(SessionNotFoundException.class);

    verify(revoker, never()).revokeSession(any(), any(), any());
  }

  @Test
  void shouldRevokeOwnSession() {
    UUID sessionId = UUID.randomUUID();
    when(store.isActiveSessionOf(userId, sessionId, NOW)).thenReturn(true);

    service.revokeSession(userId, sessionId);

    verify(revoker).revokeSession(userId, sessionId, SessionRevocationReason.REVOKED_BY_USER);
  }

  @Test
  void shouldRevokeCurrentOrAllSessions_onLogout() {
    UUID current = UUID.randomUUID();

    service.logout(userId, current);
    service.logoutEverywhere(userId);

    verify(revoker).revokeSession(userId, current, SessionRevocationReason.LOGOUT);
    verify(revoker).revokeAllSessions(userId, SessionRevocationReason.LOGOUT_ALL);
  }

  private RefreshToken token() {
    return RefreshToken.startSession(
        UUID.randomUUID(),
        userId,
        "h",
        new SessionOrigin("10.0.0.1", "ua"),
        NOW,
        NOW.plusSeconds(3600));
  }
}
