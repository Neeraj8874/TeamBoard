package com.teamboard.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param mfaToken the {@code mfa_pending} token from the password step
 * @param code a 6-digit TOTP code or a backup code
 */
public record MfaVerifyRequest(
    @NotBlank @Size(max = TokenLimits.MAX_TOKEN_LENGTH) String mfaToken,
    @NotBlank @Size(max = TokenLimits.MAX_CODE_LENGTH) String code) {

  @Override
  public String toString() {
    return "MfaVerifyRequest[******]";
  }
}
