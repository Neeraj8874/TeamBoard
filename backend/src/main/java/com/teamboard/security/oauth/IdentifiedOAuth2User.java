package com.teamboard.security.oauth;

import com.teamboard.auth.application.oauth.OAuthIdentity;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * A plain OAuth 2.0 principal plus its extracted identity. Grants no authorities: it only lives for
 * the duration of the callback request, until the success handler has resolved the account.
 */
final class IdentifiedOAuth2User implements OAuth2User, OAuthIdentified {

  private final Map<String, Object> attributes;
  private final OAuthIdentity identity;

  IdentifiedOAuth2User(OAuth2User user, OAuthIdentity identity) {
    // Not Map.copyOf: providers send null values (GitHub's private "email"), which it rejects.
    this.attributes = Collections.unmodifiableMap(new HashMap<>(user.getAttributes()));
    this.identity = identity;
  }

  @Override
  public OAuthIdentity identity() {
    return identity;
  }

  @Override
  public Map<String, Object> getAttributes() {
    return attributes;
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
