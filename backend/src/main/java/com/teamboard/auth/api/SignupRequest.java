package com.teamboard.auth.api;

import com.teamboard.auth.domain.PasswordPolicy;
import com.teamboard.user.domain.EmailAddress;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Only these three fields bind; anything else in the body (a {@code role}, {@code isSuperAdmin},
 * ...) is rejected with 400 because unknown JSON properties fail deserialisation.
 *
 * @param email email address
 * @param password password (policy checked by the service)
 * @param name display name; printable characters only, so it is safe in emails
 */
public record SignupRequest(
    @NotBlank @Email @Size(max = EmailAddress.MAX_LENGTH) String email,
    @NotBlank @Size(max = PasswordPolicy.MAX_LENGTH) String password,
    @NotBlank @Size(max = 100) @Pattern(regexp = "^[^\\p{Cntrl}]+$") String name) {

  @Override
  public String toString() {
    return "SignupRequest[email=******, password=******, name=******]";
  }
}
