package com.teamboard.auth.api;

import com.teamboard.auth.application.EmailVerificationService;
import com.teamboard.auth.application.VerificationEmailResendService;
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

/** Email address verification. */
@RestController
public class EmailVerificationController {

  private final EmailVerificationService verification;
  private final VerificationEmailResendService resend;

  public EmailVerificationController(
      EmailVerificationService verification, VerificationEmailResendService resend) {
    this.verification = verification;
    this.resend = resend;
  }

  /** Consumes the emailed token. 204 on success, 400 for any invalid token. */
  @PostMapping(AuthEndpoints.VERIFY_EMAIL)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PublicEndpoint("The emailed link is the credential; the user may not be signed in")
  @RateLimited(RateLimitPolicy.EMAIL_VERIFICATION_PER_IP)
  public void verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
    verification.verify(request.token());
  }

  /** Always 202 (no enumeration). */
  @PostMapping(AuthEndpoints.RESEND_VERIFICATION)
  @ResponseStatus(HttpStatus.ACCEPTED)
  @PublicEndpoint("A user who lost the link may not be able to sign in yet")
  @RateLimited(RateLimitPolicy.EMAIL_VERIFICATION_PER_IP)
  public void resendVerification(@Valid @RequestBody EmailRequest request) {
    resend.resend(request.email());
  }
}
