package com.teamboard.apikey.domain;

import com.teamboard.membership.domain.Permission;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Which permissions an API key may carry (ADR-0021).
 *
 * <ul>
 *   <li>Only permissions the creator holds in the org right now: a key never grants more than the
 *       person who made it.
 *   <li>Never the {@link #NON_DELEGABLE} ones: a key must not mint further credentials, delete the
 *       org or give it away. Those actions also require sudo mode, which a key cannot satisfy, so
 *       the scope would be useless anyway; refusing it up front keeps the stored scopes honest.
 * </ul>
 */
public final class ApiKeyScopes {

  /** Permissions no API key can hold, whoever creates it. */
  public static final Set<Permission> NON_DELEGABLE =
      Set.copyOf(
          EnumSet.of(
              Permission.APIKEY_MANAGE, Permission.ORG_DELETE, Permission.ORG_TRANSFER_OWNERSHIP));

  private ApiKeyScopes() {}

  /**
   * Parses scope codes ({@code task:read}).
   *
   * @throws InvalidApiKeyScopeException if a code is unknown, the list is empty, or a scope is
   *     non-delegable
   */
  public static Set<Permission> parse(Collection<String> codes) {
    if (codes.isEmpty()) {
      throw new InvalidApiKeyScopeException();
    }
    Set<Permission> scopes = EnumSet.noneOf(Permission.class);
    for (String code : codes) {
      scopes.add(Permission.fromCode(code).orElseThrow(InvalidApiKeyScopeException::new));
    }
    if (scopes.stream().anyMatch(NON_DELEGABLE::contains)) {
      throw new InvalidApiKeyScopeException();
    }
    return Set.copyOf(scopes);
  }

  /** A violation if {@code scopes} include anything the creator does not hold. */
  public static Optional<ApiKeyScopeNotHeldException> checkHeldBy(
      Set<Permission> scopes, Set<Permission> creatorPermissions) {
    return creatorPermissions.containsAll(scopes)
        ? Optional.empty()
        : Optional.of(new ApiKeyScopeNotHeldException());
  }
}
