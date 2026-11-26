package com.teamboard.auth.api;

/**
 * Shown once. The SPA renders {@code otpauthUri} as a QR code and offers {@code secret} for manual
 * entry.
 *
 * @param secret base32 TOTP seed
 * @param otpauthUri Key URI for authenticator apps
 */
public record MfaEnrollmentResponse(String secret, String otpauthUri) {

  @Override
  public String toString() {
    return "MfaEnrollmentResponse[secret=******]";
  }
}
