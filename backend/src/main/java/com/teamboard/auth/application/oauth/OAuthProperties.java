package com.teamboard.auth.application.oauth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * OAuth sign-in settings.
 *
 * @param handoffTtl lifetime of the one-time code handed to the SPA (the spec: 60 seconds, which is
 *     also the upper bound)
 * @param linkTtl how long the user has to confirm a pending link with their password
 * @param frontendCallbackPath SPA route that receives {@code ?code=} or {@code ?error=}
 * @param providers per registration id; a provider is enabled when its client id is set
 */
@Validated
@ConfigurationProperties("teamboard.oauth")
public record OAuthProperties(
    @NotNull @DurationMin(seconds = 10) @DurationMax(seconds = 60) Duration handoffTtl,
    @NotNull @DurationMin(minutes = 1) @DurationMax(minutes = 15) Duration linkTtl,
    @NotBlank @Pattern(regexp = "^/[A-Za-z0-9/_-]*$") String frontendCallbackPath,
    @NotNull Map<String, @Valid Provider> providers) {

  public OAuthProperties {
    providers = providers == null ? Map.of() : Map.copyOf(providers);
  }

  /** Only providers with credentials. */
  public Map<String, Provider> enabledProviders() {
    return providers.entrySet().stream()
        .filter(entry -> entry.getValue().isEnabled())
        .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
  }

  @AssertTrue(message = "provider ids must be lower-case letters, digits and dashes")
  public boolean isProviderIdsValid() {
    return providers.keySet().stream().allMatch(id -> id.matches("^[a-z][a-z0-9-]{1,31}$"));
  }

  /**
   * One provider. For {@code google} and {@code github} Spring Security's defaults supply every
   * endpoint; the endpoint properties override them (or define a new provider).
   *
   * @param clientId OAuth client id; blank disables the provider
   * @param clientSecret OAuth client secret
   * @param authorizationUri authorization endpoint override
   * @param tokenUri token endpoint override
   * @param userInfoUri user-info endpoint override
   * @param jwkSetUri JWK set (ID token keys) override
   * @param scopes scope override
   */
  public record Provider(
      String clientId,
      String clientSecret,
      String authorizationUri,
      String tokenUri,
      String userInfoUri,
      String jwkSetUri,
      List<String> scopes) {

    public Provider {
      scopes = scopes == null ? List.of() : List.copyOf(scopes);
    }

    public boolean isEnabled() {
      return clientId != null && !clientId.isBlank();
    }

    @AssertTrue(message = "an enabled provider needs a client secret")
    public boolean isSecretPresentWhenEnabled() {
      return !isEnabled() || clientSecret != null && !clientSecret.isBlank();
    }

    @Override
    public String toString() {
      return "Provider[clientId=" + clientId + ", clientSecret=******]";
    }
  }
}
