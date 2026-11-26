package com.teamboard.auth.api;

/**
 * Login and refresh response body. The refresh token is <em>not</em> here: it travels only in an
 * HttpOnly cookie, out of reach of JavaScript.
 *
 * @param accessToken the JWT for {@code Authorization: Bearer}
 * @param tokenType always {@code Bearer}
 * @param expiresIn seconds until the access token expires
 */
public record AccessTokenResponse(String accessToken, String tokenType, long expiresIn)
    implements SignInResponse {

  static final String BEARER = "Bearer";

  @Override
  public String toString() {
    return "AccessTokenResponse[accessToken=******, expiresIn=" + expiresIn + "]";
  }
}
