package com.teamboard.support;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * An independent RFC 6238 implementation for tests, written separately from the production {@code
 * Totp} so the integration tests do not check the code against itself.
 */
public final class TotpCodes {

  private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

  private TotpCodes() {}

  /** The 6-digit code for the 30-second step containing {@code at}. */
  public static String at(String base32Secret, Instant at) {
    return forStep(base32Secret, at.getEpochSecond() / 30);
  }

  /** The current code. */
  public static String now(String base32Secret) {
    return at(base32Secret, Instant.now());
  }

  /** The code of the next step (accepted thanks to the one-step drift window). */
  public static String next(String base32Secret) {
    return at(base32Secret, Instant.now().plusSeconds(30));
  }

  static String forStep(String base32Secret, long step) {
    try {
      Mac mac = Mac.getInstance("HmacSHA1");
      mac.init(new SecretKeySpec(decode(base32Secret), "HmacSHA1"));
      byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
      int offset = hash[hash.length - 1] & 0xF;
      int binary =
          ((hash[offset] & 0x7F) << 24)
              | ((hash[offset + 1] & 0xFF) << 16)
              | ((hash[offset + 2] & 0xFF) << 8)
              | (hash[offset + 3] & 0xFF);
      return String.format(Locale.ROOT, "%06d", binary % 1_000_000);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte[] decode(String base32) {
    ByteBuffer out = ByteBuffer.allocate(base32.length() * 5 / 8);
    long buffer = 0;
    int bits = 0;
    for (char c : base32.toCharArray()) {
      buffer = (buffer << 5) | ALPHABET.indexOf(c);
      bits += 5;
      if (bits >= Byte.SIZE) {
        bits -= Byte.SIZE;
        out.put((byte) (buffer >> bits));
      }
    }
    return out.array();
  }
}
