package com.teamboard.auth.api;

/**
 * The provider's verified email belongs to an existing account: post this token with that account's
 * password to {@code POST /api/auth/oauth/link}.
 *
 * @param linkToken opaque, single-use
 * @param provider the provider account that would be linked
 * @param expiresIn seconds until it expires
 */
public record LinkRequiredResponse(String linkToken, String provider, long expiresIn)
    implements SignInResponse {

  @Override
  public String toString() {
    return "LinkRequiredResponse[linkToken=******, provider=" + provider + "]";
  }
}
