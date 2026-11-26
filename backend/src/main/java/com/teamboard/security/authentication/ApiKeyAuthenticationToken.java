package com.teamboard.security.authentication;

import java.util.List;
import java.util.Optional;
import org.springframework.security.authentication.AbstractAuthenticationToken;

/**
 * An API-key authentication: before verification it holds only the presented value; after, the
 * {@link ApiKeyPrincipal} and no credentials. Holds no authorities: scopes are enforced by
 * {@code @RequirePermission}, like roles.
 *
 * <p>{@link #getName()} is deliberately <em>not</em> a user id, so nothing that treats the
 * principal name as the signed-in user (such as the {@code app.current_user_id} RLS setting) can
 * mistake a key for its creator.
 */
public final class ApiKeyAuthenticationToken extends AbstractAuthenticationToken {

  private static final long serialVersionUID = 1L;
  private static final String NAME_PREFIX = "api-key:";

  private final String presentedKey;
  private final ApiKeyPrincipal principal;

  private ApiKeyAuthenticationToken(String presentedKey, ApiKeyPrincipal principal) {
    super(List.of());
    this.presentedKey = presentedKey;
    this.principal = principal;
    setAuthenticated(principal != null);
  }

  /** A presented, not yet verified key. */
  public static ApiKeyAuthenticationToken unverified(String presentedKey) {
    return new ApiKeyAuthenticationToken(presentedKey, null);
  }

  /** A verified key; the secret is dropped. */
  public static ApiKeyAuthenticationToken verified(ApiKeyPrincipal principal) {
    return new ApiKeyAuthenticationToken(null, principal);
  }

  /** The value to verify; empty once verified. */
  public Optional<String> presentedKey() {
    return Optional.ofNullable(presentedKey);
  }

  /** The verified key; empty before verification. */
  public Optional<ApiKeyPrincipal> apiKey() {
    return Optional.ofNullable(principal);
  }

  @Override
  public Object getPrincipal() {
    return principal == null ? NAME_PREFIX + "unverified" : principal;
  }

  /** The secret is never exposed through the token. */
  @Override
  public Object getCredentials() {
    return "";
  }

  @Override
  public String getName() {
    return principal == null ? NAME_PREFIX + "unverified" : NAME_PREFIX + principal.keyId();
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof ApiKeyAuthenticationToken that
        && super.equals(that)
        && apiKey().equals(that.apiKey());
  }

  @Override
  public int hashCode() {
    return 31 * super.hashCode() + apiKey().hashCode();
  }
}
