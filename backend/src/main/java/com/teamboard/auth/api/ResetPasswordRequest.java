package com.teamboard.auth.api;

import com.teamboard.auth.domain.PasswordPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param token the token from the emailed link
 * @param newPassword the new password (policy checked by the service)
 */
public record ResetPasswordRequest(
    @NotBlank @Size(max = TokenLimits.MAX_TOKEN_LENGTH) String token,
    @NotBlank @Size(max = PasswordPolicy.MAX_LENGTH) String newPassword) {

  @Override
  public String toString() {
    return "ResetPasswordRequest[token=******, newPassword=******]";
  }
}
