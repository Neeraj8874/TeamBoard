package com.teamboard.auth.api;

import com.teamboard.auth.application.oauth.OAuthExchangeService;
import com.teamboard.auth.application.oauth.OAuthLinkService;
import com.teamboard.auth.application.oauth.OAuthProviders;
import com.teamboard.common.web.ClientContext;
import com.teamboard.security.authorization.PublicEndpoint;
import com.teamboard.security.config.AuthEndpoints;
import com.teamboard.security.oauth.OAuthCookies;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimited;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * The SPA side of OAuth sign-in. The browser side (redirect to the provider, callback) is the
 * {@code /oauth2/**} filter chain; it ends with a redirect to the SPA carrying a one-time code.
 */
@RestController
public class OAuthController {

  private final OAuthProviders providers;
  private final OAuthExchangeService exchange;
  private final OAuthLinkService linking;
  private final TokenResponses responses;
  private final OAuthCookies cookies;

  public OAuthController(
      OAuthProviders providers,
      OAuthExchangeService exchange,
      OAuthLinkService linking,
      TokenResponses responses,
      OAuthCookies cookies) {
    this.providers = providers;
    this.exchange = exchange;
    this.linking = linking;
    this.responses = responses;
    this.cookies = cookies;
  }

  /** Which sign-in buttons to show; empty when no provider is configured. */
  @GetMapping(AuthEndpoints.OAUTH_PROVIDERS)
  @PublicEndpoint("The sign-in page needs it before anyone is signed in; lists ids only")
  public OAuthProvidersResponse providers() {
    return new OAuthProvidersResponse(providers.enabled());
  }

  /**
   * Exchanges the one-time code for the sign-in outcome. Needs the HttpOnly binding cookie from the
   * callback, the allowed {@code Origin} and the CSRF token (checked by the filter chain).
   */
  @PostMapping(AuthEndpoints.OAUTH_EXCHANGE)
  @PublicEndpoint("The one-time code plus its browser-binding cookie are the credential")
  @RateLimited(RateLimitPolicy.OAUTH_EXCHANGE_PER_IP)
  public ResponseEntity<SignInResponse> exchange(
      @Valid @RequestBody OAuthExchangeRequest request,
      @CookieValue(name = AuthEndpoints.OAUTH_HANDOFF_COOKIE, required = false) String binding,
      ClientContext client) {
    ResponseEntity<SignInResponse> response =
        responses.outcome(exchange.exchange(request.code(), nullToEmpty(binding), client));
    return ResponseEntity.status(response.getStatusCode())
        .headers(headers -> {
          headers.addAll(response.getHeaders());
          headers.add(HttpHeaders.SET_COOKIE, cookies.clearedHandoff());
        })
        .body(response.getBody());
  }

  /** Confirms a pending link with the existing account's password, then signs in. */
  @PostMapping(AuthEndpoints.OAUTH_LINK)
  @PublicEndpoint("The link token plus the account password are the credential")
  @RateLimited(RateLimitPolicy.OAUTH_LINK_PER_IP)
  public ResponseEntity<SignInResponse> link(
      @Valid @RequestBody OAuthLinkRequest request, ClientContext client) {
    return responses.outcome(linking.link(request.linkToken(), request.password(), client));
  }

  private static String nullToEmpty(String value) {
    return value == null ? "" : value;
  }
}
