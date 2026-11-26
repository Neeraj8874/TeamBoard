package com.teamboard.apikey.application;

import com.teamboard.apikey.domain.ApiKeyCredential;
import com.teamboard.common.tenant.TenantContext;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Turns a presented {@code tb_live_...} value into a {@link VerifiedApiKey}, or nothing.
 *
 * <p>Two steps, because the request has no tenant yet and RLS hides every key: the {@code
 * api_key_org_id} definer function maps the public prefix to an org; then, with that org bound,
 * {@link ApiKeyVerifier} loads the key under RLS and compares hashes in constant time. Every
 * failure (malformed, unknown, wrong secret, revoked, expired, creator gone) is the same empty
 * result, so a caller learns nothing about why.
 */
@Service
public class ApiKeyAuthenticator {

  private final ApiKeyRepository keys;
  private final ApiKeyVerifier verifier;

  public ApiKeyAuthenticator(ApiKeyRepository keys, ApiKeyVerifier verifier) {
    this.keys = keys;
    this.verifier = verifier;
  }

  public Optional<VerifiedApiKey> authenticate(String presented) {
    Optional<ApiKeyCredential> credential = ApiKeyCredential.parse(presented);
    if (credential.isEmpty()) {
      return Optional.empty();
    }
    Optional<UUID> orgId = keys.findOrgIdOfUsableKey(credential.get().prefix());
    if (orgId.isEmpty()) {
      return Optional.empty();
    }
    return TenantContext.callAs(orgId.get(), () -> verifier.verify(orgId.get(), credential.get()));
  }
}
