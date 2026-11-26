package com.teamboard.auth.domain.mfa;

import com.teamboard.common.crypto.Base32;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/** Creation of TOTP seeds and of the {@code otpauth://} URI authenticator apps scan. */
public final class TotpSecret {

  /** 160 bits: the HMAC-SHA1 block-aligned size RFC 4226 recommends. */
  static final int SECRET_BYTES = 20;

  private TotpSecret() {}

  /** A fresh random seed, base32-encoded (32 characters). */
  public static String generate(SecureRandom random) {
    byte[] secret = new byte[SECRET_BYTES];
    random.nextBytes(secret);
    return Base32.encode(secret);
  }

  /**
   * The Key URI Format understood by Google Authenticator and compatible apps. The SPA renders it
   * as a QR code; the URI contains the secret, so it is shown once and never logged.
   */
  public static String otpauthUri(String issuer, String accountName, String base32Secret) {
    String label = encode(issuer) + ":" + encode(accountName);
    return "otpauth://totp/"
        + label
        + "?secret="
        + base32Secret
        + "&issuer="
        + encode(issuer)
        + "&algorithm=SHA1&digits="
        + Totp.DIGITS
        + "&period="
        + Totp.STEP.toSeconds();
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
  }
}
