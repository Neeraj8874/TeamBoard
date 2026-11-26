package com.teamboard.admin.api;

import java.time.Instant;
import java.util.UUID;

/**
 * A started impersonation. The token is used like an access token, in memory only, and cannot be
 * refreshed.
 *
 * @param impersonationId identifier
 * @param userId the impersonated user
 * @param accessToken the impersonation token
 * @param tokenType always {@code Bearer}
 * @param expiresAt hard end (30 minutes at most)
 */
public record ImpersonationResponse(
    UUID impersonationId, UUID userId, String accessToken, String tokenType, Instant expiresAt) {

  @Override
  public String toString() {
    return "ImpersonationResponse[impersonationId="
        + impersonationId
        + ", userId="
        + userId
        + ", accessToken=******, expiresAt="
        + expiresAt
        + "]";
  }
}
