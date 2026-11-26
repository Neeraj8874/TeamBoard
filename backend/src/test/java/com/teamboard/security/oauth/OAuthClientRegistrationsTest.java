package com.teamboard.security.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.auth.application.oauth.OAuthProperties;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.registration.ClientRegistration;

class OAuthClientRegistrationsTest {

  private static final IdentityResolvingUserServices EXTRACTORS =
      new IdentityResolvingUserServices(
          List.of(new GoogleUserInfoExtractor(), new GitHubUserInfoExtractor()));

  @Test
  void shouldEnableNothing_withoutClientIds() {
    OAuthClientRegistrations registrations =
        new OAuthClientRegistrations(
            properties(Map.of("google", provider("", null), "github", provider(null, null))),
            EXTRACTORS);

    assertThat(registrations.isEmpty()).isTrue();
    assertThat(registrations.enabled()).isEmpty();
    assertThat(registrations.findByRegistrationId("google")).isNull();
  }

  @Test
  void shouldUseSpringsGoogleDefaults_withOverridesAndSortedIds() {
    OAuthProperties.Provider google =
        new OAuthProperties.Provider(
            "id", "secret", null, "https://idp.test/token", null, null, List.of());
    OAuthClientRegistrations registrations =
        new OAuthClientRegistrations(
            properties(Map.of("google", google, "github", provider("gh", "s"))), EXTRACTORS);

    ClientRegistration registration = registrations.findByRegistrationId("google");
    assertThat(registrations.enabled()).containsExactly("github", "google");
    assertThat(registration.getProviderDetails().getTokenUri()).isEqualTo("https://idp.test/token");
    assertThat(registration.getProviderDetails().getAuthorizationUri())
        .startsWith("https://accounts.google.com/");
    assertThat(registration.getScopes()).contains("openid", "email");
    assertThat(registration.getRedirectUri()).isEqualTo(OAuthClientRegistrations.REDIRECT_URI);
  }

  @Test
  void shouldRefuseToStart_withAProviderThatHasNoExtractor() {
    OAuthProperties config = properties(Map.of("gitlab", provider("id", "secret")));

    assertThatThrownBy(() -> new OAuthClientRegistrations(config, EXTRACTORS))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("gitlab");
  }

  @Test
  void shouldRequireASecret_forAnEnabledProvider() {
    assertThat(provider("id", "").isSecretPresentWhenEnabled()).isFalse();
    assertThat(provider("", "").isSecretPresentWhenEnabled()).isTrue();
    assertThat(provider("id", "s").toString()).doesNotContain("s]").contains("******");
  }

  private static OAuthProperties.Provider provider(String clientId, String secret) {
    return new OAuthProperties.Provider(clientId, secret, null, null, null, null, null);
  }

  private static OAuthProperties properties(Map<String, OAuthProperties.Provider> providers) {
    return new OAuthProperties(
        Duration.ofSeconds(60), Duration.ofMinutes(10), "/oauth/callback", providers);
  }
}
