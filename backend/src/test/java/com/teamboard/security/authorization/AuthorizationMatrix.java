package com.teamboard.security.authorization;

import com.teamboard.membership.domain.Permission;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.http.HttpMethod;

/**
 * The authorization matrix as data: every org-scoped endpoint and which roles may call it. Kept
 * apart from {@link AuthorizationMatrixIT} so the table reads like the one in AUTHORIZATION.md.
 *
 * <p>API-key callers expect: the OWNER's status when the key's scopes include the endpoint's
 * permission, else 403; API-key management never succeeds for a key (non-delegable, sudo mode).
 *
 * <p>Ownership transfer and org deletion are not listed: a successful call changes the roles that
 * every later case depends on. {@code OwnershipTransferIT} covers it per caller type.
 */
final class AuthorizationMatrix {

  static final Set<Caller> EVERY_ROLE =
      EnumSet.of(Caller.OWNER, Caller.ADMIN, Caller.MEMBER, Caller.VIEWER);
  static final Set<Caller> OWNER_ADMIN = EnumSet.of(Caller.OWNER, Caller.ADMIN);
  static final Set<Caller> EXCEPT_VIEWER = EnumSet.of(Caller.OWNER, Caller.ADMIN, Caller.MEMBER);

  /** The scope of the {@link Caller#API_KEY_UNSCOPED} key. */
  static final Permission UNSCOPED_KEY_SCOPE = Permission.ORG_READ;

  static final Map<String, Object> PROJECT_BODY =
      Map.of("name", "P", "description", "", "archived", false);
  static final Map<String, Object> TASK_UPDATE_BODY =
      Map.of("title", "T2", "description", "", "status", "DONE", "version", 0);

  /** Orgs, projects, tasks and comments. */
  static final List<Endpoint> CONTENT_ENDPOINTS =
      List.of(
          new Endpoint(
              "get org",
              HttpMethod.GET,
              "/api/orgs/{org}",
              Seed.NOTHING,
              EVERY_ROLE,
              200,
              null,
              Permission.ORG_READ),
          new Endpoint(
              "rename org",
              HttpMethod.PATCH,
              "/api/orgs/{org}",
              Seed.NOTHING,
              OWNER_ADMIN,
              200,
              Map.of("name", "Renamed"),
              Permission.ORG_UPDATE),
          new Endpoint(
              "my permissions",
              HttpMethod.GET,
              "/api/orgs/{org}/me/permissions",
              Seed.NOTHING,
              EVERY_ROLE,
              200,
              null,
              Permission.ORG_READ),
          new Endpoint(
              "list members",
              HttpMethod.GET,
              "/api/orgs/{org}/members",
              Seed.NOTHING,
              EVERY_ROLE,
              200,
              null,
              Permission.MEMBER_READ),
          new Endpoint(
              "create project",
              HttpMethod.POST,
              "/api/orgs/{org}/projects",
              Seed.NOTHING,
              OWNER_ADMIN,
              201,
              PROJECT_BODY,
              Permission.PROJECT_CREATE),
          new Endpoint(
              "list projects",
              HttpMethod.GET,
              "/api/orgs/{org}/projects",
              Seed.NOTHING,
              EVERY_ROLE,
              200,
              null,
              Permission.PROJECT_READ),
          new Endpoint(
              "get project",
              HttpMethod.GET,
              "/api/orgs/{org}/projects/{project}",
              Seed.PROJECT,
              EVERY_ROLE,
              200,
              null,
              Permission.PROJECT_READ),
          new Endpoint(
              "update project",
              HttpMethod.PATCH,
              "/api/orgs/{org}/projects/{project}",
              Seed.PROJECT,
              OWNER_ADMIN,
              200,
              PROJECT_BODY,
              Permission.PROJECT_UPDATE),
          new Endpoint(
              "delete project",
              HttpMethod.DELETE,
              "/api/orgs/{org}/projects/{project}",
              Seed.PROJECT,
              OWNER_ADMIN,
              204,
              null,
              Permission.PROJECT_DELETE),
          new Endpoint(
              "create task",
              HttpMethod.POST,
              "/api/orgs/{org}/projects/{project}/tasks",
              Seed.PROJECT,
              EXCEPT_VIEWER,
              201,
              Map.of("title", "T", "description", ""),
              Permission.TASK_CREATE),
          new Endpoint(
              "list tasks",
              HttpMethod.GET,
              "/api/orgs/{org}/projects/{project}/tasks",
              Seed.PROJECT,
              EVERY_ROLE,
              200,
              null,
              Permission.TASK_READ),
          new Endpoint(
              "get task",
              HttpMethod.GET,
              "/api/orgs/{org}/tasks/{task}",
              Seed.TASK_BY_OWNER,
              EVERY_ROLE,
              200,
              null,
              Permission.TASK_READ),
          new Endpoint(
              "update someone else's task",
              HttpMethod.PUT,
              "/api/orgs/{org}/tasks/{task}",
              Seed.TASK_BY_OWNER,
              OWNER_ADMIN,
              200,
              TASK_UPDATE_BODY,
              Permission.TASK_UPDATE),
          new Endpoint(
              "update a member's own task",
              HttpMethod.PUT,
              "/api/orgs/{org}/tasks/{task}",
              Seed.TASK_BY_MEMBER,
              EXCEPT_VIEWER,
              200,
              TASK_UPDATE_BODY,
              Permission.TASK_UPDATE),
          new Endpoint(
              "delete someone else's task",
              HttpMethod.DELETE,
              "/api/orgs/{org}/tasks/{task}",
              Seed.TASK_BY_OWNER,
              OWNER_ADMIN,
              204,
              null,
              Permission.TASK_DELETE),
          new Endpoint(
              "delete a member's own task",
              HttpMethod.DELETE,
              "/api/orgs/{org}/tasks/{task}",
              Seed.TASK_BY_MEMBER,
              EXCEPT_VIEWER,
              204,
              null,
              Permission.TASK_DELETE),
          new Endpoint(
              "add comment",
              HttpMethod.POST,
              "/api/orgs/{org}/tasks/{task}/comments",
              Seed.TASK_BY_OWNER,
              EXCEPT_VIEWER,
              201,
              Map.of("body", "hi"),
              Permission.COMMENT_CREATE),
          new Endpoint(
              "list comments",
              HttpMethod.GET,
              "/api/orgs/{org}/tasks/{task}/comments",
              Seed.TASK_BY_OWNER,
              EVERY_ROLE,
              200,
              null,
              Permission.TASK_READ),
          new Endpoint(
              "delete someone else's comment",
              HttpMethod.DELETE,
              "/api/orgs/{org}/comments/{comment}",
              Seed.COMMENT_BY_OWNER,
              OWNER_ADMIN,
              204,
              null,
              Permission.COMMENT_DELETE_ANY),
          new Endpoint(
              "delete a member's own comment",
              HttpMethod.DELETE,
              "/api/orgs/{org}/comments/{comment}",
              Seed.COMMENT_BY_MEMBER,
              EXCEPT_VIEWER,
              204,
              null,
              Permission.COMMENT_DELETE_ANY));

  /** Every endpoint of the matrix: content first, then administration. */
  static final List<Endpoint> ENDPOINTS =
      Stream.concat(
              CONTENT_ENDPOINTS.stream(), AuthorizationMatrixAdministration.ENDPOINTS.stream())
          .toList();

  enum Caller {
    OWNER,
    ADMIN,
    MEMBER,
    VIEWER,
    NON_MEMBER,
    ANONYMOUS,
    /** An API key of the org, made by the OWNER, holding every delegable scope. */
    API_KEY_SCOPED,
    /** An API key of the org, made by the OWNER, holding only {@code org:read}. */
    API_KEY_UNSCOPED;

    boolean isApiKey() {
      return this == API_KEY_SCOPED || this == API_KEY_UNSCOPED;
    }
  }

  /** What a case needs to exist before the request, and who created it. */
  enum Seed {
    NOTHING,
    PROJECT,
    TASK_BY_OWNER,
    TASK_BY_MEMBER,
    COMMENT_BY_OWNER,
    COMMENT_BY_MEMBER,
    /** A fresh MEMBER to act on, as {@code {target}}. */
    TARGET_MEMBER,
    /** A pending MEMBER invitation sent by the owner, as {@code {invitation}}. */
    INVITATION,
    /** An active API key of the org, as {@code {apikey}}. */
    API_KEY
  }

  /**
   * One endpoint under test.
   *
   * @param name readable name
   * @param method HTTP method
   * @param path path template
   * @param seed resources to create first
   * @param allowed roles that succeed
   * @param success the success status
   * @param body request body, or null
   * @param permission the permission an API key needs in its scopes (keys act as the OWNER here)
   */
  record Endpoint(
      String name,
      HttpMethod method,
      String path,
      Seed seed,
      Set<Caller> allowed,
      int success,
      Map<String, Object> body,
      Permission permission) {}

  private AuthorizationMatrix() {}
}
