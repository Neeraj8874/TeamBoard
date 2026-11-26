package com.teamboard.auth.api;

import com.teamboard.auth.application.mfa.MfaEnrollment;
import com.teamboard.auth.application.mfa.MfaManagementService;
import com.teamboard.auth.application.mfa.MfaStatus;
import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authorization.NotWhileImpersonating;
import com.teamboard.security.authorization.RequireUser;
import com.teamboard.security.authorization.RequiresRecentAuth;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The caller's own second factor. Everything that changes it requires sudo mode: with a stolen
 * access token alone, an attacker could otherwise enroll their own authenticator (locking the owner
 * out) or read fresh backup codes.
 */
@RestController
@NotWhileImpersonating
@RequestMapping("/api/users/me/mfa")
public class MfaSettingsController {

  private final MfaManagementService mfa;

  public MfaSettingsController(MfaManagementService mfa) {
    this.mfa = mfa;
  }

  @GetMapping
  @RequireUser
  public MfaStatusResponse status(@AuthenticationPrincipal AuthenticatedUser user) {
    MfaStatus status = mfa.status(user.userId());
    return new MfaStatusResponse(status.enabled(), status.backupCodesRemaining());
  }

  /** Starts (or restarts) an enrollment: a new secret, not yet required at sign-in. */
  @PostMapping("/enrollment")
  @RequireUser
  @RequiresRecentAuth
  public MfaEnrollmentResponse startEnrollment(@AuthenticationPrincipal AuthenticatedUser user) {
    MfaEnrollment enrollment = mfa.startEnrollment(user.userId());
    return new MfaEnrollmentResponse(enrollment.secret(), enrollment.otpauthUri());
  }

  /** Enables MFA with a code from the new authenticator; returns the backup codes once. */
  @PostMapping("/enrollment/confirm")
  @RequireUser
  @RequiresRecentAuth
  public BackupCodesResponse confirmEnrollment(
      @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody MfaCodeRequest request) {
    return new BackupCodesResponse(
        mfa.confirmEnrollment(user.userId(), user.sessionId(), request.code()));
  }

  /** Replaces the backup codes; returns the new ones once. */
  @PostMapping("/backup-codes")
  @RequireUser
  @RequiresRecentAuth
  public BackupCodesResponse regenerateBackupCodes(
      @AuthenticationPrincipal AuthenticatedUser user) {
    return new BackupCodesResponse(mfa.regenerateBackupCodes(user.userId()));
  }

  /** Disables MFA (the spec: only after re-authentication). */
  @DeleteMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @RequireUser
  @RequiresRecentAuth
  public void disable(@AuthenticationPrincipal AuthenticatedUser user) {
    mfa.disable(user.userId());
  }
}
