package com.teamboard.auth.api;

import com.teamboard.auth.application.AuthProperties;
import com.teamboard.auth.application.LoginOutcome;
import com.teamboard.auth.application.TokenPair;
import com.teamboard.security.config.AuthEndpoints;
import java.time.Clock;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Builds login/refresh responses: the access token in the body, the refresh token in a cookie.
 *
 * <p>Cookie attributes: {@code HttpOnly} (no script access, so XSS cannot steal it), {@code Secure}
 * (forced in prod), {@code SameSite=Strict} (never sent on cross-site requests) and {@code
 * Path=/api/auth/refresh} (sent to the one endpoint that needs it and nowhere else).
 */
@Component
public class TokenResponses {

  private static final String SAME_SITE_STRICT = "Strict";
  private static final long NANOS_PER_SECOND = 1_000_000_000L;

  private final AuthProperties properties;
  private final Clock clock;

  public TokenResponses(AuthProperties properties, Clock clock) {
    this.properties = properties;
    this.clock = clock;
  }

  /** 200 with the access token, setting the refresh cookie. */
  public ResponseEntity<AccessTokenResponse> issued(TokenPair tokens) {
    Duration refreshLifetime = Duration.between(clock.instant(), tokens.refreshToken().expiresAt());
    Duration accessLifetime = Duration.between(clock.instant(), tokens.accessToken().expiresAt());
    return ResponseEntity.ok()
        .header(
            HttpHeaders.SET_COOKIE, refreshCookie(tokens.refreshToken().value(), refreshLifetime))
        .body(
            new AccessTokenResponse(
                tokens.accessToken().value(),
                AccessTokenResponse.BEARER,
                ceilSeconds(accessLifetime)));
  }

  /**
   * The response to any sign-in step: tokens (and the refresh cookie) when signed in, otherwise the
   * challenge for the next step with no cookie at all.
   */
  public ResponseEntity<SignInResponse> outcome(LoginOutcome outcome) {
    return switch (outcome) {
      case LoginOutcome.Authenticated signedIn -> widen(issued(signedIn.tokens()));
      case LoginOutcome.MfaRequired challenge ->
          ResponseEntity.ok(
              new MfaChallengeResponse(
                  challenge.mfaToken(),
                  MfaChallengeResponse.MFA_PENDING,
                  ceilSeconds(challenge.expiresIn())));
      case LoginOutcome.LinkRequired link ->
          ResponseEntity.ok(
              new LinkRequiredResponse(
                  link.linkToken(), link.provider(), ceilSeconds(link.expiresIn())));
    };
  }

  private static ResponseEntity<SignInResponse> widen(ResponseEntity<AccessTokenResponse> issued) {
    return ResponseEntity.status(issued.getStatusCode())
        .headers(issued.getHeaders())
        .body(issued.getBody());
  }

  /** Rounded up, so a client never refreshes earlier than needed because of truncation. */
  static long ceilSeconds(Duration duration) {
    return duration.plusNanos(NANOS_PER_SECOND - 1).toSeconds();
  }

  /** A {@code Set-Cookie} value that deletes the refresh cookie. */
  public String clearedRefreshCookie() {
    return refreshCookie("", Duration.ZERO);
  }

  private String refreshCookie(String value, Duration maxAge) {
    AuthProperties.RefreshToken settings = properties.refreshToken();
    return ResponseCookie.from(settings.cookieName(), value)
        .httpOnly(true)
        .secure(settings.secureCookie())
        .sameSite(SAME_SITE_STRICT)
        .path(AuthEndpoints.REFRESH)
        .maxAge(ceilSeconds(maxAge))
        .build()
        .toString();
  }
}
