package com.teamboard.auth.application;

import com.teamboard.common.web.ClientContext;
import com.teamboard.user.domain.User;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Checks the password of a known user through the same {@code DaoAuthenticationProvider} as login
 * (Argon2, lock check after the hash). A wrong password counts towards the lockout. A correct one
 * does <em>not</em> clear the count: only a completed sign-in does, which may still need a second
 * factor.
 */
@Component
public class PasswordCheck {

  private final AuthenticationManager authenticationManager;
  private final LoginAttemptRecorder attempts;

  public PasswordCheck(AuthenticationManager authenticationManager, LoginAttemptRecorder attempts) {
    this.authenticationManager = authenticationManager;
    this.attempts = attempts;
  }

  /** Whether {@code password} is {@code user}'s password and the account is not locked. */
  public boolean matches(User user, String password, ClientContext client) {
    String email = user.email().value();
    try {
      authenticationManager.authenticate(
          UsernamePasswordAuthenticationToken.unauthenticated(email, password));
      return true;
    } catch (BadCredentialsException wrongPassword) {
      attempts.recordFailure(email, client);
      return false;
    } catch (AccountStatusException locked) {
      return false;
    }
  }
}
