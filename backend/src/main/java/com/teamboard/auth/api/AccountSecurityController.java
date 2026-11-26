package com.teamboard.auth.api;

import com.teamboard.auth.application.account.EmailChangeConfirmationService;
import com.teamboard.auth.application.account.EmailChangeService;
import com.teamboard.auth.application.account.PasswordChangeService;
import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authorization.NotWhileImpersonating;
import com.teamboard.security.authorization.PublicEndpoint;
import com.teamboard.security.authorization.RequireUser;
import com.teamboard.security.authorization.RequiresRecentAuth;
import com.teamboard.security.config.AuthEndpoints;
import com.teamboard.security.ratelimit.RateLimitPolicy;
import com.teamboard.security.ratelimit.RateLimited;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Changing the caller's own password and email address. */
@RestController
@NotWhileImpersonating
public class AccountSecurityController {

  private final PasswordChangeService passwordChange;
  private final EmailChangeService emailChange;
  private final EmailChangeConfirmationService emailChangeConfirmation;

  public AccountSecurityController(
      PasswordChangeService passwordChange,
      EmailChangeService emailChange,
      EmailChangeConfirmationService emailChangeConfirmation) {
    this.passwordChange = passwordChange;
    this.emailChange = emailChange;
    this.emailChangeConfirmation = emailChangeConfirmation;
  }

  /** Sets a new password; the caller's other sessions end. */
  @PutMapping("/api/users/me/password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @RequireUser
  @RequiresRecentAuth
  public void changePassword(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody ChangePasswordRequest request) {
    passwordChange.changePassword(user.userId(), user.sessionId(), request.newPassword());
  }

  /**
   * Sends a confirmation link to the new address. Always 202, whether or not the address is free.
   */
  @PostMapping("/api/users/me/email-change")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @RequireUser
  @RequiresRecentAuth
  public void requestEmailChange(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody ChangeEmailRequest request) {
    emailChange.requestChange(user.userId(), request.newEmail());
  }

  /** Completes the change from the emailed link; the old address gets a notice. */
  @PostMapping(AuthEndpoints.EMAIL_CHANGE_CONFIRM)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PublicEndpoint("The link sent to the new address is the credential; any browser may open it")
  @RateLimited(RateLimitPolicy.EMAIL_VERIFICATION_PER_IP)
  public void confirmEmailChange(@Valid @RequestBody VerifyEmailRequest request) {
    emailChangeConfirmation.confirm(request.token());
  }
}
