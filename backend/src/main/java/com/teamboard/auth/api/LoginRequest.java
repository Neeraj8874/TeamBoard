package com.teamboard.auth.api;

import com.teamboard.auth.domain.PasswordPolicy;
import com.teamboard.user.domain.EmailAddress;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param email email address (not format-validated: a malformed email simply fails to log in, like
 *     an unknown one)
 * @param password password; capped so oversized inputs never reach Argon2
 */
public record LoginRequest(
    @NotBlank @Size(max = EmailAddress.MAX_LENGTH) String email,
    @NotBlank @Size(max = PasswordPolicy.MAX_LENGTH) String password) {

  @Override
  public String toString() {
    return "LoginRequest[email=******, password=******]";
  }
}
