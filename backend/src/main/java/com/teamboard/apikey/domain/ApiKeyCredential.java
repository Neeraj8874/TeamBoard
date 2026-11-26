package com.teamboard.apikey.domain;

import com.teamboard.common.crypto.TokenHashing;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The secret an API client presents: {@code tb_live_<prefix>_<secret>}.
 *
 * <p>The prefix (12 base32 characters, 60 bits) is the lookup handle and is stored in clear; it is
 * not secret, and also lets operators and secret scanners recognise a leaked key. The secret part
 * carries 256 bits from a CSPRNG, so the stored SHA-256 of the whole key cannot be brute-forced
 * (ADR-0021). Both parts use lower-case RFC 4648 base32, which contains no {@code _}, so parsing is
 * unambiguous.
 *
 * @param prefix lookup handle
 * @param secret the 256-bit random part
 */
public record ApiKeyCredential(String prefix, String secret) {

  public static final String SCHEME = "tb_live_";
  public static final int PREFIX_LENGTH = 12;
  public static final int SECRET_LENGTH = 52;
  private static final String SEPARATOR = "_";
  private static final Pattern FORMAT =
      Pattern.compile(
          "^"
              + SCHEME
              + "([a-z2-7]{"
              + PREFIX_LENGTH
              + "})"
              + SEPARATOR
              + "([a-z2-7]{"
              + SECRET_LENGTH
              + "})$");

  public ApiKeyCredential {
    if (!FORMAT.matcher(SCHEME + prefix + SEPARATOR + secret).matches()) {
      throw new IllegalArgumentException("Malformed API key parts");
    }
  }

  /** The credential in {@code presented}, if it has exactly the API-key format. */
  public static Optional<ApiKeyCredential> parse(String presented) {
    if (presented == null) {
      return Optional.empty();
    }
    Matcher matcher = FORMAT.matcher(presented);
    if (!matcher.matches()) {
      return Optional.empty();
    }
    return Optional.of(new ApiKeyCredential(matcher.group(1), matcher.group(2)));
  }

  /** The full key, shown to its creator exactly once. */
  public String value() {
    return SCHEME + prefix + SEPARATOR + secret;
  }

  /** What is stored: the SHA-256 (hex) of the full key. */
  public String hash() {
    return TokenHashing.sha256Hex(value());
  }

  /** Never prints the secret. */
  @Override
  public String toString() {
    return "ApiKeyCredential[prefix=" + prefix + ", secret=******]";
  }
}
