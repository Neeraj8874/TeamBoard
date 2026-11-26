package com.teamboard.auth.application.mfa;

import com.teamboard.auth.application.oauth.PendingLink;
import java.util.Optional;
import java.util.UUID;

/**
 * The state behind an {@code mfa_pending} token: the first factor succeeded for {@code userId}.
 *
 * @param userId who must now present a TOTP or backup code
 * @param link an OAuth link confirmed by password that is created only once the second factor
 *     succeeds too
 */
public record MfaChallenge(UUID userId, Optional<PendingLink> link) {}
