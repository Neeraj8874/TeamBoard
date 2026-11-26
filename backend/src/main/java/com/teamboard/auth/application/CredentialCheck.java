package com.teamboard.auth.application;

import com.teamboard.auth.application.mfa.SecondFactorCheck;
import com.teamboard.common.web.ClientContext;
import com.teamboard.user.domain.User;
import org.springframework.stereotype.Component;

/**
 * Full re-authentication of a signed-in user: every factor the account has. A password account
 * proves the password; an MFA account also proves a code; an account with neither (OAuth only, no
 * MFA) cannot re-authenticate here and must sign in through its provider again, which starts a
 * freshly authenticated session.
 */
@Component
public class CredentialCheck {

  private final PasswordCheck passwordCheck;
  private final SecondFactorCheck secondFactor;
  private final LoginAttemptRecorder attempts;

  public CredentialCheck(
      PasswordCheck passwordCheck, SecondFactorCheck secondFactor, LoginAttemptRecorder attempts) {
    this.passwordCheck = passwordCheck;
    this.secondFactor = secondFactor;
    this.attempts = attempts;
  }

  /** Whether {@code credentials} prove every factor of {@code user}. */
  public boolean verify(User user, ReauthenticationCredentials credentials, ClientContext client) {
    boolean hasAnyFactor = user.hasPassword() || user.isMfaEnabled();
    if (!hasAnyFactor || user.hasPassword() && !passwordMatches(user, credentials, client)) {
      return false;
    }
    if (user.isMfaEnabled()) {
      // A correct code clears the failure count itself: the re-authentication is complete.
      return credentials
          .code()
          .map(code -> secondFactor.check(user.id(), code, client))
          .orElse(false);
    }
    attempts.recordSuccess(user.id());
    return true;
  }

  private boolean passwordMatches(
      User user, ReauthenticationCredentials credentials, ClientContext client) {
    return credentials
        .password()
        .map(password -> passwordCheck.matches(user, password, client))
        .orElse(false);
  }
}
