package com.teamboard.seed.application;

import com.teamboard.membership.domain.Role;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/**
 * Seeds the demo data on start-up when {@code teamboard.seed.enabled} is true. Registered only in
 * the {@code dev} profile ({@code DemoDataConfig}); idempotent, so restarts change nothing.
 */
public class DemoDataSeeder implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(DemoDataSeeder.class);

  private final DemoAccountSeeder accounts;
  private final DemoOrganizationSeeder organizations;
  private final DemoContentSeeder content;
  private final SuperAdminGrant superAdmins;

  public DemoDataSeeder(
      DemoAccountSeeder accounts,
      DemoOrganizationSeeder organizations,
      DemoContentSeeder content,
      SuperAdminGrant superAdmins) {
    this.accounts = accounts;
    this.organizations = organizations;
    this.content = content;
    this.superAdmins = superAdmins;
  }

  @Override
  public void run(ApplicationArguments arguments) {
    if (accounts.alreadySeeded()) {
      LOG.info("Demo data already present; nothing to seed");
      return;
    }
    Map<String, UUID> userIds = accounts.createAccounts();
    Map<String, UUID> orgIds = organizations.createOrganizations(userIds);
    orgIds.forEach((org, orgId) ->
        content.createContent(
            orgId, idOf(userIds, org, Role.OWNER), idOf(userIds, org, Role.MEMBER)));
    superAdmins.grant(DemoAccounts.SUPER_ADMIN);
    LOG.warn(
        "Seeded demo data ({} accounts, {} orgs); demo credentials are public, dev only",
        userIds.size(),
        orgIds.size());
  }

  private static UUID idOf(Map<String, UUID> userIds, String org, Role role) {
    return DemoAccounts.ALL.stream()
        .filter(account -> org.equals(account.org()) && account.role() == role && !account.mfa())
        .map(account -> userIds.get(account.email()))
        .findFirst()
        .orElseThrow();
  }
}
