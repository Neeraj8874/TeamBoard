package com.teamboard.org.application;

import com.teamboard.membership.application.MembershipRegistry;
import com.teamboard.membership.domain.Actor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes an organization with all its data. Only the OWNER holds {@code ORG_DELETE}, and the
 * endpoint requires sudo mode. Hard delete: nothing of the tenant remains to leak later.
 */
@Service
public class OrganizationDeletionService {

  private final OrganizationRepository organizations;
  private final MembershipRegistry memberships;
  private final ApplicationEventPublisher events;

  public OrganizationDeletionService(
      OrganizationRepository organizations,
      MembershipRegistry memberships,
      ApplicationEventPublisher events) {
    this.organizations = organizations;
    this.memberships = memberships;
    this.events = events;
  }

  /** Deletes the actor's current organization. */
  @Transactional
  public void delete(Actor actor) {
    memberships.forgetOrganization(actor.orgId());
    organizations.delete(actor.orgId());
    events.publishEvent(new OrganizationDeletedEvent(actor.orgId(), actor.userId()));
  }
}
