package com.teamboard.auth.application.mfa;

import java.time.Duration;
import java.util.Optional;

/**
 * Store of {@code mfa_pending} tokens. A token is an opaque 256-bit secret, stored only as a hash,
 * and works only at {@code POST /api/auth/mfa/verify}: it is not a JWT, so the resource server can
 * never accept it as an access token.
 */
public interface MfaChallenges {

  /** Stores {@code challenge} and returns the raw token for the client. */
  String issue(MfaChallenge challenge, Duration ttl);

  /** The challenge behind {@code rawToken}, while it is unexpired and unused. */
  Optional<MfaChallenge> find(String rawToken);

  /** Removes the challenge; {@code true} only for the one caller that actually removed it. */
  boolean consume(String rawToken);
}
