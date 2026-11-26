package com.teamboard.seed.application;

import com.teamboard.common.tenant.TenantContext;
import com.teamboard.membership.application.MembershipRegistry;
import com.teamboard.membership.domain.Role;
import com.teamboard.org.application.OrganizationService;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.transaction.support.TransactionOperations;

/** Creates the two demo orgs through the normal use case, then adds the other members. */
public class DemoOrganizationSeeder {

  private final OrganizationService organizations;
  private final MembershipRegistry memberships;
  private final TransactionOperations transactions;

  public DemoOrganizationSeeder(
      OrganizationService organizations,
      MembershipRegistry memberships,
      TransactionOperations transactions) {
    this.organizations = organizations;
    this.memberships = memberships;
    this.transactions = transactions;
  }

  /** Returns the org ids by name. */
  public Map<String, UUID> createOrganizations(Map<String, UUID> userIds) {
    Map<String, UUID> orgIds = new LinkedHashMap<>();
    for (DemoAccounts.Account owner : DemoAccounts.ALL) {
      if (owner.role() == Role.OWNER) {
        orgIds.put(owner.org(), organizations.create(userIds.get(owner.email()), owner.org()).id());
      }
    }
    for (DemoAccounts.Account account : DemoAccounts.ALL) {
      if (account.org() != null && account.role() != Role.OWNER) {
        UUID orgId = orgIds.get(account.org());
        TenantContext.callAs(
            orgId,
            () -> {
              transactions.executeWithoutResult(status ->
                  memberships.addMember(orgId, userIds.get(account.email()), account.role()));
              return orgId;
            });
      }
    }
    return orgIds;
  }
}
