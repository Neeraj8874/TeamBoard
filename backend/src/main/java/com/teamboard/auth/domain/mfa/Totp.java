package com.teamboard.auth.domain.mfa;

import com.teamboard.common.crypto.Base32;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Time-based one-time passwords, RFC 6238 with the parameters every authenticator app supports:
 * HMAC-SHA1, 30-second steps, 6 digits.
 *
 * <p>Verification accepts the current step and one step either side (clock drift), never a step at
 * or before the last one already used: so a code works once, and an observed code cannot be
 * replayed even within its window. Codes are compared in constant time.
 */
public final class Totp {

  /** Length of one time step. */
  public static final Duration STEP = Duration.ofSeconds(30);

  /** Steps tolerated either side of the current one. */
  public static final int DRIFT_STEPS = 1;

  static final int DIGITS = 6;
  private static final Pattern CODE_FORMAT = Pattern.compile("^\\d{" + DIGITS + "}$");
  private static final String HMAC = "HmacSHA1";
  private static final int MODULUS = 1_000_000;
  private static final int OFFSET_MASK = 0x0F;
  private static final int POSITIVE_MASK = 0x7FFF_FFFF;

  private Totp() {}

  /** The time step containing {@code instant}. */
  public static long stepAt(Instant instant) {
    return Math.floorDiv(instant.getEpochSecond(), STEP.toSeconds());
  }

  /** Whether {@code input} looks like a TOTP code (6 digits, spaces ignored). */
  public static boolean isCodeFormat(String input) {
    return CODE_FORMAT.matcher(normalise(input)).matches();
  }

  /**
   * Checks {@code code} against {@code base32Secret} at {@code now}.
   *
   * @param lastUsedStep the step of the last accepted code, if any; it and earlier steps are
   *     refused
   * @return the step the code matched, to be recorded as the new last-used step
   */
  public static OptionalLong verify(
      String base32Secret, String code, Instant now, OptionalLong lastUsedStep) {
    String candidate = normalise(code);
    if (!CODE_FORMAT.matcher(candidate).matches()) {
      return OptionalLong.empty();
    }
    byte[] key = Base32.decode(base32Secret);
    long current = stepAt(now);
    long firstAllowed = lastUsedStep.isPresent() ? lastUsedStep.getAsLong() + 1 : Long.MIN_VALUE;
    OptionalLong matched = OptionalLong.empty();
    for (long step = current - DRIFT_STEPS; step <= current + DRIFT_STEPS; step++) {
      boolean equal = constantTimeEquals(codeAt(key, step), candidate);
      if (equal && step >= firstAllowed && matched.isEmpty()) {
        matched = OptionalLong.of(step);
      }
    }
    return matched;
  }

  /** The code for {@code step} (RFC 4226 HOTP with the step as counter). */
  static String codeAt(byte[] key, long step) {
    try {
      Mac mac = Mac.getInstance(HMAC);
      mac.init(new SecretKeySpec(key, HMAC));
      byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
      int offset = hash[hash.length - 1] & OFFSET_MASK;
      int binary = ByteBuffer.wrap(hash, offset, Integer.BYTES).getInt() & POSITIVE_MASK;
      return String.format(Locale.ROOT, "%0" + DIGITS + "d", binary % MODULUS);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Every Java platform must provide " + HMAC, e);
    }
  }

  private static boolean constantTimeEquals(String expected, String actual) {
    return MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.US_ASCII), actual.getBytes(StandardCharsets.US_ASCII));
  }

  private static String normalise(String input) {
    return input.replace(" ", "");
  }
}
