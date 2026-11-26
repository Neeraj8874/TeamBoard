package com.teamboard.security.authorization;

import com.teamboard.common.tenant.TenantContext;
import com.teamboard.membership.application.MembershipLookup;
import com.teamboard.membership.application.OrgNotFoundException;
import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.Role;
import com.teamboard.security.authentication.ApiKeyPrincipal;
import com.teamboard.security.authentication.AuthenticatedUser;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.UUID;
import java.util.function.Supplier;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;

/**
 * Decides {@link RequirePermission}: resolves the caller's role in the path's org from the database
 * (cached), checks the permission, and on success binds the tenant ({@link TenantContext}) and the
 * {@link Actor} for the rest of the request.
 *
 * <p>Order of outcomes: not authenticated → deny (401 via the entry point); not a member, or an API
 * key of another org → {@link OrgNotFoundException} (404: other tenants' orgs are invisible);
 * member or key without the permission → deny (403).
 *
 * <p>An API key acts as its creator, narrowed to its scopes ({@link Actor#forApiKey}): the
 * creator's role is resolved here exactly like a user's, so demoting or removing the creator takes
 * effect on the key's very next request.
 */
public class PermissionAuthorizationManager implements AuthorizationManager<MethodInvocation> {

  static final String ORG_ID_PARAMETER = "orgId";

  private final Supplier<MembershipLookup> memberships;

  /**
   * @param memberships resolved lazily: method-security advisors are created before the data layer
   */
  public PermissionAuthorizationManager(Supplier<MembershipLookup> memberships) {
    this.memberships = memberships;
  }

  @Override
  public AuthorizationResult authorize(
      Supplier<Authentication> authentication, MethodInvocation invocation) {
    Object principal = authentication.get().getPrincipal();
    if (!(principal instanceof AuthenticatedUser) && !(principal instanceof ApiKeyPrincipal)) {
      return new AuthorizationDecision(false);
    }
    UUID orgId = orgIdOf(invocation);
    Actor actor = actorOf(principal, orgId);
    boolean granted = Arrays.stream(required(invocation).value()).anyMatch(actor::has);
    if (granted) {
      TenantContext.set(orgId);
      CurrentActor.set(actor);
    }
    return new AuthorizationDecision(granted);
  }

  /**
   * The caller (a user or an API key) as an {@link Actor} of {@code orgId}.
   *
   * @throws OrgNotFoundException if the caller has no standing in the org: a user who is not a
   *     member, or an API key of another org (or whose creator has left)
   */
  private Actor actorOf(Object principal, UUID orgId) {
    if (principal instanceof ApiKeyPrincipal key) {
      if (!key.orgId().equals(orgId)) {
        throw new OrgNotFoundException();
      }
      Role creatorRole = roleIn(orgId, key.createdBy());
      return Actor.forApiKey(orgId, key.createdBy(), creatorRole, key.scopes());
    }
    UUID userId = ((AuthenticatedUser) principal).userId();
    return new Actor(orgId, userId, roleIn(orgId, userId));
  }

  private Role roleIn(UUID orgId, UUID userId) {
    return memberships.get().roleOf(orgId, userId).orElseThrow(OrgNotFoundException::new);
  }

  /** Still abstract in Spring Security 6.5 although deprecated; delegates to {@link #authorize}. */
  @Override
  @SuppressWarnings("deprecation")
  public AuthorizationDecision check(
      Supplier<Authentication> authentication, MethodInvocation invocation) {
    return (AuthorizationDecision) authorize(authentication, invocation);
  }

  private static RequirePermission required(MethodInvocation invocation) {
    RequirePermission annotation =
        AnnotationUtils.findAnnotation(invocation.getMethod(), RequirePermission.class);
    if (annotation == null) {
      throw new IllegalStateException(
          "Invoked without @RequirePermission: " + invocation.getMethod());
    }
    return annotation;
  }

  /** The {@code UUID orgId} argument; its absence is a programming error, so fail closed. */
  static UUID orgIdOf(MethodInvocation invocation) {
    Method method = invocation.getMethod();
    Parameter[] parameters = method.getParameters();
    for (int i = 0; i < parameters.length; i++) {
      if (ORG_ID_PARAMETER.equals(parameters[i].getName())
          && invocation.getArguments()[i] instanceof UUID orgId) {
        return orgId;
      }
    }
    throw new IllegalStateException("@RequirePermission method lacks a UUID orgId: " + method);
  }
}
