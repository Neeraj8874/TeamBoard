package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamboard.auth.domain.InvalidVerificationTokenException;
import com.teamboard.auth.domain.VerificationToken;
import com.teamboard.auth.domain.VerificationTokenType;
import com.teamboard.common.crypto.SecureTokenGenerator;
import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.common.id.UuidV7Generator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class VerificationTokensTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

  private final VerificationTokenStore store = mock(VerificationTokenStore.class);
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final VerificationTokens tokens =
      new VerificationTokens(store, new SecureTokenGenerator(), new UuidV7Generator(clock), clock);
  private final UUID userId = UUID.randomUUID();

  @Test
  void shouldSupersedeOlderLinks_andStoreOnlyTheHash() {
    String raw = tokens.issue(userId, VerificationTokenType.EMAIL_VERIFY, Duration.ofHours(24));

    InOrder order = inOrder(store);
    order.verify(store).invalidateOutstanding(userId, VerificationTokenType.EMAIL_VERIFY, NOW);
    ArgumentCaptor<VerificationToken> stored = ArgumentCaptor.forClass(VerificationToken.class);
    order.verify(store).add(stored.capture());
    assertThat(stored.getValue().tokenHash()).isEqualTo(TokenHashing.sha256Hex(raw));
    assertThat(stored.getValue().expiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));
  }

  @Test
  void shouldConsumeOnce() {
    VerificationToken token =
        VerificationToken.issue(
            UUID.randomUUID(),
            userId,
            VerificationTokenType.EMAIL_VERIFY,
            "h",
            NOW,
            NOW.plusSeconds(60));
    when(store.findByTokenHashForUpdate(TokenHashing.sha256Hex("raw")))
        .thenReturn(Optional.of(token));

    tokens.consume("raw", VerificationTokenType.EMAIL_VERIFY);

    ArgumentCaptor<VerificationToken> updated = ArgumentCaptor.forClass(VerificationToken.class);
    verify(store).update(updated.capture());
    assertThat(updated.getValue().usedAt()).contains(NOW);
  }

  @Test
  void shouldRejectTokenOfAnotherType_soAVerifyLinkCannotResetAPassword() {
    VerificationToken verifyToken =
        VerificationToken.issue(
            UUID.randomUUID(),
            userId,
            VerificationTokenType.EMAIL_VERIFY,
            "h",
            NOW,
            NOW.plusSeconds(60));
    when(store.findByTokenHashForUpdate(any())).thenReturn(Optional.of(verifyToken));

    assertThatThrownBy(() -> tokens.consume("raw", VerificationTokenType.PASSWORD_RESET))
        .isInstanceOf(InvalidVerificationTokenException.class);

    verify(store, never()).update(any());
  }
}
