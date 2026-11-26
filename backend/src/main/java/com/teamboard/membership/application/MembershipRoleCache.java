package com.teamboard.membership.application;

import com.teamboard.membership.domain.Role;
import java.util.Optional;
import java.util.UUID;

/**
 * Cache of membership lookups, consulted on every org-scoped request. Absence ("not a member") is
 * cached too, so a non-member hammering an org costs no queries.
 *
 * <p>Every change to a membership (create, role change, removal) must {@link #evict} it in the same
 * use case. A short TTL is the backstop if an eviction is ever missed.
 */
public interface MembershipRoleCache {

  /** {@code Optional.empty()} = not cached; a present empty inner value = cached non-member. */
  Optional<Optional<Role>> get(UUID orgId, UUID userId);

  void put(UUID orgId, UUID userId, Optional<Role> role);

  void evict(UUID orgId, UUID userId);
}
