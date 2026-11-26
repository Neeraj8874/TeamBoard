package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamboard.auth.domain.PasswordPolicy;
import com.teamboard.auth.domain.VerificationToken;
import com.teamboard.auth.domain.VerificationTokenType;
import com.teamboard.auth.domain.WeakPasswordException;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.LockoutPolicy;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

class PasswordResetServiceTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

  private final UserRepository users = mock(UserRepository.class);
  private final VerificationTokens tokens = mock(VerificationTokens.class);
  private final PasswordHasher hasher = mock(PasswordHasher.class);
  private final SessionRevoker revoker = mock(SessionRevoker.class);
  private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
  private final PasswordResetService service =
      new PasswordResetService(
          users,
          tokens,
          new NewPasswords(new PasswordPolicy(12, Set.of()), hasher),
          revoker,
          Clock.fixed(NOW, ZoneOffset.UTC),
          events);
  private final User lockedUser =
      User.register(UUID.randomUUID(), new EmailAddress("a@example.com"), "A", "{argon2}old", NOW)
          .recordFailedLogin(NOW, new LockoutPolicy(1, Duration.ofMinutes(15)));

  @Test
  void shouldSetPassword_verifyEmailUnlockAndEndEverySession() {
    givenValidToken();
    when(hasher.hash("violet-tram-orbit-91")).thenReturn("{argon2}new");

    service.resetPassword("raw", "violet-tram-orbit-91");

    ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
    verify(users).update(saved.capture());
    assertThat(saved.getValue().passwordHash()).contains("{argon2}new");
    assertThat(saved.getValue().isEmailVerified()).isTrue();
    assertThat(saved.getValue().isLockedAt(NOW)).isFalse();
    verify(revoker).revokeAllSessions(lockedUser.id(), SessionRevocationReason.PASSWORD_RESET);
    verify(tokens).invalidateOutstanding(lockedUser.id(), VerificationTokenType.PASSWORD_RESET);
    verify(events).publishEvent(any(PasswordChangedEvent.class));
  }

  @Test
  void shouldChangeNothing_whenNewPasswordIsWeak() {
    givenValidToken();

    assertThatThrownBy(() -> service.resetPassword("raw", "short"))
        .isInstanceOf(WeakPasswordException.class);

    verify(users, never()).update(any());
    verify(revoker, never()).revokeAllSessions(any(), any());
  }

  private void givenValidToken() {
    VerificationToken token =
        VerificationToken.issue(
            UUID.randomUUID(),
            lockedUser.id(),
            VerificationTokenType.PASSWORD_RESET,
            "h",
            NOW,
            NOW.plusSeconds(60));
    when(tokens.consume("raw", VerificationTokenType.PASSWORD_RESET)).thenReturn(token);
    when(users.findByIdForUpdate(lockedUser.id())).thenReturn(Optional.of(lockedUser));
  }
}
