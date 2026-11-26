package com.teamboard.auth.application.mfa;

/**
 * A started TOTP enrollment, shown to the user once.
 *
 * @param secret base32 seed, for manual entry
 * @param otpauthUri the same seed as a Key URI, rendered as a QR code by the SPA
 */
public record MfaEnrollment(String secret, String otpauthUri) {

  @Override
  public String toString() {
    return "MfaEnrollment[secret=******]";
  }
}
