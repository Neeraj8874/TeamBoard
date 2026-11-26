package com.teamboard.auth.application.mfa;

import com.teamboard.auth.application.SessionRevocationReason;
import com.teamboard.auth.application.SessionRevoker;
import com.teamboard.auth.domain.mfa.InvalidMfaCodeException;
import com.teamboard.auth.domain.mfa.MfaAlreadyEnabledException;
import com.teamboard.auth.domain.mfa.MfaEnrollmentNotStartedException;
import com.teamboard.auth.domain.mfa.MfaNotEnabledException;
import com.teamboard.auth.domain.mfa.Totp;
import com.teamboard.auth.domain.mfa.TotpSecret;
import com.teamboard.user.application.UserNotFoundException;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.MfaState;
import com.teamboard.user.domain.User;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A user's own second factor: enroll (start, then confirm with a code), regenerate backup codes,
 * disable. Every operation requires sudo mode at the endpoint ({@code @RequiresRecentAuth}).
 */
@Service
public class MfaManagementService {

  private final UserRepository users;
  private final BackupCodeIssuer backupCodes;
  private final SessionRevoker sessions;
  private final MfaProperties properties;
  private final ApplicationEventPublisher events;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  public MfaManagementService(
      UserRepository users,
      BackupCodeIssuer backupCodes,
      SessionRevoker sessions,
      MfaProperties properties,
      ApplicationEventPublisher events,
      Clock clock) {
    this.users = users;
    this.backupCodes = backupCodes;
    this.sessions = sessions;
    this.properties = properties;
    this.events = events;
    this.clock = clock;
  }

  /** Whether MFA is on, and how many backup codes are left. */
  @Transactional(readOnly = true)
  public MfaStatus status(UUID userId) {
    User user = users.findById(userId).orElseThrow(UserNotFoundException::new);
    return new MfaStatus(
        user.isMfaEnabled(), user.isMfaEnabled() ? backupCodes.remaining(userId) : 0);
  }

  /**
   * Generates a new secret, not yet required at sign-in. Starting again replaces an unconfirmed
   * secret, so an abandoned QR code never becomes valid.
   */
  @Transactional
  public MfaEnrollment startEnrollment(UUID userId) {
    User user = lockedUser(userId);
    if (user.isMfaEnabled()) {
      throw new MfaAlreadyEnabledException();
    }
    String secret = TotpSecret.generate(random);
    users.update(user.withMfa(MfaState.enrolling(secret)));
    return new MfaEnrollment(
        secret, TotpSecret.otpauthUri(properties.issuer(), user.email().value(), secret));
  }

  /**
   * Enables MFA once the user proves their app produces valid codes, and returns the backup codes.
   * Every other session ends: they were established without the second factor.
   */
  @Transactional
  public List<String> confirmEnrollment(UUID userId, UUID currentSessionId, String code) {
    User user = lockedUser(userId);
    if (user.isMfaEnabled()) {
      throw new MfaAlreadyEnabledException();
    }
    if (!user.mfa().isEnrolling()) {
      throw new MfaEnrollmentNotStartedException();
    }
    OptionalLong step =
        Totp.verify(user.mfa().secret().orElseThrow(), code, clock.instant(), OptionalLong.empty());
    if (step.isEmpty()) {
      throw InvalidMfaCodeException.atEnrollment();
    }
    users.update(user.withMfa(user.mfa().confirmedAt(step.getAsLong())));
    List<String> codes = backupCodes.issue(userId);
    sessions.revokeOtherSessions(userId, currentSessionId, SessionRevocationReason.MFA_ENABLED);
    events.publishEvent(new MfaEnabledEvent(userId));
    return codes;
  }

  /** Replaces the backup codes; the old ones stop working at once. */
  @Transactional
  public List<String> regenerateBackupCodes(UUID userId) {
    if (!lockedUser(userId).isMfaEnabled()) {
      throw new MfaNotEnabledException();
    }
    List<String> codes = backupCodes.issue(userId);
    events.publishEvent(new BackupCodesRegeneratedEvent(userId));
    return codes;
  }

  /** Removes the second factor and its backup codes, and notifies the owner by email. */
  @Transactional
  public void disable(UUID userId) {
    User user = lockedUser(userId);
    if (!user.isMfaEnabled()) {
      throw new MfaNotEnabledException();
    }
    users.update(user.withMfa(MfaState.NONE));
    backupCodes.revokeAll(userId);
    events.publishEvent(new MfaDisabledEvent(userId, user.email().value(), user.name()));
  }

  private User lockedUser(UUID userId) {
    return users.findByIdForUpdate(userId).orElseThrow(UserNotFoundException::new);
  }
}
