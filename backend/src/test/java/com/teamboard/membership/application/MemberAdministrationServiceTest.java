package com.teamboard.membership.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.MembershipChangeForbiddenException;
import com.teamboard.membership.domain.Role;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;

class MemberAdministrationServiceTest {

  private final MembershipRepository memberships = mock(MembershipRepository.class);
  private final MembershipRegistry registry = mock(MembershipRegistry.class);
  private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
  private final MemberAdministrationService service =
      new MemberAdministrationService(memberships, registry, events);
  private final UUID org = UUID.randomUUID();
  private final UUID actorId = UUID.randomUUID();
  private final UUID target = UUID.randomUUID();

  @Test
  void shouldDecideOnTheLockedCurrentRole_notTheCachedOne() {
    // Authorized as ADMIN from the cache, but demoted to MEMBER in the meantime.
    lockedRoles(Role.MEMBER, Role.VIEWER);

    assertThatThrownBy(() -> service.changeRole(actor(Role.ADMIN), target, Role.MEMBER))
        .isInstanceOf(MembershipChangeForbiddenException.class)
        .extracting(e -> ((MembershipChangeForbiddenException) e).reason())
        .isEqualTo(MembershipChangeForbiddenException.Reason.MEMBER_NOT_MANAGEABLE);
    verifyNoInteractions(registry, events);
  }

  @Test
  void shouldChangeTheRoleAndPublish_whenAllowed() {
    lockedRoles(Role.ADMIN, Role.MEMBER);
    MemberView view = new MemberView(target, "T", "t@example.com", Role.VIEWER, Instant.now());
    when(memberships.findMember(org, target)).thenReturn(Optional.of(view));

    assertThat(service.changeRole(actor(Role.ADMIN), target, Role.VIEWER)).isEqualTo(view);
    verify(registry).changeRole(org, target, Role.VIEWER);
    verify(events)
        .publishEvent(new MemberRoleChangedEvent(org, actorId, target, Role.MEMBER, Role.VIEWER));
  }

  @Test
  void shouldAnswerNotFound_forATargetOutsideTheOrgOrAVanishedActor() {
    when(memberships.findRolesForUpdate(eq(org), anyCollection()))
        .thenReturn(Map.of(actorId, Role.OWNER));
    assertThatThrownBy(() -> service.remove(actor(Role.OWNER), target))
        .isInstanceOf(MemberNotFoundException.class);

    when(memberships.findRolesForUpdate(eq(org), anyCollection()))
        .thenReturn(Map.of(target, Role.MEMBER));
    assertThatThrownBy(() -> service.remove(actor(Role.OWNER), target))
        .isInstanceOf(OrgNotFoundException.class);
  }

  @Test
  void shouldDemoteTheOwnerBeforePromotingTheNewOne() {
    lockedRoles(Role.OWNER, Role.VIEWER);

    service.handOverOwnership(actor(Role.OWNER), target);

    InOrder order = inOrder(registry);
    order.verify(registry).changeRole(org, actorId, Role.ADMIN);
    order.verify(registry).changeRole(org, target, Role.OWNER);
    verify(events).publishEvent(new OwnershipTransferredEvent(org, actorId, target));
  }

  @Test
  void shouldRefuseATransfer_byAFormerOwnerOrToThemselves() {
    lockedRoles(Role.ADMIN, Role.VIEWER);

    assertThatThrownBy(() -> service.handOverOwnership(actor(Role.OWNER), target))
        .extracting(e -> ((MembershipChangeForbiddenException) e).reason())
        .isEqualTo(MembershipChangeForbiddenException.Reason.NOT_OWNER);
    assertThatThrownBy(() -> service.handOverOwnership(actor(Role.OWNER), actorId))
        .extracting(e -> ((MembershipChangeForbiddenException) e).reason())
        .isEqualTo(MembershipChangeForbiddenException.Reason.TRANSFER_TO_SELF);
    verify(registry, never()).changeRole(any(), any(), any());
  }

  private void lockedRoles(Role actorRole, Role targetRole) {
    when(memberships.findRolesForUpdate(eq(org), anyCollection()))
        .thenReturn(Map.of(actorId, actorRole, target, targetRole));
  }

  private Actor actor(Role cachedRole) {
    return new Actor(org, actorId, cachedRole);
  }
}
