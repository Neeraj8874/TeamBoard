package com.teamboard.security.oauth;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;

/**
 * Spring Security's user services (OAuth 2.0 user-info, OIDC ID token + user-info), followed by the
 * provider's {@link OAuthUserInfoExtractor}. Extraction happens here because some providers need
 * the access token for it, and the token is not kept after the callback.
 */
@Component
public class IdentityResolvingUserServices {

  private final Map<String, OAuthUserInfoExtractor> extractors;
  private final DefaultOAuth2UserService oauth2 = new DefaultOAuth2UserService();
  private final OidcUserService oidc = new OidcUserService();

  public IdentityResolvingUserServices(List<OAuthUserInfoExtractor> extractors) {
    this.extractors =
        extractors.stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    OAuthUserInfoExtractor::provider, Function.identity()));
  }

  /** Whether {@code provider} has an extractor; a configured provider without one cannot start. */
  public boolean supports(String provider) {
    return extractors.containsKey(provider);
  }

  public OAuth2UserService<OAuth2UserRequest, OAuth2User> oauth2UserService() {
    return request -> {
      OAuth2User user = oauth2.loadUser(request);
      return new IdentifiedOAuth2User(user, extractorFor(request).extract(request, user));
    };
  }

  public OAuth2UserService<OidcUserRequest, OidcUser> oidcUserService() {
    return request -> {
      OidcUser user = oidc.loadUser(request);
      return new IdentifiedOidcUser(user, extractorFor(request).extract(request, user));
    };
  }

  private OAuthUserInfoExtractor extractorFor(OAuth2UserRequest request) {
    String provider = request.getClientRegistration().getRegistrationId();
    OAuthUserInfoExtractor extractor = extractors.get(provider);
    if (extractor == null) {
      throw UserInfoErrors.invalid("No extractor for " + provider);
    }
    return extractor;
  }
}
