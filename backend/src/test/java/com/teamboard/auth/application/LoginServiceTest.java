package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.teamboard.auth.domain.InvalidCredentialsException;
import com.teamboard.common.web.ClientContext;
import com.teamboard.security.ratelimit.RateLimitExceededException;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimiter;
import com.teamboard.support.PropertyFixtures;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.transaction.support.TransactionOperations;

class LoginServiceTest {

  private static final ClientContext CLIENT = new ClientContext("10.0.0.1", "agent");
  private static final LoginCommand COMMAND =
      new LoginCommand(" Alice@Example.com", "correct horse", CLIENT);

  private final AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
  private final LoginAttemptRecorder attempts = mock(LoginAttemptRecorder.class);
  private final LoginCompletion completion = mock(LoginCompletion.class);
  private final RateLimiter rateLimiter = mock(RateLimiter.class);
  private final LoginService service =
      new LoginService(
          authenticationManager,
          attempts,
          completion,
          rateLimiter,
          new ResponseTimeEqualizer(
              PropertyFixtures.auth(PropertyFixtures.refreshToken(true), Duration.ZERO),
              TransactionOperations.withoutTransaction()));

  @Test
  void shouldHandTheAuthenticatedUserToLoginCompletion() {
    UUID userId = UUID.randomUUID();
    AccountPrincipal principal = () -> userId;
    when(authenticationManager.authenticate(any()))
        .thenReturn(UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));
    LoginOutcome outcome =
        new LoginOutcome.Authenticated(
            new TokenPair(
                UUID.randomUUID(),
                new AccessToken("jwt", Instant.now()),
                new IssuedRefreshToken("r", Instant.now())));
    when(completion.complete(userId, CLIENT)).thenReturn(outcome);

    assertThat(service.login(COMMAND)).isSameAs(outcome);
  }

  @Test
  void shouldRecordFailure_andAnswerGenericallyWhenPasswordIsWrong() {
    when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

    assertThatThrownBy(() -> service.login(COMMAND))
        .isInstanceOf(InvalidCredentialsException.class);

    verify(attempts).recordFailure(COMMAND.email(), CLIENT);
    verifyNoInteractions(completion);
  }

  @Test
  void shouldAnswerIdentically_withoutCountingWhenAccountIsLocked() {
    when(authenticationManager.authenticate(any())).thenThrow(new LockedException("locked"));

    assertThatThrownBy(() -> service.login(COMMAND))
        .isInstanceOf(InvalidCredentialsException.class)
        .hasMessage(new InvalidCredentialsException(null).getMessage());

    verify(attempts, never()).recordFailure(any(String.class), any());
  }

  @Test
  void shouldRateLimitPerNormalisedAccount_beforeCheckingThePassword() {
    doThrow(new RateLimitExceededException(Duration.ofMinutes(1)))
        .when(rateLimiter)
        .enforce(RateLimitPolicy.LOGIN_PER_ACCOUNT, "alice@example.com");

    assertThatThrownBy(() -> service.login(COMMAND)).isInstanceOf(RateLimitExceededException.class);

    verifyNoInteractions(authenticationManager);
  }
}
