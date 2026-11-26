package com.teamboard.apikey.application;

import com.teamboard.apikey.domain.ApiKey;
import com.teamboard.apikey.domain.ApiKeyCredential;
import com.teamboard.membership.application.MembershipLookup;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Second step of {@link ApiKeyAuthenticator}, inside the key's org: the stored key must match in
 * constant time and be usable, and its creator must still be a member (a key never outlives its
 * creator's membership). Records the use, at most once per minute.
 */
@Service
public class ApiKeyVerifier {

  private final ApiKeyRepository keys;
  private final MembershipLookup memberships;
  private final Clock clock;

  public ApiKeyVerifier(ApiKeyRepository keys, MembershipLookup memberships, Clock clock) {
    this.keys = keys;
    this.memberships = memberships;
    this.clock = clock;
  }

  @Transactional
  public Optional<VerifiedApiKey> verify(UUID orgId, ApiKeyCredential credential) {
    Instant now = clock.instant();
    Optional<ApiKey> key =
        keys.findByPrefixAndOrgId(credential.prefix(), orgId)
            .filter(candidate -> candidate.authenticates(credential, now))
            .filter(candidate -> memberships.isMember(orgId, candidate.createdBy()));
    key.filter(usable -> usable.isUsageStaleAt(now))
        .ifPresent(usable -> keys.recordUse(usable.id(), orgId, now));
    return key.map(
        usable -> new VerifiedApiKey(usable.id(), orgId, usable.createdBy(), usable.scopes()));
  }
}
