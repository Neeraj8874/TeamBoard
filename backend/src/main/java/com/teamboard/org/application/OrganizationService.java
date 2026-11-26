package com.teamboard.org.application;

import com.teamboard.common.id.IdGenerator;
import com.teamboard.common.tenant.TenantContext;
import com.teamboard.membership.application.MembershipRegistry;
import com.teamboard.membership.application.OrgNotFoundException;
import com.teamboard.membership.domain.Role;
import com.teamboard.org.domain.Organization;
import com.teamboard.user.application.UserProfileService;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

/** Creating, listing, reading and renaming organizations. */
@Service
public class OrganizationService {

  private static final int SLUG_SUFFIX_LENGTH = 6;

  private final OrganizationRepository organizations;
  private final MembershipRegistry memberships;
  private final UserProfileService users;
  private final IdGenerator ids;
  private final Clock clock;
  private final TransactionOperations transactions;

  public OrganizationService(
      OrganizationRepository organizations,
      MembershipRegistry memberships,
      UserProfileService users,
      IdGenerator ids,
      Clock clock,
      TransactionOperations transactions) {
    this.organizations = organizations;
    this.memberships = memberships;
    this.users = users;
    this.ids = ids;
    this.clock = clock;
    this.transactions = transactions;
  }

  /**
   * Creates an organization with the caller as its OWNER. Runs inside the new tenant, so the
   * inserts satisfy the RLS {@code WITH CHECK} policies like any other tenant write.
   *
   * @throws EmailNotVerifiedException if the caller's email is unverified
   */
  public Organization create(UUID userId, String name) {
    if (!users.profileOf(userId).emailVerified()) {
      throw new EmailNotVerifiedException();
    }
    UUID orgId = ids.newId();
    Organization organization =
        Organization.create(orgId, name, userId, clock.instant(), slugSuffix(orgId));
    return TenantContext.callAs(
        orgId,
        () ->
            transactions.execute(status -> {
              organizations.add(organization);
              memberships.addMember(orgId, userId, Role.OWNER);
              return organization;
            }));
  }

  @Transactional(readOnly = true)
  public Page<OrganizationMembershipView> listMine(UUID userId, Pageable pageable) {
    return organizations.findAllOf(userId, pageable);
  }

  @Transactional(readOnly = true)
  public Organization get(UUID orgId) {
    return organizations.findById(orgId).orElseThrow(OrgNotFoundException::new);
  }

  @Transactional
  public Organization rename(UUID orgId, String name) {
    Organization renamed = get(orgId).rename(name);
    organizations.update(renamed);
    return renamed;
  }

  /** The last hex digits of a UUIDv7 are random, so they make an unguessable slug suffix. */
  private static String slugSuffix(UUID orgId) {
    String hex = orgId.toString();
    return hex.substring(hex.length() - SLUG_SUFFIX_LENGTH);
  }
}
