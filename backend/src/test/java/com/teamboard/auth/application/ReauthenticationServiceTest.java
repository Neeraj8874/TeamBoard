package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.teamboard.auth.application.mfa.SecondFactorCheck;
import com.teamboard.auth.domain.ReauthenticationFailedException;
import com.teamboard.common.web.ClientContext;
import com.teamboard.security.ratelimit.RateLimitExceededException;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimiter;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.MfaState;
import com.teamboard.user.domain.User;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

/** Re-authentication with the real {@link CredentialCheck} and {@link PasswordCheck}. */
class ReauthenticationServiceTest {

  private static final ClientContext CLIENT = new ClientContext("10.0.0.1", "agent");
  private static final String EMAIL = "alice@example.com";

  private final AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
  private final LoginAttemptRecorder attempts = mock(LoginAttemptRecorder.class);
  private final SecondFactorCheck secondFactor = mock(SecondFactorCheck.class);
  private final UserRepository users = mock(UserRepository.class);
  private final RecentAuthentication recent = mock(RecentAuthentication.class);
  private final RateLimiter rateLimiter = mock(RateLimiter.class);
  private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
  private final ReauthenticationService service =
      new ReauthenticationService(
          new CredentialCheck(
              new PasswordCheck(authenticationManager, attempts), secondFactor, attempts),
          users,
          recent,
          rateLimiter,
          events);
  private final UUID userId = UUID.randomUUID();
  private final UUID session = UUID.randomUUID();

  @Test
  void shouldPutOnlyThisSessionIntoSudoMode_onTheRightPassword() {
    givenUser(passwordUser());

    service.reauthenticate(userId, session, password("correct horse"), CLIENT);

    verify(authenticationManager)
        .authenticate(UsernamePasswordAuthenticationToken.unauthenticated(EMAIL, "correct horse"));
    verify(attempts).recordSuccess(userId);
    verify(recent).record(session);
    verify(events).publishEvent(new ReauthenticatedEvent(userId, session));
  }

  @Test
  void shouldCountAWrongPasswordTowardsTheLockout() {
    givenUser(passwordUser());
    when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("no"));

    assertThatThrownBy(() -> service.reauthenticate(userId, session, password("wrong"), CLIENT))
        .isInstanceOf(ReauthenticationFailedException.class);
    verify(attempts).recordFailure(EMAIL, CLIENT);
    verify(recent, never()).record(any());
  }

  @Test
  void shouldRefuseALockedAccount_withTheSameAnswer() {
    givenUser(passwordUser());
    when(authenticationManager.authenticate(any())).thenThrow(new LockedException("locked"));

    assertThatThrownBy(() -> service.reauthenticate(userId, session, password("x"), CLIENT))
        .isInstanceOf(ReauthenticationFailedException.class);
    verify(recent, never()).record(any());
  }

  @Test
  void shouldRequireTheSecondFactorToo_whenMfaIsEnabled() {
    givenUser(passwordUser().withMfa(MfaState.enrolling("SECRET").confirmedAt(1)));

    assertThatThrownBy(() -> service.reauthenticate(userId, session, password("pw"), CLIENT))
        .isInstanceOf(ReauthenticationFailedException.class);
    verifyNoInteractions(secondFactor);

    when(secondFactor.check(userId, "123456", CLIENT)).thenReturn(true);
    service.reauthenticate(userId, session, both("pw", "123456"), CLIENT);

    verify(recent).record(session);
    verify(attempts, never()).recordSuccess(any());
  }

  @Test
  void shouldNotAskForACode_whenThePasswordIsAlreadyWrong() {
    givenUser(passwordUser().withMfa(MfaState.enrolling("SECRET").confirmedAt(1)));
    when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("no"));

    assertThatThrownBy(() -> service.reauthenticate(userId, session, both("bad", "1"), CLIENT))
        .isInstanceOf(ReauthenticationFailedException.class);
    verify(secondFactor, never()).check(any(), anyString(), any());
  }

  @Test
  void shouldAcceptOnlyTheCode_forAnOAuthAccountWithMfa() {
    givenUser(oauthOnlyUser().withMfa(MfaState.enrolling("SECRET").confirmedAt(1)));
    when(secondFactor.check(userId, "123456", CLIENT)).thenReturn(true);

    service.reauthenticate(
        userId,
        session,
        new ReauthenticationCredentials(Optional.empty(), Optional.of("123456")),
        CLIENT);

    verifyNoInteractions(authenticationManager);
    verify(recent).record(session);
  }

  @Test
  void shouldRefuse_anAccountWithNeitherPasswordNorMfa() {
    givenUser(oauthOnlyUser());

    assertThatThrownBy(() -> service.reauthenticate(userId, session, both("x", "1"), CLIENT))
        .isInstanceOf(ReauthenticationFailedException.class);
    verifyNoInteractions(authenticationManager, secondFactor);
  }

  @Test
  void shouldRateLimitPerUser_beforeCheckingAnything() {
    doThrow(new RateLimitExceededException(Duration.ofMinutes(1)))
        .when(rateLimiter)
        .enforce(RateLimitPolicy.REAUTHENTICATION_PER_ACCOUNT, userId.toString());

    assertThatThrownBy(() -> service.reauthenticate(userId, session, password("x"), CLIENT))
        .isInstanceOf(RateLimitExceededException.class);
    verifyNoInteractions(authenticationManager, attempts, recent);
  }

  private void givenUser(User user) {
    when(users.findById(userId)).thenReturn(Optional.of(user));
  }

  private User passwordUser() {
    return User.register(userId, new EmailAddress(EMAIL), "Alice", "{x}h", Instant.now());
  }

  private User oauthOnlyUser() {
    return User.registerFromProvider(userId, new EmailAddress(EMAIL), "Alice", Instant.now());
  }

  private static ReauthenticationCredentials password(String password) {
    return new ReauthenticationCredentials(Optional.of(password), Optional.empty());
  }

  private static ReauthenticationCredentials both(String password, String code) {
    return new ReauthenticationCredentials(Optional.of(password), Optional.of(code));
  }
}
