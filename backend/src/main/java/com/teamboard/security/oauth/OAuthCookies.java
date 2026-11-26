package com.teamboard.security.oauth;

import com.teamboard.auth.application.AuthProperties;
import com.teamboard.security.config.AuthEndpoints;
import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * The two cookies of the OAuth flow, defined in one place.
 *
 * <ul>
 *   <li>{@value #AUTHORIZATION_REQUEST_COOKIE}: binds the pending authorization request (state,
 *       PKCE verifier, nonce) to the browser that started it. {@code SameSite=Lax}, because the
 *       provider's redirect back is a cross-site top-level navigation that a Strict cookie would
 *       not accompany. Scoped to the callback path.
 *   <li>{@link AuthEndpoints#OAUTH_HANDOFF_COOKIE}: binds the one-time handoff code to the same
 *       browser. {@code SameSite=Strict}, scoped to the exchange endpoint.
 * </ul>
 *
 * <p>Both are HttpOnly, Secure (unless explicitly disabled for local HTTP), and hold random values
 * whose hashes key the server-side state.
 */
@Component
public class OAuthCookies {

  public static final String AUTHORIZATION_REQUEST_COOKIE = "tb_oauth_request";
  static final String CALLBACK_PATH = "/login/oauth2/code";

  private final AuthProperties authProperties;

  public OAuthCookies(AuthProperties authProperties) {
    this.authProperties = authProperties;
  }

  /** Set-Cookie value for the authorization-request binding. */
  public String authorizationRequest(String value, Duration maxAge) {
    return build(AUTHORIZATION_REQUEST_COOKIE, value, CALLBACK_PATH, "Lax", maxAge);
  }

  /** Set-Cookie value for the handoff binding. */
  public String handoff(String value, Duration maxAge) {
    return build(
        AuthEndpoints.OAUTH_HANDOFF_COOKIE, value, AuthEndpoints.OAUTH_EXCHANGE, "Strict", maxAge);
  }

  /** Set-Cookie value deleting the handoff binding. */
  public String clearedHandoff() {
    return handoff("", Duration.ZERO);
  }

  private String build(String name, String value, String path, String sameSite, Duration maxAge) {
    return ResponseCookie.from(name, value)
        .httpOnly(true)
        .secure(authProperties.refreshToken().secureCookie())
        .sameSite(sameSite)
        .path(path)
        .maxAge(maxAge)
        .build()
        .toString();
  }
}
