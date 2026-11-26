package com.teamboard.security.oauth;

import com.teamboard.auth.application.oauth.OAuthIdentity;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * Turns one provider's user data into an {@link OAuthIdentity}. Adding a provider means adding its
 * configuration plus one implementation of this interface, nothing else (Open/Closed).
 *
 * <p>Contract for every implementation (Liskov): never returns {@code null}; the identity's subject
 * is the provider's stable, immutable user id (never the email or a renamable login); {@code
 * emailVerified} is {@code true} only if the provider explicitly vouches for the address; missing
 * mandatory data fails with {@link OAuth2AuthenticationException} and error code {@code
 * invalid_user_info_response}, which ends the sign-in like any other provider failure.
 */
public interface OAuthUserInfoExtractor {

  /** The registration id this extractor handles, e.g. {@code google}. */
  String provider();

  /**
   * @param request the provider request, with the access token, for extractors that need a further
   *     call (GitHub's verified emails)
   * @param user what Spring Security loaded from the user-info endpoint or ID token
   */
  OAuthIdentity extract(OAuth2UserRequest request, OAuth2User user);
}
