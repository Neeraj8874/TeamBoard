package com.teamboard.auth.application;

import com.teamboard.auth.domain.InvalidCredentialsException;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimiter;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

/**
 * Password login. Authentication itself is Spring Security's {@code DaoAuthenticationProvider}
 * (Argon2 via {@code DelegatingPasswordEncoder}); this service adds lockout, rate limiting,
 * enumeration-safe errors and timing, and starts the session.
 *
 * <p>Not transactional: the failure bookkeeping must commit even though the login fails, and the
 * session start is its own unit of work.
 */
@Service
public class LoginService {

  private final AuthenticationManager authenticationManager;
  private final LoginAttemptRecorder attempts;
  private final LoginCompletion completion;
  private final RateLimiter rateLimiter;
  private final ResponseTimeEqualizer equalizer;

  public LoginService(
      AuthenticationManager authenticationManager,
      LoginAttemptRecorder attempts,
      LoginCompletion completion,
      RateLimiter rateLimiter,
      ResponseTimeEqualizer equalizer) {
    this.authenticationManager = authenticationManager;
    this.attempts = attempts;
    this.completion = completion;
    this.rateLimiter = rateLimiter;
    this.equalizer = equalizer;
  }

  /**
   * Verifies the password, then starts a session or, for an MFA account, issues the {@code
   * mfa_pending} token for the second step. The MFA branch is only reachable with the right
   * password, so it reveals nothing to someone guessing.
   *
   * @throws InvalidCredentialsException for an unknown email, a wrong password or a locked account
   *     alike
   */
  public LoginOutcome login(LoginCommand command) {
    rateLimiter.enforce(
        RateLimitPolicy.LOGIN_PER_ACCOUNT, command.email().strip().toLowerCase(Locale.ROOT));
    ResponseTimeEqualizer.Deadline deadline = equalizer.start();
    try {
      return completion.complete(authenticate(command), command.client());
    } finally {
      deadline.await();
    }
  }

  private UUID authenticate(LoginCommand command) {
    try {
      Authentication result =
          authenticationManager.authenticate(
              UsernamePasswordAuthenticationToken.unauthenticated(
                  command.email(), command.password()));
      return ((AccountPrincipal) result.getPrincipal()).userId();
    } catch (BadCredentialsException wrongPasswordOrUnknownUser) {
      attempts.recordFailure(command.email(), command.client());
      throw new InvalidCredentialsException(wrongPasswordOrUnknownUser);
    } catch (AccountStatusException locked) {
      throw new InvalidCredentialsException(locked);
    }
  }
}
