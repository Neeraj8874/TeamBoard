package com.teamboard.security.oauth;

import com.teamboard.auth.application.oauth.OAuthIdentity;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/** An OpenID Connect principal plus its extracted identity; grants no authorities. */
final class IdentifiedOidcUser implements OidcUser, OAuthIdentified {

  private final OidcUser delegate;
  private final OAuthIdentity identity;

  IdentifiedOidcUser(OidcUser delegate, OAuthIdentity identity) {
    this.delegate = delegate;
    this.identity = identity;
  }

  @Override
  public OAuthIdentity identity() {
    return identity;
  }

  @Override
  public Map<String, Object> getClaims() {
    return delegate.getClaims();
  }

  @Override
  public OidcUserInfo getUserInfo() {
    return delegate.getUserInfo();
  }

  @Override
  public OidcIdToken getIdToken() {
    return delegate.getIdToken();
  }

  @Override
  public Map<String, Object> getAttributes() {
    return delegate.getAttributes();
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return List.of();
  }

  @Override
  public String getName() {
    return identity.provider() + ":" + identity.subject();
  }
}
