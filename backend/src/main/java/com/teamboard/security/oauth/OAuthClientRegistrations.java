package com.teamboard.security.oauth;

import com.teamboard.auth.application.oauth.OAuthProperties;
import com.teamboard.auth.application.oauth.OAuthProviders;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.stereotype.Component;

/**
 * The OAuth clients of this deployment, built from {@code teamboard.oauth.providers}. A provider
 * without a client id is simply absent, so the application runs (and the SPA hides the button)
 * without any OAuth app configured. Spring Security's well-known defaults supply the endpoints of
 * Google and GitHub; explicit endpoint properties override them.
 *
 * <p>Fails at startup for a configured provider that has no {@link OAuthUserInfoExtractor}.
 */
@Component
public class OAuthClientRegistrations implements ClientRegistrationRepository, OAuthProviders {

  static final String REDIRECT_URI = "{baseUrl}/login/oauth2/code/{registrationId}";

  /** Providers whose endpoints Spring Security knows; others must configure every endpoint. */
  private static final Map<String, CommonOAuth2Provider> WELL_KNOWN =
      Map.of(
          "google", CommonOAuth2Provider.GOOGLE,
          "github", CommonOAuth2Provider.GITHUB,
          "facebook", CommonOAuth2Provider.FACEBOOK,
          "okta", CommonOAuth2Provider.OKTA);

  private final Map<String, ClientRegistration> registrations;

  public OAuthClientRegistrations(
      OAuthProperties properties, IdentityResolvingUserServices userServices) {
    Map<String, ClientRegistration> built = new HashMap<>();
    properties
        .enabledProviders()
        .forEach((id, provider) -> built.put(id, build(id, provider, userServices)));
    this.registrations = Map.copyOf(built);
  }

  private static ClientRegistration build(
      String id, OAuthProperties.Provider provider, IdentityResolvingUserServices userServices) {
    if (!userServices.supports(id)) {
      throw new IllegalStateException("OAuth provider '" + id + "' has no OAuthUserInfoExtractor");
    }
    ClientRegistration.Builder builder =
        wellKnown(id).map(known -> known.getBuilder(id)).orElseGet(() -> generic(id));
    // The callback path is pinned: it is the one path the login chain accepts as a callback, and
    // the path the request cookie is scoped to.
    builder
        .clientId(provider.clientId())
        .clientSecret(provider.clientSecret())
        .redirectUri(REDIRECT_URI);
    applyOverrides(builder, provider);
    return builder.build();
  }

  private static Optional<CommonOAuth2Provider> wellKnown(String id) {
    return Optional.ofNullable(WELL_KNOWN.get(id));
  }

  private static ClientRegistration.Builder generic(String id) {
    return ClientRegistration.withRegistrationId(id)
        .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE);
  }

  private static void applyOverrides(
      ClientRegistration.Builder builder, OAuthProperties.Provider provider) {
    Optional.ofNullable(provider.authorizationUri()).ifPresent(builder::authorizationUri);
    Optional.ofNullable(provider.tokenUri()).ifPresent(builder::tokenUri);
    Optional.ofNullable(provider.userInfoUri()).ifPresent(builder::userInfoUri);
    Optional.ofNullable(provider.jwkSetUri()).ifPresent(builder::jwkSetUri);
    if (!provider.scopes().isEmpty()) {
      builder.scope(provider.scopes());
    }
  }

  @Override
  public ClientRegistration findByRegistrationId(String registrationId) {
    return registrations.get(registrationId);
  }

  @Override
  public List<String> enabled() {
    return registrations.keySet().stream().sorted().toList();
  }

  public boolean isEmpty() {
    return registrations.isEmpty();
  }
}
