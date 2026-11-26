package com.teamboard.user.domain;

import java.util.Optional;
import java.util.OptionalLong;

/**
 * A user's TOTP second factor.
 *
 * @param secret base32 TOTP seed; present while enrolling (not yet enabled) and while enabled
 * @param enabled whether sign-in requires a second factor
 * @param lastUsedStep RFC 6238 time step of the last accepted code; codes for this step or earlier
 *     are rejected, which makes every code single-use
 */
public record MfaState(Optional<String> secret, boolean enabled, OptionalLong lastUsedStep) {

  /** No second factor and no enrollment in progress. */
  public static final MfaState NONE = new MfaState(Optional.empty(), false, OptionalLong.empty());

  public MfaState {
    if (enabled && secret.isEmpty()) {
      throw new IllegalArgumentException("Enabled MFA needs a secret");
    }
  }

  /** An enrollment in progress: the secret exists but sign-in does not require it yet. */
  public static MfaState enrolling(String secret) {
    return new MfaState(Optional.of(secret), false, OptionalLong.empty());
  }

  /** Whether an enrollment was started and not yet confirmed. */
  public boolean isEnrolling() {
    return !enabled && secret.isPresent();
  }

  /** Confirms the enrollment with the code accepted at {@code step}. */
  public MfaState confirmedAt(long step) {
    return new MfaState(secret, true, OptionalLong.of(step));
  }

  /** Records that the code for {@code step} has been used. */
  public MfaState usedAt(long step) {
    return new MfaState(secret, enabled, OptionalLong.of(step));
  }

  /** Never render the secret. */
  @Override
  public String toString() {
    return "MfaState[enabled=" + enabled + ", enrolling=" + isEnrolling() + "]";
  }
}
