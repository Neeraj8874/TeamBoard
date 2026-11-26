package com.teamboard.auth.api;

/**
 * Body of every sign-in step: tokens ({@link AccessTokenResponse}), a second-factor challenge
 * ({@link MfaChallengeResponse}) or a pending account link ({@link LinkRequiredResponse}). Clients
 * tell them apart by which token field is present.
 */
public sealed interface SignInResponse
    permits AccessTokenResponse, MfaChallengeResponse, LinkRequiredResponse {}
