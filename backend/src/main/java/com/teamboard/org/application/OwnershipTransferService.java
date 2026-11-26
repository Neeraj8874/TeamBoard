package com.teamboard.org.application;

import com.teamboard.membership.application.MemberAdministrationService;
import com.teamboard.membership.application.OrgNotFoundException;
import com.teamboard.membership.domain.Actor;
import com.teamboard.org.domain.Organization;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ownership transfer: one transaction swaps the roles (new owner OWNER, old owner ADMIN) and
 * records the new owner on the organization. Re-authentication was checked before this runs
 * ({@code @RequiresRecentAuth}); the role rules are re-checked under row locks here.
 */
@Service
public class OwnershipTransferService {

  private final OrganizationRepository organizations;
  private final MemberAdministrationService members;

  public OwnershipTransferService(
      OrganizationRepository organizations, MemberAdministrationService members) {
    this.organizations = organizations;
    this.members = members;
  }

  @Transactional
  public Organization transfer(Actor owner, UUID newOwnerId) {
    members.handOverOwnership(owner, newOwnerId);
    Organization transferred =
        organizations
            .findById(owner.orgId())
            .orElseThrow(OrgNotFoundException::new)
            .transferTo(newOwnerId);
    organizations.update(transferred);
    return transferred;
  }
}
