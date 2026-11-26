package com.teamboard.auth.domain.mfa;

import com.teamboard.common.crypto.TokenHashing;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * One-time backup codes for when the authenticator is unavailable.
 *
 * <p>Each code is 16 characters from Crockford's base32 alphabet (no I, L, O or U, so nothing is
 * easily misread): 80 random bits. That is far beyond brute force, so like tokens they are stored
 * as plain SHA-256 and looked up by hash; a database dump reveals no usable code.
 */
public final class BackupCode {

  /** How many codes a user holds at a time (the spec: 10). */
  public static final int COUNT = 10;

  static final int LENGTH = 16;
  private static final int GROUP = 4;
  private static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
  private static final Pattern FORMAT = Pattern.compile("^[0-9A-HJKMNP-TV-Z]{" + LENGTH + "}$");

  private BackupCode() {}

  /** {@link #COUNT} fresh codes, formatted for display as four dash-separated groups of four. */
  public static List<String> generate(SecureRandom random) {
    List<String> codes = new ArrayList<>(COUNT);
    for (int i = 0; i < COUNT; i++) {
      codes.add(format(randomCode(random)));
    }
    return List.copyOf(codes);
  }

  /**
   * The lookup hash of what the user typed: separators and case are ignored. Empty if the input
   * cannot be a backup code.
   */
  public static Optional<String> hashOf(String input) {
    String normalised = normalise(input);
    return FORMAT.matcher(normalised).matches()
        ? Optional.of(TokenHashing.sha256Hex(normalised))
        : Optional.empty();
  }

  private static String randomCode(SecureRandom random) {
    StringBuilder code = new StringBuilder(LENGTH);
    for (int i = 0; i < LENGTH; i++) {
      code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
    }
    return code.toString();
  }

  private static String format(String code) {
    StringBuilder formatted = new StringBuilder(LENGTH + LENGTH / GROUP);
    for (int i = 0; i < LENGTH; i += GROUP) {
      if (i > 0) {
        formatted.append('-');
      }
      formatted.append(code, i, i + GROUP);
    }
    return formatted.toString();
  }

  private static String normalise(String input) {
    StringBuilder normalised = new StringBuilder(input.length());
    for (char c : input.toCharArray()) {
      if (c != '-' && c != ' ') {
        normalised.append(c >= 'a' && c <= 'z' ? (char) (c - ('a' - 'A')) : c);
      }
    }
    return normalised.toString();
  }
}
