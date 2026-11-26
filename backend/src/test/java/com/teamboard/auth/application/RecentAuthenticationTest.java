package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;

class RecentAuthenticationTest {

  private static final Instant NOW = Instant.parse("2026-11-25T12:00:00Z");
  private static final Duration WINDOW = Duration.ofMinutes(10);

  private final RecentAuthentications store = mock(RecentAuthentications.class);
  private final RecentAuthentication recent =
      new RecentAuthentication(
          store, new RecentAuthenticationProperties(WINDOW), Clock.fixed(NOW, ZoneOffset.UTC));
  private final UUID session = UUID.randomUUID();

  @Test
  void shouldAcceptAnAuthenticationUpToExactlyTheWindow() {
    when(store.lastAuthenticatedAt(session)).thenReturn(Optional.of(NOW.minus(WINDOW)));

    assertThat(recent.isRecent(session)).isTrue();
  }

  @Test
  void shouldRejectAnOlderOrUnknownAuthentication() {
    when(store.lastAuthenticatedAt(session))
        .thenReturn(Optional.of(NOW.minus(WINDOW).minusMillis(1)));
    assertThat(recent.isRecent(session)).isFalse();

    when(store.lastAuthenticatedAt(session)).thenReturn(Optional.empty());
    assertThat(recent.isRecent(session)).isFalse();
  }

  @Test
  void shouldFailClosed_whenTheStoreIsUnavailable() {
    when(store.lastAuthenticatedAt(session)).thenThrow(new QueryTimeoutException("redis down"));

    assertThat(recent.isRecent(session)).isFalse();
  }

  @Test
  void shouldTreatAPasswordLoginAsAFreshAuthenticationOfTheNewSession() {
    recent.onLogin(new LoginSucceededEvent(UUID.randomUUID(), session, "10.0.0.1"));

    verify(store).record(session, NOW, WINDOW);
  }
}
