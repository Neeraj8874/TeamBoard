package com.teamboard.security.jwt;

import java.time.Duration;

/** Names and constants shared by the access-token issuer and validator. */
public final class AccessTokenClaims {

  /** Session id: the refresh-token family this access token belongs to. */
  public static final String SESSION_ID = "sid";

  /**
   * RFC 8693 actor claim, present only on impersonation tokens: {@code {"sub": <super-admin>,
   * "sid": <their session>}}. The token's own {@code sub} is the impersonated user.
   */
  public static final String ACTOR = "act";

  /**
   * JOSE {@code typ} header of access tokens (RFC 9068). The validator requires it, so other JWTs
   * this application may sign later (e.g. the MFA-pending token) can never pass as access tokens.
   */
  public static final String ACCESS_TOKEN_TYPE = "at+jwt";

  /**
   * Clock skew tolerated on {@code exp}/{@code iat}. Small, because the issuer and the validator
   * are the same deployment.
   */
  public static final Duration ALLOWED_CLOCK_SKEW = Duration.ofSeconds(30);

  /**
   * Upper bound on the lifetime of any token this application signs: {@link JwtProperties} caps
   * access tokens at this, and impersonation tokens are capped lower (30 minutes). The session
   * deny-list keeps entries this long, so a revoked session can never come back to life while one
   * of its tokens is still unexpired.
   */
  public static final long MAX_TOKEN_LIFETIME_MINUTES = 60;

  public static final Duration MAX_TOKEN_LIFETIME = Duration.ofMinutes(MAX_TOKEN_LIFETIME_MINUTES);

  private AccessTokenClaims() {}
}
