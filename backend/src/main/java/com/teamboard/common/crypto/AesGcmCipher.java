package com.teamboard.common.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Authenticated encryption of short strings with AES-256-GCM, for secrets the application must be
 * able to read back (TOTP seeds). Every value gets a fresh random 96-bit IV; the 128-bit tag
 * detects any modification of the stored value. The output is {@code v1:} + base64(iv || ciphertext
 * || tag); the version prefix leaves room for a future algorithm or key change.
 *
 * <p>The associated data ({@code context}) binds a ciphertext to its purpose, so a value encrypted
 * for one column cannot be decrypted as another.
 */
public final class AesGcmCipher {

  static final String VERSION_PREFIX = "v1:";
  private static final String TRANSFORMATION = "AES/GCM/NoPadding";
  private static final String KEY_ALGORITHM = "AES";
  private static final int IV_BYTES = 12;
  private static final int TAG_BITS = 128;
  private static final int KEY_BYTES = 32;

  private final SecretKey key;
  private final SecureRandom random = new SecureRandom();

  /**
   * @param key exactly 32 bytes (AES-256); copied, so the caller may wipe its array
   */
  public AesGcmCipher(byte[] key) {
    this.key = new SecretKeySpec(requireAes256(key), KEY_ALGORITHM);
  }

  private static byte[] requireAes256(byte[] key) {
    if (key.length != KEY_BYTES) {
      throw new IllegalArgumentException("AES-256 needs a 32-byte key");
    }
    return Arrays.copyOf(key, KEY_BYTES);
  }

  /** Encrypts {@code plaintext} for {@code context}. */
  public String encrypt(String plaintext, String context) {
    byte[] iv = new byte[IV_BYTES];
    random.nextBytes(iv);
    try {
      Cipher cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
      cipher.updateAAD(context.getBytes(StandardCharsets.UTF_8));
      byte[] sealed = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
      ByteBuffer out = ByteBuffer.allocate(IV_BYTES + sealed.length).put(iv).put(sealed);
      return VERSION_PREFIX + Base64.getEncoder().encodeToString(out.array());
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("AES-GCM encryption failed", e);
    }
  }

  /**
   * Decrypts a value produced by {@link #encrypt} for the same {@code context}.
   *
   * @throws IllegalStateException if the value is malformed, was tampered with, or was encrypted
   *     under another key or context; the cause is deliberately not more specific
   */
  public String decrypt(String encrypted, String context) {
    byte[] packed = unpack(encrypted);
    try {
      Cipher cipher = Cipher.getInstance(TRANSFORMATION);
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, packed, 0, IV_BYTES));
      cipher.updateAAD(context.getBytes(StandardCharsets.UTF_8));
      byte[] plain = cipher.doFinal(packed, IV_BYTES, packed.length - IV_BYTES);
      return new String(plain, StandardCharsets.UTF_8);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Encrypted value cannot be decrypted", e);
    }
  }

  private static byte[] unpack(String encrypted) {
    if (!encrypted.startsWith(VERSION_PREFIX)) {
      throw new IllegalStateException("Unknown encryption format");
    }
    try {
      byte[] packed = Base64.getDecoder().decode(encrypted.substring(VERSION_PREFIX.length()));
      if (packed.length <= IV_BYTES + TAG_BITS / Byte.SIZE) {
        throw new IllegalStateException("Encrypted value is truncated");
      }
      return packed;
    } catch (IllegalArgumentException notBase64) {
      throw new IllegalStateException("Encrypted value is not base64", notBase64);
    }
  }

  @Override
  public String toString() {
    return "AesGcmCipher[key=******]";
  }
}
