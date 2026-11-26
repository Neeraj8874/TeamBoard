package com.teamboard.security.authentication;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;

/** An authenticated request carrying a validated access token. Holds no authorities by design. */
public final class AuthenticatedUserToken extends AbstractAuthenticationToken {

  private static final long serialVersionUID = 1L;

  private final AuthenticatedUser principal;
  private final Jwt token;

  public AuthenticatedUserToken(AuthenticatedUser principal, Jwt token) {
    super(List.of());
    this.principal = principal;
    this.token = token;
    setAuthenticated(true);
  }

  @Override
  public AuthenticatedUser getPrincipal() {
    return principal;
  }

  /**
   * The super-admin impersonating {@link #getPrincipal()}, from the token's RFC 8693 {@code act}
   * claim; empty for an ordinary sign-in. The claim was validated with the token (see {@code
   * ImpersonatorSessionValidator}), so a malformed value cannot get this far.
   */
  public Optional<UUID> impersonatorId() {
    return ImpersonationClaims.impersonatorId(token);
  }

  public boolean isImpersonation() {
    return impersonatorId().isPresent();
  }

  /** The validated token; it is the credential, so it is not exposed via {@code getCredentials}. */
  public Jwt token() {
    return token;
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  @Override
  public String getName() {
    return principal.userId().toString();
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof AuthenticatedUserToken that
        && super.equals(that)
        && principal.equals(that.principal);
  }

  @Override
  public int hashCode() {
    return 31 * super.hashCode() + principal.hashCode();
  }
}
