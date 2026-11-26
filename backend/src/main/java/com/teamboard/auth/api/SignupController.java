package com.teamboard.auth.api;

import com.teamboard.auth.application.SignupCommand;
import com.teamboard.auth.application.SignupService;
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

/** Self-service account registration. */
@RestController
public class SignupController {

  private final SignupService signupService;

  public SignupController(SignupService signupService) {
    this.signupService = signupService;
  }

  /** Always 202, whether or not the email is already registered (no enumeration). */
  @PostMapping(AuthEndpoints.SIGNUP)
  @ResponseStatus(HttpStatus.ACCEPTED)
  @PublicEndpoint("Anyone may create an account")
  @RateLimited(RateLimitPolicy.SIGNUP_PER_IP)
  public void signUp(@Valid @RequestBody SignupRequest request) {
    signupService.signUp(new SignupCommand(request.email(), request.password(), request.name()));
  }
}
