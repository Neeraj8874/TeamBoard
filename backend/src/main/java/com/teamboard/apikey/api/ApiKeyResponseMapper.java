package com.teamboard.apikey.api;

import com.teamboard.apikey.application.ApiKeyView;
import com.teamboard.apikey.application.CreatedApiKey;
import org.springframework.stereotype.Component;

/** Maps API-key read models to responses; written by hand because the view uses Optional. */
@Component
public class ApiKeyResponseMapper {

  public ApiKeyResponse toResponse(ApiKeyView view) {
    return new ApiKeyResponse(
        view.id(),
        view.name(),
        view.prefix(),
        view.scopes(),
        view.createdBy(),
        view.createdAt(),
        view.lastUsedAt().orElse(null),
        view.expiresAt().orElse(null),
        view.revokedAt().orElse(null),
        view.status().name());
  }

  public CreatedApiKeyResponse toResponse(CreatedApiKey created) {
    return new CreatedApiKeyResponse(toResponse(created.view()), created.key());
  }
}
