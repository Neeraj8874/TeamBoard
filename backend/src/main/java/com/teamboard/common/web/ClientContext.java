package com.teamboard.common.web;

/**
 * Who is calling, as far as the network can tell: recorded on sessions (the sessions page shows
 * them) and used as the per-IP rate-limit key.
 *
 * @param ipAddress the client address as resolved by the servlet container; behind a proxy this
 *     relies on {@code server.forward-headers-strategy}, never on raw {@code X-Forwarded-For}
 * @param userAgent the {@code User-Agent} header, truncated; informational only
 */
public record ClientContext(String ipAddress, String userAgent) {

  static final int MAX_USER_AGENT_LENGTH = 255;
  static final String UNKNOWN = "unknown";

  public ClientContext {
    ipAddress = ipAddress == null || ipAddress.isBlank() ? UNKNOWN : ipAddress;
    userAgent = sanitise(userAgent);
  }

  private static String sanitise(String userAgent) {
    if (userAgent == null || userAgent.isBlank()) {
      return UNKNOWN;
    }
    String printable = userAgent.replaceAll("\\p{Cntrl}", "");
    return printable.length() > MAX_USER_AGENT_LENGTH
        ? printable.substring(0, MAX_USER_AGENT_LENGTH)
        : printable;
  }
}
