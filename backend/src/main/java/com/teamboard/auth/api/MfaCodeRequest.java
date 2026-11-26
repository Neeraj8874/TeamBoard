package com.teamboard.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param code a 6-digit TOTP code from the authenticator app
 */
public record MfaCodeRequest(@NotBlank @Size(max = TokenLimits.MAX_CODE_LENGTH) String code) {

  @Override
  public String toString() {
    return "MfaCodeRequest[code=******]";
  }
}
