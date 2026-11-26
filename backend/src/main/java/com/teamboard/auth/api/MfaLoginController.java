package com.teamboard.auth.api;

import com.teamboard.auth.application.mfa.MfaLoginService;
import com.teamboard.common.web.ClientContext;
import com.teamboard.security.authorization.PublicEndpoint;
import com.teamboard.security.config.AuthEndpoints;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimited;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The second sign-in step for accounts with MFA. */
@RestController
public class MfaLoginController {

  private final MfaLoginService mfaLogin;
  private final TokenResponses responses;

  public MfaLoginController(MfaLoginService mfaLogin, TokenResponses responses) {
    this.mfaLogin = mfaLogin;
    this.responses = responses;
  }

  /**
   * Exchanges the {@code mfa_pending} token and a TOTP or backup code for the session tokens. 401
   * {@code invalid-mfa-challenge} restarts the sign-in; 401 {@code invalid-mfa-code} allows a
   * retry.
   */
  @PostMapping(AuthEndpoints.MFA_VERIFY)
  @PublicEndpoint("The mfa_pending token from the password step is the credential")
  @RateLimited(RateLimitPolicy.MFA_PER_IP)
  public ResponseEntity<AccessTokenResponse> verify(
      @Valid @RequestBody MfaVerifyRequest request, ClientContext client) {
    return responses.issued(mfaLogin.verify(request.mfaToken(), request.code(), client));
  }
}
