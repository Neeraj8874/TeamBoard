package com.teamboard.auth.application;

import java.time.Duration;

/**
 * Where a first sign-in step leaves the client: signed in, asked for a second factor, or (after an
 * OAuth sign-in) asked to confirm linking the provider account with a password.
 */
public sealed interface LoginOutcome {

  /**
   * Signed in.
   *
   * @param tokens the new session's tokens
   */
  record Authenticated(TokenPair tokens) implements LoginOutcome {}

  /**
   * The first factor succeeded; now {@code POST /api/auth/mfa/verify} with this token and a code.
   *
   * @param mfaToken opaque {@code mfa_pending} token
   * @param expiresIn its lifetime
   */
  record MfaRequired(String mfaToken, Duration expiresIn) implements LoginOutcome {

    @Override
    public String toString() {
      return "MfaRequired[mfaToken=******, expiresIn=" + expiresIn + "]";
    }
  }

  /**
   * The provider's verified email belongs to an existing account: confirm with that account's
   * password at {@code POST /api/auth/oauth/link}. Nothing is linked silently.
   *
   * @param linkToken opaque, single-use token naming the pending link
   * @param provider the provider whose account would be linked
   * @param expiresIn its lifetime
   */
  record LinkRequired(String linkToken, String provider, Duration expiresIn)
      implements LoginOutcome {

    @Override
    public String toString() {
      return "LinkRequired[linkToken=******, provider=" + provider + "]";
    }
  }
}
