package com.teamboard.auth.api;

import com.teamboard.auth.domain.PasswordPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param newPassword the new password; the policy is checked by the service
 */
public record ChangePasswordRequest(
    @NotBlank @Size(max = PasswordPolicy.MAX_LENGTH) String newPassword) {

  @Override
  public String toString() {
    return "ChangePasswordRequest[newPassword=******]";
  }
}
