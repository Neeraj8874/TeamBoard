package com.teamboard.auth.api;

import com.teamboard.auth.domain.PasswordPolicy;
import jakarta.validation.constraints.Size;

/**
 * Every factor the account has: the password if it has one, a TOTP or backup code if it has MFA.
 * {@code GET /api/users/me} tells the SPA which to ask for ({@code hasPassword}, {@code
 * mfaEnabled}).
 *
 * @param password the current password; capped so oversized inputs never reach Argon2
 * @param code a TOTP or backup code
 */
public record ReauthenticateRequest(
    @Size(max = PasswordPolicy.MAX_LENGTH) String password,
    @Size(max = TokenLimits.MAX_CODE_LENGTH) String code) {

  @Override
  public String toString() {
    return "ReauthenticateRequest[******]";
  }
}
