package com.teamboard.auth.api;

/**
 * The password was right and the account has MFA: post this token with a code to {@code POST
 * /api/auth/mfa/verify}. It is not an access token and is accepted nowhere else.
 *
 * @param mfaToken opaque, single-use
 * @param tokenType always {@code mfa_pending}
 * @param expiresIn seconds until it expires
 */
public record MfaChallengeResponse(String mfaToken, String tokenType, long expiresIn)
    implements SignInResponse {

  static final String MFA_PENDING = "mfa_pending";

  @Override
  public String toString() {
    return "MfaChallengeResponse[mfaToken=******, expiresIn=" + expiresIn + "]";
  }
}
