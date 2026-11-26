package com.teamboard.security.oauth;

import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;

/** Factory for the authorized-client repository of the login chain. */
public final class OAuthAuthorizedClients {

  private OAuthAuthorizedClients() {}

  /** A repository that stores nothing; see {@link DiscardingAuthorizedClientRepository}. */
  public static OAuth2AuthorizedClientRepository discarding() {
    return new DiscardingAuthorizedClientRepository();
  }
}
