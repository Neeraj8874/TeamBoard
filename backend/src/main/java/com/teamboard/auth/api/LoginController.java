package com.teamboard.auth.api;

import com.teamboard.auth.application.LoginCommand;
import com.teamboard.auth.application.LoginService;
import com.teamboard.auth.application.RefreshTokenService;
import com.teamboard.auth.domain.InvalidRefreshTokenException;
import com.teamboard.common.web.ClientContext;
import com.teamboard.security.authorization.PublicEndpoint;
import com.teamboard.security.config.AuthEndpoints;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimited;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Password login and refresh-token rotation. */
@RestController
public class LoginController {

  private final LoginService loginService;
  private final RefreshTokenService refreshTokenService;
  private final TokenResponses responses;

  public LoginController(
      LoginService loginService,
      RefreshTokenService refreshTokenService,
      TokenResponses responses) {
    this.loginService = loginService;
    this.refreshTokenService = refreshTokenService;
    this.responses = responses;
  }

  /**
   * Returns an access token and sets the refresh cookie, or, for an MFA account, an {@code
   * mfa_pending} token for the second step; 401 with one generic message otherwise.
   */
  @PostMapping(AuthEndpoints.LOGIN)
  @PublicEndpoint("Credentials are the authentication")
  @RateLimited(RateLimitPolicy.LOGIN_PER_IP)
  public ResponseEntity<SignInResponse> login(
      @Valid @RequestBody LoginRequest request, ClientContext client) {
    return responses.outcome(
        loginService.login(new LoginCommand(request.email(), request.password(), client)));
  }

  /**
   * Rotates the refresh token from the cookie. The filter chain has already verified the {@code
   * Origin} and the CSRF token.
   */
  @PostMapping(AuthEndpoints.REFRESH)
  @PublicEndpoint("Authenticated by the refresh-token cookie, not by an access token")
  @RateLimited(RateLimitPolicy.REFRESH_PER_IP)
  public ResponseEntity<AccessTokenResponse> refresh(
      @CookieValue(name = "${teamboard.auth.refresh-token.cookie-name}", required = false)
          String refreshToken,
      ClientContext client) {
    if (refreshToken == null || refreshToken.isBlank()) {
      throw new InvalidRefreshTokenException();
    }
    return responses.issued(refreshTokenService.rotate(refreshToken, client));
  }
}
