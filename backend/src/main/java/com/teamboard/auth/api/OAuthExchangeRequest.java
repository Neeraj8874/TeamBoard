package com.teamboard.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param code the one-time code from the {@code ?code=} of the OAuth callback redirect
 */
public record OAuthExchangeRequest(
    @NotBlank @Size(max = TokenLimits.MAX_TOKEN_LENGTH) String code) {

  @Override
  public String toString() {
    return "OAuthExchangeRequest[code=******]";
  }
}
