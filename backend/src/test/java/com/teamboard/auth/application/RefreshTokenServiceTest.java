package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamboard.auth.domain.InvalidRefreshTokenException;
import com.teamboard.auth.domain.RefreshToken;
import com.teamboard.auth.domain.SessionOrigin;
import com.teamboard.common.crypto.SecureTokenGenerator;
import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.common.id.UuidV7Generator;
import com.teamboard.common.web.ClientContext;
import com.teamboard.support.PropertyFixtures;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RefreshTokenServiceTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
  private static final ClientContext CLIENT = new ClientContext("10.0.0.1", "agent");
  private static final String RAW = "presented-token";

  private final RefreshTokenStore store = mock(RefreshTokenStore.class);
  private final AccessTokenIssuer issuer = mock(AccessTokenIssuer.class);
  private final SessionRevoker revoker = mock(SessionRevoker.class);
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final RefreshTokenService service =
      new RefreshTokenService(
          store,
          issuer,
          new SecureTokenGenerator(),
          new UuidV7Generator(clock),
          revoker,
          new SessionClock(clock, PropertyFixtures.auth()));

  @Test
  void shouldStartNewFamily_andReturnOnlyTheRawValueOnce() {
    when(issuer.issue(any(), any())).thenReturn(new AccessToken("jwt", NOW.plusSeconds(900)));
    UUID userId = UUID.randomUUID();

    TokenPair pair = service.startSession(userId, CLIENT);

    ArgumentCaptor<RefreshToken> stored = ArgumentCaptor.forClass(RefreshToken.class);
    verify(store).add(stored.capture());
    assertThat(stored.getValue().tokenHash())
        .isEqualTo(TokenHashing.sha256Hex(pair.refreshToken().value()));
    assertThat(stored.getValue().familyId()).isEqualTo(pair.sessionId());
    assertThat(pair.refreshToken().expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
    verify(issuer).issue(userId, pair.sessionId());
  }

  @Test
  void shouldRotate_revokingThePresentedTokenAndLinkingItsSuccessor() {
    RefreshToken presented = activeToken(NOW.minus(Duration.ofDays(1)));
    when(store.findByTokenHashForUpdate(TokenHashing.sha256Hex(RAW)))
        .thenReturn(Optional.of(presented));
    when(issuer.issue(any(), any())).thenReturn(new AccessToken("jwt", NOW.plusSeconds(900)));

    TokenPair pair = service.rotate(RAW, CLIENT);

    ArgumentCaptor<RefreshToken> successor = ArgumentCaptor.forClass(RefreshToken.class);
    ArgumentCaptor<RefreshToken> revoked = ArgumentCaptor.forClass(RefreshToken.class);
    verify(store).add(successor.capture());
    verify(store).update(revoked.capture());
    assertThat(revoked.getValue().replacedBy()).contains(successor.getValue().id());
    assertThat(successor.getValue().familyId()).isEqualTo(presented.familyId());
    assertThat(pair.sessionId()).isEqualTo(presented.familyId());
    assertThat(pair.refreshToken().value()).isNotEqualTo(RAW);
  }

  @Test
  void shouldRevokeTheWholeFamily_whenARotatedTokenIsReused() {
    RefreshToken rotated = activeToken(NOW.minusSeconds(60)).rotatedTo(UUID.randomUUID(), NOW);
    when(store.findByTokenHashForUpdate(any())).thenReturn(Optional.of(rotated));

    assertThatThrownBy(() -> service.rotate(RAW, CLIENT))
        .isInstanceOf(InvalidRefreshTokenException.class);

    verify(revoker).revokeCompromisedSession(rotated, CLIENT);
    verify(store, never()).add(any());
  }

  @Test
  void shouldReject_withoutReuseHandlingWhenTokenWasRevokedByLogout() {
    RefreshToken loggedOut =
        new RefreshToken(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            "h",
            new SessionOrigin("ip", "ua"),
            NOW,
            NOW,
            NOW.plusSeconds(60),
            Optional.of(NOW),
            Optional.empty());
    when(store.findByTokenHashForUpdate(any())).thenReturn(Optional.of(loggedOut));

    assertThatThrownBy(() -> service.rotate(RAW, CLIENT))
        .isInstanceOf(InvalidRefreshTokenException.class);

    verify(revoker, never()).revokeCompromisedSession(any(), any());
  }

  @Test
  void shouldReject_whenExpired() {
    RefreshToken expired =
        RefreshToken.startSession(
            UUID.randomUUID(),
            UUID.randomUUID(),
            "h",
            new SessionOrigin("ip", "ua"),
            NOW.minus(Duration.ofDays(8)),
            NOW);
    when(store.findByTokenHashForUpdate(any())).thenReturn(Optional.of(expired));

    assertThatThrownBy(() -> service.rotate(RAW, CLIENT))
        .isInstanceOf(InvalidRefreshTokenException.class);
  }

  @Test
  void shouldReject_whenUnknown() {
    when(store.findByTokenHashForUpdate(eq(TokenHashing.sha256Hex(RAW))))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.rotate(RAW, CLIENT))
        .isInstanceOf(InvalidRefreshTokenException.class);
  }

  private static RefreshToken activeToken(Instant issuedAt) {
    return RefreshToken.startSession(
        UUID.randomUUID(),
        UUID.randomUUID(),
        "h",
        new SessionOrigin("ip", "ua"),
        issuedAt,
        issuedAt.plus(Duration.ofDays(7)));
  }
}
