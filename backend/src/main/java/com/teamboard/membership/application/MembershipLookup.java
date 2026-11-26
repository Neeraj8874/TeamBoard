package com.teamboard.membership.application;

import com.teamboard.membership.domain.Role;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Resolves a user's role in an org: Redis first, then the database. This is the only source of
 * truth for authorization decisions (roles are never read from tokens, ADR-0008).
 */
@Service
public class MembershipLookup {

  private final MembershipRepository memberships;
  private final MembershipRoleCache cache;
  private final TransactionTemplate readOnly;

  public MembershipLookup(
      MembershipRepository memberships,
      MembershipRoleCache cache,
      PlatformTransactionManager transactionManager) {
    this.memberships = memberships;
    this.cache = cache;
    this.readOnly = new TransactionTemplate(transactionManager);
    this.readOnly.setReadOnly(true);
  }

  /** The role of {@code userId} in {@code orgId}; empty if they are not a member. */
  public Optional<Role> roleOf(UUID orgId, UUID userId) {
    Optional<Optional<Role>> cached = cache.get(orgId, userId);
    if (cached.isPresent()) {
      return cached.get();
    }
    Optional<Role> role = readOnly.execute(status -> memberships.findRole(orgId, userId));
    cache.put(orgId, userId, role);
    return role;
  }

  public boolean isMember(UUID orgId, UUID userId) {
    return roleOf(orgId, userId).isPresent();
  }
}
