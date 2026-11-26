package com.teamboard.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param newEmail the address to move the account to; it receives a confirmation link
 */
public record ChangeEmailRequest(@NotBlank @Size(max = 254) String newEmail) {

  @Override
  public String toString() {
    return "ChangeEmailRequest[newEmail=******]";
  }
}
