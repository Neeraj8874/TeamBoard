package com.teamboard.auth.api;

import com.teamboard.auth.domain.PasswordPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param linkToken from the {@code LinkRequiredResponse}
 * @param password the existing account's password, proving the link is wanted by its owner
 */
public record OAuthLinkRequest(
    @NotBlank @Size(max = TokenLimits.MAX_TOKEN_LENGTH) String linkToken,
    @NotBlank @Size(max = PasswordPolicy.MAX_LENGTH) String password) {

  @Override
  public String toString() {
    return "OAuthLinkRequest[******]";
  }
}
