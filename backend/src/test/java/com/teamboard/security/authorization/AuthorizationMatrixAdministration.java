package com.teamboard.security.authorization;

import com.teamboard.membership.domain.Permission;
import com.teamboard.security.authorization.AuthorizationMatrix.Caller;
import com.teamboard.security.authorization.AuthorizationMatrix.Endpoint;
import com.teamboard.security.authorization.AuthorizationMatrix.Seed;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpMethod;

/** The administration rows of {@link AuthorizationMatrix}: members, invitations, keys, audit. */
final class AuthorizationMatrixAdministration {

  // Own copy, so this class never initialises AuthorizationMatrix (no static-init cycle).
  private static final Set<Caller> OWNER_ADMIN = EnumSet.of(Caller.OWNER, Caller.ADMIN);

  static final List<Endpoint> ENDPOINTS =
      List.of(
          new Endpoint(
              "change a member's role",
              HttpMethod.PATCH,
              "/api/orgs/{org}/members/{target}",
              Seed.TARGET_MEMBER,
              OWNER_ADMIN,
              200,
              Map.of("role", "VIEWER"),
              Permission.MEMBER_UPDATE_ROLE),
          new Endpoint(
              "remove a member",
              HttpMethod.DELETE,
              "/api/orgs/{org}/members/{target}",
              Seed.TARGET_MEMBER,
              OWNER_ADMIN,
              204,
              null,
              Permission.MEMBER_REMOVE),
          new Endpoint(
              "invite",
              HttpMethod.POST,
              "/api/orgs/{org}/invitations",
              Seed.NOTHING,
              OWNER_ADMIN,
              201,
              Map.of("email", "matrix-invitee@example.com", "role", "MEMBER"),
              Permission.MEMBER_INVITE),
          new Endpoint(
              "list invitations",
              HttpMethod.GET,
              "/api/orgs/{org}/invitations",
              Seed.NOTHING,
              OWNER_ADMIN,
              200,
              null,
              Permission.MEMBER_INVITE),
          new Endpoint(
              "read the audit log",
              HttpMethod.GET,
              "/api/orgs/{org}/audit-log",
              Seed.NOTHING,
              OWNER_ADMIN,
              200,
              null,
              Permission.AUDIT_READ),
          new Endpoint(
              "create an api key",
              HttpMethod.POST,
              "/api/orgs/{org}/api-keys",
              Seed.NOTHING,
              OWNER_ADMIN,
              201,
              Map.of("name", "matrix key", "scopes", List.of("org:read")),
              Permission.APIKEY_MANAGE),
          new Endpoint(
              "list api keys",
              HttpMethod.GET,
              "/api/orgs/{org}/api-keys",
              Seed.NOTHING,
              OWNER_ADMIN,
              200,
              null,
              Permission.APIKEY_MANAGE),
          new Endpoint(
              "revoke an api key",
              HttpMethod.DELETE,
              "/api/orgs/{org}/api-keys/{apikey}",
              Seed.API_KEY,
              OWNER_ADMIN,
              204,
              null,
              Permission.APIKEY_MANAGE),
          new Endpoint(
              "revoke an invitation",
              HttpMethod.DELETE,
              "/api/orgs/{org}/invitations/{invitation}",
              Seed.INVITATION,
              OWNER_ADMIN,
              204,
              null,
              Permission.MEMBER_INVITE));

  private AuthorizationMatrixAdministration() {}
}
