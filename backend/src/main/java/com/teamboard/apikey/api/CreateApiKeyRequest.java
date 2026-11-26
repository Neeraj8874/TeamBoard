package com.teamboard.apikey.api;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/**
 * @param name a label, e.g. "CI export"
 * @param scopes permission codes such as {@code task:read}; each must be one the caller holds
 * @param expiresAt optional expiry; omit for a key that lives until revoked
 */
public record CreateApiKeyRequest(
    @NotBlank @Size(max = 100) String name,
    @NotEmpty @Size(max = 32) List<@NotBlank @Size(max = 64) String> scopes,
    @Future Instant expiresAt) {}
