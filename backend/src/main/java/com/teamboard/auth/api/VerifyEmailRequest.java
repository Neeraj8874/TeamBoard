package com.teamboard.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param token the token from the emailed link
 */
public record VerifyEmailRequest(@NotBlank @Size(max = TokenLimits.MAX_TOKEN_LENGTH) String token) {

  @Override
  public String toString() {
    return "VerifyEmailRequest[token=******]";
  }
}
