package com.teamboard.user.infrastructure;

import com.teamboard.common.crypto.AesGcmCipher;
import com.teamboard.common.crypto.CryptoProperties;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Base64;

/**
 * Encrypts TOTP secrets at rest (AES-256-GCM, key from {@code TEAMBOARD_MFA_ENCRYPTION_KEY}). A
 * database dump, backup or replica therefore holds no usable second factor.
 *
 * <p>Hibernate obtains converters from Spring's bean container, so the key is constructor-injected
 * like in any other bean. The column name is the GCM associated data: a ciphertext copied into
 * another encrypted column would not decrypt.
 */
@Converter
public class MfaSecretConverter implements AttributeConverter<String, String> {

  static final String CONTEXT = "teamboard:users.mfa_secret";

  private final AesGcmCipher cipher;

  public MfaSecretConverter(CryptoProperties properties) {
    this.cipher = new AesGcmCipher(Base64.getDecoder().decode(properties.mfaEncryptionKey()));
  }

  @Override
  public String convertToDatabaseColumn(String secret) {
    return secret == null ? null : cipher.encrypt(secret, CONTEXT);
  }

  @Override
  public String convertToEntityAttribute(String encrypted) {
    return encrypted == null ? null : cipher.decrypt(encrypted, CONTEXT);
  }
}
