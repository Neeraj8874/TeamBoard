package com.teamboard.apikey.application;

import com.teamboard.apikey.domain.ApiKey;
import com.teamboard.apikey.domain.ApiKeyCredential;
import com.teamboard.apikey.domain.ApiKeyDefinition;
import com.teamboard.apikey.domain.ApiKeyScopes;
import com.teamboard.apikey.domain.InvalidApiKeyExpiryException;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.Permission;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creating, listing and revoking API keys. The caller passed
 * {@code @RequirePermission(APIKEY_MANAGE)} (and, to create, sudo mode, which only a signed-in user
 * can satisfy).
 */
@Service
public class ApiKeyService {

  private final ApiKeyRepository keys;
  private final ApiKeyGenerator generator;
  private final IdGenerator ids;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public ApiKeyService(
      ApiKeyRepository keys,
      ApiKeyGenerator generator,
      IdGenerator ids,
      Clock clock,
      ApplicationEventPublisher events) {
    this.keys = keys;
    this.generator = generator;
    this.ids = ids;
    this.clock = clock;
    this.events = events;
  }

  /**
   * Creates a key acting as {@code actor}, with scopes no wider than the actor's own permissions.
   *
   * @throws com.teamboard.apikey.domain.InvalidApiKeyScopeException unknown or non-delegable scope
   * @throws com.teamboard.apikey.domain.ApiKeyScopeNotHeldException a scope the actor lacks
   */
  @Transactional
  public CreatedApiKey create(Actor actor, CreateApiKeyCommand command) {
    Instant now = clock.instant();
    Set<Permission> scopes = ApiKeyScopes.parse(command.scopes());
    ApiKeyScopes.checkHeldBy(scopes, actor.permissions())
        .ifPresent(violation -> {
          throw violation;
        });
    if (command.expiresAt().filter(expiry -> !expiry.isAfter(now)).isPresent()) {
      throw new InvalidApiKeyExpiryException();
    }
    ApiKeyCredential credential = generator.newCredential();
    ApiKeyDefinition definition = new ApiKeyDefinition(command.name(), scopes, command.expiresAt());
    ApiKey key =
        ApiKey.issue(ids.newId(), actor.orgId(), definition, credential, actor.userId(), now);
    keys.add(key);
    ApiKeyView view = ApiKeyView.of(key, now);
    events.publishEvent(new ApiKeyCreatedEvent(key.orgId(), key.id(), key.prefix(), view.scopes()));
    return new CreatedApiKey(view, credential.value());
  }

  @Transactional(readOnly = true)
  public Page<ApiKeyView> list(UUID orgId, Pageable pageable) {
    Instant now = clock.instant();
    return keys.findAllByOrgId(orgId, pageable).map(key -> ApiKeyView.of(key, now));
  }

  /** Revokes a key of the actor's org; revoking a revoked key changes nothing. */
  @Transactional
  public void revoke(Actor actor, UUID keyId) {
    ApiKey key =
        keys.findByIdAndOrgId(keyId, actor.orgId()).orElseThrow(ApiKeyNotFoundException::new);
    if (key.revokedAt().isPresent()) {
      return;
    }
    keys.markRevoked(key.id(), key.orgId(), clock.instant());
    events.publishEvent(new ApiKeyRevokedEvent(key.orgId(), key.id(), key.prefix()));
  }
}
