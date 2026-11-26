package com.teamboard.auth.api;

import com.teamboard.user.domain.EmailAddress;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of "resend verification email" and "forgot password".
 *
 * @param email email address
 */
public record EmailRequest(@NotBlank @Email @Size(max = EmailAddress.MAX_LENGTH) String email) {

  @Override
  public String toString() {
    return "EmailRequest[email=******]";
  }
}
