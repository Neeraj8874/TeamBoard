package com.teamboard.common.crypto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Keys for application-level encryption at rest.
 *
 * @param mfaEncryptionKey base64-encoded 256-bit AES key protecting TOTP secrets
 */
@Validated
@ConfigurationProperties("teamboard.crypto")
public record CryptoProperties(@NotBlank String mfaEncryptionKey) {

  static final int AES_256_KEY_BYTES = 32;

  @AssertTrue(message = "mfa-encryption-key must be base64 encoding exactly 32 bytes (AES-256)")
  public boolean isMfaEncryptionKeyAes256() {
    if (mfaEncryptionKey == null) {
      return false;
    }
    try {
      return Base64.getDecoder().decode(mfaEncryptionKey).length == AES_256_KEY_BYTES;
    } catch (IllegalArgumentException notBase64) {
      return false;
    }
  }

  /** Never render the key: records otherwise print every component in {@code toString()}. */
  @Override
  public String toString() {
    return "CryptoProperties[mfaEncryptionKey=******]";
  }
}
