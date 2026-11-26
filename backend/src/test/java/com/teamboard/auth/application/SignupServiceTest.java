package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.teamboard.auth.domain.PasswordPolicy;
import com.teamboard.auth.domain.VerificationTokenType;
import com.teamboard.auth.domain.WeakPasswordException;
import com.teamboard.common.id.UuidV7Generator;
import com.teamboard.security.ratelimit.RateLimiter;
import com.teamboard.support.PropertyFixtures;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionOperations;

class SignupServiceTest {

  private static final SignupCommand COMMAND =
      new SignupCommand("New@Example.com", "violet-tram-orbit-91", "New User");
  private static final EmailAddress EMAIL = new EmailAddress("new@example.com");

  private final UserRepository users = mock(UserRepository.class);
  private final VerificationTokens tokens = mock(VerificationTokens.class);
  private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
  private final PasswordHasher hasher = mock(PasswordHasher.class);
  private final AccountRegistrar registrar =
      new AccountRegistrar(
          users,
          tokens,
          new UuidV7Generator(Clock.systemUTC()),
          Clock.systemUTC(),
          events,
          PropertyFixtures.auth());
  private final AccountRegistrar registrarMock = mock(AccountRegistrar.class);

  @Test
  void shouldCreateUnverifiedAccount_andRequestVerificationEmailWhenEmailIsNew() {
    when(hasher.hash(COMMAND.password())).thenReturn("{argon2}hash");
    when(users.findByEmail(EMAIL)).thenReturn(Optional.empty());
    when(tokens.issue(any(), eq(VerificationTokenType.EMAIL_VERIFY), any())).thenReturn("raw");

    service(registrar).signUp(COMMAND);

    verify(users).add(any(User.class));
    verify(events).publishEvent(any(EmailVerificationRequestedEvent.class));
  }

  @Test
  void shouldNotifyTheOwner_andCreateNothingWhenEmailIsTaken() {
    when(hasher.hash(COMMAND.password())).thenReturn("{argon2}hash");
    User existing = User.register(UUID.randomUUID(), EMAIL, "Owner", "{argon2}x", Instant.now());
    when(users.findByEmail(EMAIL)).thenReturn(Optional.of(existing));

    service(registrar).signUp(COMMAND);

    verify(events)
        .publishEvent(new ExistingAccountSignupAttemptedEvent("new@example.com", "Owner"));
    verifyNoInteractions(tokens);
  }

  @Test
  void shouldHashThePassword_evenWhenEmailIsTakenSoTimingMatches() {
    when(users.findByEmail(EMAIL))
        .thenReturn(Optional.of(User.register(UUID.randomUUID(), EMAIL, "O", "h", Instant.now())));

    service(registrar).signUp(COMMAND);

    verify(hasher).hash(COMMAND.password());
  }

  @Test
  void shouldRejectWeakPassword_beforeTouchingAccounts() {
    SignupCommand weak = new SignupCommand("new@example.com", "short", "N");

    assertThatThrownBy(() -> service(registrarMock).signUp(weak))
        .isInstanceOf(WeakPasswordException.class);

    verifyNoInteractions(registrarMock, hasher);
  }

  @Test
  void shouldAnswerLikeAnExistingAccount_whenAConcurrentSignupWonTheUniqueIndex() {
    when(hasher.hash(anyString())).thenReturn("{argon2}hash");
    doThrow(new DataIntegrityViolationException("duplicate"))
        .when(registrarMock)
        .register(any(), any(), any());

    assertThatCode(() -> service(registrarMock).signUp(COMMAND)).doesNotThrowAnyException();
  }

  private SignupService service(AccountRegistrar accountRegistrar) {
    return new SignupService(
        accountRegistrar,
        new NewPasswords(new PasswordPolicy(12, Set.of()), hasher),
        mock(RateLimiter.class),
        new ResponseTimeEqualizer(
            PropertyFixtures.auth(), TransactionOperations.withoutTransaction()));
  }
}
