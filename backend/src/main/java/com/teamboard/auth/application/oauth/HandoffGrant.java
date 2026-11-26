package com.teamboard.auth.application.oauth;

import java.util.Optional;
import java.util.UUID;

/**
 * What the one-time OAuth handoff code stands for. No session exists yet: it is started only when
 * the SPA exchanges the code, so a code intercepted in transit and never exchanged grants nothing.
 *
 * @param userId the account the provider sign-in resolved to
 * @param linkRequired present when the provider account is not linked yet and must be confirmed
 */
public record HandoffGrant(UUID userId, Optional<PendingLink> linkRequired) {}
