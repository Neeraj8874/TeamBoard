package com.teamboard.user.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * A person who can sign in. Immutable: every state change returns a new instance, which the
 * application layer persists explicitly.
 *
 * @param id identifier
 * @param email normalised, unique email address
 * @param name display name
 * @param passwordHash encoded password ({@code {argon2}...}); empty for accounts that only sign in
 *     through an OAuth provider
 * @param emailVerifiedAt when the address was proven to belong to the user
 * @param failedLoginCount consecutive failed sign-in attempts (password or second factor) since the
 *     last success or lock
 * @param lockedUntil end of the current lockout, if any
 * @param createdAt registration time
 * @param mfa the TOTP second factor
 */
public record User(
    UUID id,
    EmailAddress email,
    String name,
    Optional<String> passwordHash,
    Optional<Instant> emailVerifiedAt,
    int failedLoginCount,
    Optional<Instant> lockedUntil,
    Instant createdAt,
    MfaState mfa) {

  /** Creates a new, unverified account with a password. */
  public static User register(
      UUID id, EmailAddress email, String name, String passwordHash, Instant now) {
    return new User(
        id,
        email,
        name,
        Optional.of(passwordHash),
        Optional.empty(),
        0,
        Optional.empty(),
        now,
        MfaState.NONE);
  }

  /**
   * Creates an account for someone who signed in through an OAuth provider that vouched for the
   * email address. It has no password until the user sets one.
   */
  public static User registerFromProvider(UUID id, EmailAddress email, String name, Instant now) {
    return new User(
        id,
        email,
        name,
        Optional.empty(),
        Optional.of(now),
        0,
        Optional.empty(),
        now,
        MfaState.NONE);
  }

  public boolean isEmailVerified() {
    return emailVerifiedAt.isPresent();
  }

  public boolean hasPassword() {
    return passwordHash.isPresent();
  }

  public boolean isMfaEnabled() {
    return mfa.enabled();
  }

  public boolean isLockedAt(Instant now) {
    return lockedUntil.filter(now::isBefore).isPresent();
  }

  /**
   * Counts a failed sign-in attempt. Reaching the policy's threshold locks the account and restarts
   * the count, so after the lock expires the user again gets the full number of attempts.
   */
  public User recordFailedLogin(Instant now, LockoutPolicy policy) {
    int failures = failedLoginCount + 1;
    if (failures < policy.maxFailedAttempts()) {
      return withLockout(failures, lockedUntil);
    }
    return withLockout(0, Optional.of(now.plus(policy.lockDuration())));
  }

  /** A completed sign-in clears the failure count. */
  public User recordSuccessfulLogin() {
    return withLockout(0, Optional.empty());
  }

  /** Marks the address verified; verifying twice keeps the original time. */
  public User verifyEmail(Instant now) {
    if (isEmailVerified()) {
      return this;
    }
    return new User(
        id,
        email,
        name,
        passwordHash,
        Optional.of(now),
        failedLoginCount,
        lockedUntil,
        createdAt,
        mfa);
  }

  /**
   * Sets a new password. Proving control of the mailbox (reset) or a recent sign-in (change) also
   * lifts any lockout: otherwise an attacker could keep a victim locked out indefinitely.
   */
  public User changePassword(String newPasswordHash) {
    return new User(
        id,
        email,
        name,
        Optional.of(newPasswordHash),
        emailVerifiedAt,
        0,
        Optional.empty(),
        createdAt,
        mfa);
  }

  /** Moves the account to {@code newEmail}, which the user has just proven to control. */
  public User changeEmail(EmailAddress newEmail, Instant now) {
    return new User(
        id,
        newEmail,
        name,
        passwordHash,
        Optional.of(now),
        failedLoginCount,
        lockedUntil,
        createdAt,
        mfa);
  }

  /** This user with {@code newMfa}. */
  public User withMfa(MfaState newMfa) {
    return new User(
        id,
        email,
        name,
        passwordHash,
        emailVerifiedAt,
        failedLoginCount,
        lockedUntil,
        createdAt,
        newMfa);
  }

  private User withLockout(int failures, Optional<Instant> newLockedUntil) {
    return new User(
        id, email, name, passwordHash, emailVerifiedAt, failures, newLockedUntil, createdAt, mfa);
  }

  /** Never render the password hash or the TOTP secret. */
  @Override
  public String toString() {
    return "User[id=" + id + "]";
  }
}
