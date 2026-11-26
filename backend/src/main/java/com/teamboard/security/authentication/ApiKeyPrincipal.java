package com.teamboard.security.authentication;

import com.teamboard.membership.domain.Permission;
import java.io.Serializable;
import java.util.Set;
import java.util.UUID;

/**
 * The principal of a request authenticated with an API key. It can only act in {@code orgId}, as
 * {@code createdBy}, within {@code scopes}; user-level endpoints ({@code @RequireUser}) reject it.
 *
 * @param keyId the key
 * @param orgId the only org it can act in
 * @param createdBy the member it acts as
 * @param scopes its scopes
 */
public record ApiKeyPrincipal(UUID keyId, UUID orgId, UUID createdBy, Set<Permission> scopes)
    implements Serializable {

  private static final long serialVersionUID = 1L;

  public ApiKeyPrincipal {
    scopes = Set.copyOf(scopes);
  }
}
