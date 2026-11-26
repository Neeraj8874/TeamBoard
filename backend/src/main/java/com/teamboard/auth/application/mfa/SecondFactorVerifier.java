package com.teamboard.auth.application.mfa;

import com.teamboard.auth.domain.mfa.BackupCode;
import com.teamboard.auth.domain.mfa.Totp;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.util.Optional;
import java.util.OptionalLong;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Checks a second-factor code: a 6-digit TOTP code or a backup code. Pure verification, no lockout
 * bookkeeping (that is {@link SecondFactorCheck}).
 *
 * <p>The caller must hold the user's row lock: the TOTP replay check reads and advances the last
 * used step, and two concurrent requests with the same code must not both pass.
 */
@Component
public class SecondFactorVerifier {

  private final BackupCodeStore backupCodes;
  private final Clock clock;

  public SecondFactorVerifier(BackupCodeStore backupCodes, Clock clock) {
    this.backupCodes = backupCodes;
    this.clock = clock;
  }

  /**
   * @param user the current state of a user whose row is locked; MFA must be enabled
   * @return the user with the code recorded as used if the code is valid; persist it
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public Optional<User> verify(User user, String code) {
    if (!user.isMfaEnabled()) {
      return Optional.empty();
    }
    if (Totp.isCodeFormat(code)) {
      OptionalLong step =
          Totp.verify(
              user.mfa().secret().orElseThrow(), code, clock.instant(), user.mfa().lastUsedStep());
      return step.isPresent()
          ? Optional.of(user.withMfa(user.mfa().usedAt(step.getAsLong())))
          : Optional.empty();
    }
    boolean consumed =
        BackupCode.hashOf(code)
            .map(hash -> backupCodes.consume(user.id(), hash, clock.instant()))
            .orElse(false);
    return consumed ? Optional.of(user) : Optional.empty();
  }
}
