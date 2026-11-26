package com.teamboard.auth.api;

import com.teamboard.auth.application.PasswordResetRequestService;
import com.teamboard.auth.application.PasswordResetService;
import com.teamboard.security.authorization.PublicEndpoint;
import com.teamboard.security.config.AuthEndpoints;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimited;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Forgotten-password flow. */
@RestController
public class PasswordResetController {

  private final PasswordResetRequestService requests;
  private final PasswordResetService resets;

  public PasswordResetController(
      PasswordResetRequestService requests, PasswordResetService resets) {
    this.requests = requests;
    this.resets = resets;
  }

  /** Always 202 (no enumeration). */
  @PostMapping(AuthEndpoints.FORGOT_PASSWORD)
  @ResponseStatus(HttpStatus.ACCEPTED)
  @PublicEndpoint("The user cannot sign in, which is why they are here")
  @RateLimited(RateLimitPolicy.PASSWORD_RESET_PER_IP)
  public void forgotPassword(@Valid @RequestBody EmailRequest request) {
    requests.requestReset(request.email());
  }

  /**
   * Sets the new password; ends every session. 204, or 400 for an invalid token or weak password.
   */
  @PostMapping(AuthEndpoints.RESET_PASSWORD)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PublicEndpoint("The emailed link is the credential")
  @RateLimited(RateLimitPolicy.PASSWORD_RESET_PER_IP)
  public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
    resets.resetPassword(request.token(), request.newPassword());
  }
}
