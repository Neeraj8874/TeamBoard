package com.teamboard.seed.application;

import com.teamboard.membership.domain.Role;
import java.util.List;

/** Who the demo data consists of; documented in docs/LOCAL_DEVELOPMENT.md (Demo accounts). */
public final class DemoAccounts {

  public static final String ACME = "Acme Corp";
  public static final String GLOBEX = "Globex Inc";
  public static final String SUPER_ADMIN = "superadmin@teamboard.example.com";

  public static final List<Account> ALL =
      List.of(
          new Account("owner@acme.example.com", "Olivia Owner", ACME, Role.OWNER, false),
          new Account("admin@acme.example.com", "Adam Admin", ACME, Role.ADMIN, false),
          new Account("member@acme.example.com", "Mia Member", ACME, Role.MEMBER, false),
          new Account("viewer@acme.example.com", "Victor Viewer", ACME, Role.VIEWER, false),
          new Account("mfa@acme.example.com", "Morgan MFA", ACME, Role.MEMBER, true),
          new Account("owner@globex.example.com", "Grace Owner", GLOBEX, Role.OWNER, false),
          new Account("admin@globex.example.com", "Gus Admin", GLOBEX, Role.ADMIN, false),
          new Account("member@globex.example.com", "Gina Member", GLOBEX, Role.MEMBER, false),
          new Account("viewer@globex.example.com", "Glen Viewer", GLOBEX, Role.VIEWER, false),
          new Account(SUPER_ADMIN, "Sam Superadmin", null, null, false));

  private DemoAccounts() {}

  /** One demo account. {@code role} is its role in {@code org}; null org = no membership. */
  public record Account(String email, String name, String org, Role role, boolean mfa) {}
}
