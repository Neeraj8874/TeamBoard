package com.teamboard.membership.application;

import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.MembershipChangeForbiddenException;
import com.teamboard.membership.domain.Role;
import com.teamboard.membership.domain.RoleAssignmentPolicy;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Role changes, member removal and the membership half of an ownership transfer.
 *
 * <p>The permission check has already run, but on a cached role. Every use case therefore locks the
 * caller's and the target's membership rows and re-applies {@link RoleAssignmentPolicy} to the
 * roles <em>as they are now</em>: two admins acting on each other at once, or an owner demoting an
 * admin mid-request, cannot slip past the rules.
 */
@Service
public class MemberAdministrationService {

  private final MembershipRepository memberships;
  private final MembershipRegistry registry;
  private final ApplicationEventPublisher events;

  public MemberAdministrationService(
      MembershipRepository memberships,
      MembershipRegistry registry,
      ApplicationEventPublisher events) {
    this.memberships = memberships;
    this.registry = registry;
    this.events = events;
  }

  /**
   * Gives {@code memberId} a new role.
   *
   * @throws MemberNotFoundException if they are not a member of the actor's org
   * @throws MembershipChangeForbiddenException if a role-management rule forbids it
   */
  @Transactional
  public MemberView changeRole(Actor actor, UUID memberId, Role newRole) {
    LockedPair pair = lock(actor, memberId);
    RoleAssignmentPolicy.checkRoleChange(pair.actor(), memberId, pair.targetRole(), newRole)
        .ifPresent(MemberAdministrationService::fail);
    if (pair.targetRole() != newRole) {
      registry.changeRole(actor.orgId(), memberId, newRole);
      events.publishEvent(
          new MemberRoleChangedEvent(
              actor.orgId(), actor.userId(), memberId, pair.targetRole(), newRole));
    }
    return memberships
        .findMember(actor.orgId(), memberId)
        .orElseThrow(MemberNotFoundException::new);
  }

  /**
   * Removes {@code memberId} from the actor's org. Their access ends at commit.
   *
   * @throws MemberNotFoundException if they are not a member of the actor's org
   * @throws MembershipChangeForbiddenException if a role-management rule forbids it
   */
  @Transactional
  public void remove(Actor actor, UUID memberId) {
    LockedPair pair = lock(actor, memberId);
    RoleAssignmentPolicy.checkRemoval(pair.actor(), memberId, pair.targetRole())
        .ifPresent(MemberAdministrationService::fail);
    registry.remove(actor.orgId(), memberId);
    events.publishEvent(
        new MemberRemovedEvent(actor.orgId(), actor.userId(), memberId, pair.targetRole()));
  }

  /**
   * Makes {@code newOwnerId} the OWNER and the actor an ADMIN. Part of the org feature's transfer,
   * which also updates the organization row in the same transaction.
   *
   * @throws MemberNotFoundException if the new owner is not a member of the actor's org
   * @throws MembershipChangeForbiddenException if the actor is not the owner, or names themselves
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void handOverOwnership(Actor actor, UUID newOwnerId) {
    if (actor.is(newOwnerId)) {
      fail(
          new MembershipChangeForbiddenException(
              MembershipChangeForbiddenException.Reason.TRANSFER_TO_SELF));
    }
    LockedPair pair = lock(actor, newOwnerId);
    if (pair.actor().role() != Role.OWNER) {
      fail(
          new MembershipChangeForbiddenException(
              MembershipChangeForbiddenException.Reason.NOT_OWNER));
    }
    // Demote first: the database allows exactly one OWNER per org at every statement.
    registry.changeRole(actor.orgId(), actor.userId(), Role.ADMIN);
    registry.changeRole(actor.orgId(), newOwnerId, Role.OWNER);
    events.publishEvent(new OwnershipTransferredEvent(actor.orgId(), actor.userId(), newOwnerId));
  }

  /** Locks both memberships and returns the roles as they are now. */
  private LockedPair lock(Actor actor, UUID targetId) {
    Map<UUID, Role> roles =
        memberships.findRolesForUpdate(actor.orgId(), List.of(actor.userId(), targetId));
    Role actorRole =
        Optional.ofNullable(roles.get(actor.userId())).orElseThrow(OrgNotFoundException::new);
    Role targetRole =
        Optional.ofNullable(roles.get(targetId)).orElseThrow(MemberNotFoundException::new);
    return new LockedPair(new Actor(actor.orgId(), actor.userId(), actorRole), targetRole);
  }

  private static void fail(MembershipChangeForbiddenException refusal) {
    throw refusal;
  }

  /** The actor with their current role, and the target's current role. */
  private record LockedPair(Actor actor, Role targetRole) {}
}
