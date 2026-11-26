package com.teamboard.membership.application;

import com.teamboard.common.id.IdGenerator;
import com.teamboard.membership.domain.Membership;
import com.teamboard.membership.domain.Role;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Every write to memberships goes through here, so the role cache stays coherent: each change
 * evicts the cached role immediately <em>and again when the transaction completes</em>. The second
 * eviction matters: a concurrent request may re-cache the old role from the database between the
 * write and the commit, and without it that stale role would survive until the TTL.
 *
 * <p>Rules (who may do what) are checked by the callers before they get here.
 */
@Component
public class MembershipRegistry {

  private final MembershipRepository memberships;
  private final MembershipRoleCache cache;
  private final IdGenerator ids;
  private final Clock clock;

  public MembershipRegistry(
      MembershipRepository memberships, MembershipRoleCache cache, IdGenerator ids, Clock clock) {
    this.memberships = memberships;
    this.cache = cache;
    this.ids = ids;
    this.clock = clock;
  }

  /** Adds {@code userId} to {@code orgId} with {@code role}. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void addMember(UUID orgId, UUID userId, Role role) {
    memberships.add(new Membership(ids.newId(), orgId, userId, role, clock.instant()));
    evict(orgId, userId);
  }

  /** Gives an existing member a new role. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void changeRole(UUID orgId, UUID userId, Role role) {
    memberships.changeRole(orgId, userId, role);
    evict(orgId, userId);
  }

  /** Removes a member; their access ends with this transaction. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void remove(UUID orgId, UUID userId) {
    memberships.remove(orgId, userId);
    evict(orgId, userId);
  }

  /**
   * Called just before {@code orgId} is deleted (its memberships go with it, by cascade): evicts
   * every member's cached role, so no member keeps access to the deleted org until the TTL.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void forgetOrganization(UUID orgId) {
    memberships.findMemberIdsForUpdate(orgId).forEach(userId -> evict(orgId, userId));
  }

  private void evict(UUID orgId, UUID userId) {
    cache.evict(orgId, userId);
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCompletion(int status) {
            cache.evict(orgId, userId);
          }
        });
  }
}
