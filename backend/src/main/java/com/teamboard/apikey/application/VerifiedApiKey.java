package com.teamboard.apikey.application;

import com.teamboard.membership.domain.Permission;
import java.util.Set;
import java.util.UUID;

/**
 * A presented key that matched a usable stored key whose creator is still a member.
 *
 * @param keyId the key
 * @param orgId its org: the only org it can act in
 * @param createdBy the member it acts as
 * @param scopes its scopes (the permission check also intersects them with the creator's role)
 */
public record VerifiedApiKey(UUID keyId, UUID orgId, UUID createdBy, Set<Permission> scopes) {

  public VerifiedApiKey {
    scopes = Set.copyOf(scopes);
  }
}
