package com.teamboard.common.logging;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Redacts credentials from free text before it is written to any log sink.
 *
 * <p>This is a last line of defence: code must never log secrets in the first place, but a single
 * careless {@code log.debug("{}", request)} must not leak a password, token or API key into a log
 * aggregator. Both the console layout and the JSON encoder delegate here so the rules exist exactly
 * once.
 */
public final class SensitiveDataMasker {

  static final String REDACTED = "[REDACTED]";

  private static final List<Rule> RULES =
      List.of(
          // Compact JWS/JWT: three base64url segments, header always starts with {" -> eyJ.
          new Rule(
              Pattern.compile("eyJ[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]*"),
              REDACTED),
          // API keys keep their non-secret lookup prefix so incidents remain traceable.
          new Rule(Pattern.compile("(tb_live_[A-Za-z0-9]+)_[A-Za-z0-9_-]+"), "$1_" + REDACTED),
          new Rule(Pattern.compile("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]+"), "$1" + REDACTED),
          // OAuth/one-time authorization codes in query strings.
          new Rule(Pattern.compile("([?&]code=)[^&\\s\"]+"), "$1" + REDACTED),
          new Rule(
              Pattern.compile(
                  "(?i)\\b(password|passwd|new_?password|current_?password|secret"
                      + "|client_?secret|token|refresh_?token|access_?token|api_?key"
                      + "|mfa_?token|link_?token|code_?verifier|id_?token|secret_?key"
                      + "|otp|totp|mfa_?code|backup_?code|authorization|cookie)"
                      + "(\"?\\s*[:=]\\s*\"?)([^\\s\",&;}]+)"),
              "$1$2" + REDACTED));

  private SensitiveDataMasker() {}

  /**
   * Returns {@code text} with every recognised secret replaced by {@value #REDACTED}.
   *
   * @param text log text; {@code null} is returned unchanged so callers need no guard
   */
  public static String mask(String text) {
    if (text == null || text.isEmpty()) {
      return text;
    }
    String masked = text;
    for (Rule rule : RULES) {
      masked = rule.pattern().matcher(masked).replaceAll(rule.replacement());
    }
    return masked;
  }

  private record Rule(Pattern pattern, String replacement) {}
}
