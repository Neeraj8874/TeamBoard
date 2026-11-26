package com.teamboard.common.crypto;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * One-way hashing for high-entropy secrets that must be <em>looked up</em> (refresh tokens,
 * verification tokens, rate-limit keys).
 *
 * <p>Plain SHA-256 is appropriate here and Argon2 is not: the inputs carry 256 bits of entropy, so
 * there is nothing to brute-force, and the hash must be deterministic to serve as an index key. A
 * database dump therefore yields no usable tokens. Passwords never go through this class.
 */
public final class TokenHashing {

  private static final String ALGORITHM = "SHA-256";

  private TokenHashing() {}

  /** Lower-case hex SHA-256 of the UTF-8 bytes of {@code secret} (64 characters). */
  public static String sha256Hex(String secret) {
    try {
      MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
      return HexFormat.of().formatHex(digest.digest(secret.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("Every Java platform must provide " + ALGORITHM, e);
    }
  }

  /** Constant-time comparison of two hex digests, so timing reveals nothing about a near-match. */
  public static boolean digestsMatch(String expectedHex, String actualHex) {
    return MessageDigest.isEqual(
        expectedHex.getBytes(StandardCharsets.US_ASCII),
        actualHex.getBytes(StandardCharsets.US_ASCII));
  }
}
