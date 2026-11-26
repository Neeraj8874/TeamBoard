package com.teamboard.apikey.api;

import com.teamboard.apikey.application.ApiKeyService;
import com.teamboard.apikey.application.CreateApiKeyCommand;
import com.teamboard.common.api.PageResponse;
import com.teamboard.membership.domain.Permission;
import com.teamboard.security.authorization.CurrentActor;
import com.teamboard.security.authorization.NotWhileImpersonating;
import com.teamboard.security.authorization.RequirePermission;
import com.teamboard.security.authorization.RequiresRecentAuth;
import jakarta.validation.Valid;
import java.util.Optional;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * An org's API keys ({@code apikey:manage}). Keys are credentials, so this is a security setting:
 * closed to impersonators, and creating one needs sudo mode (which an API key can never satisfy, so
 * keys cannot mint keys).
 */
@RestController
@NotWhileImpersonating
@RequestMapping("/api/orgs/{orgId}/api-keys")
public class ApiKeyController {

  private final ApiKeyService keys;
  private final ApiKeyResponseMapper mapper;
  private final CurrentActor currentActor;

  public ApiKeyController(
      ApiKeyService keys, ApiKeyResponseMapper mapper, CurrentActor currentActor) {
    this.keys = keys;
    this.mapper = mapper;
    this.currentActor = currentActor;
  }

  /** Creates a key; the response is the only time its value is shown. */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @RequirePermission(Permission.APIKEY_MANAGE)
  @RequiresRecentAuth
  public CreatedApiKeyResponse create(
      @PathVariable UUID orgId, @Valid @RequestBody CreateApiKeyRequest request) {
    CreateApiKeyCommand command =
        new CreateApiKeyCommand(
            request.name(), request.scopes(), Optional.ofNullable(request.expiresAt()));
    return mapper.toResponse(keys.create(currentActor.require(), command));
  }

  @GetMapping
  @RequirePermission(Permission.APIKEY_MANAGE)
  public PageResponse<ApiKeyResponse> list(
      @PathVariable UUID orgId, @ParameterObject Pageable pageable) {
    return PageResponse.of(keys.list(orgId, pageable), mapper::toResponse);
  }

  /** Revokes a key immediately; its next request is rejected with 401. */
  @DeleteMapping("/{keyId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @RequirePermission(Permission.APIKEY_MANAGE)
  public void revoke(@PathVariable UUID orgId, @PathVariable UUID keyId) {
    keys.revoke(currentActor.require(), keyId);
  }
}
