package com.teamboard.auth.api;

import com.teamboard.security.authorization.PublicEndpoint;
import com.teamboard.security.config.AuthEndpoints;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Hands the SPA a CSRF token for the cookie-authenticated refresh endpoint. */
@RestController
public class CsrfController {

  /**
   * Resolving the {@link CsrfToken} also sets the matching {@code XSRF-TOKEN} cookie. The body is
   * readable only by allowed origins (CORS), which is what makes the double-submit check work for a
   * SPA on another origin.
   */
  @GetMapping(AuthEndpoints.CSRF)
  @PublicEndpoint("A client must obtain a CSRF token before it can refresh its session")
  public CsrfTokenResponse csrfToken(CsrfToken token) {
    return new CsrfTokenResponse(token.getHeaderName(), token.getToken());
  }
}
