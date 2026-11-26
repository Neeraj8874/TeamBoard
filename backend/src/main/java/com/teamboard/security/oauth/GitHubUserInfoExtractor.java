package com.teamboard.security.oauth;

import com.teamboard.auth.application.oauth.OAuthIdentity;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * GitHub (plain OAuth 2.0). The subject is the numeric account {@code id}: logins can be renamed
 * and reused, ids cannot. The {@code email} field of {@code /user} is only the public profile
 * address and says nothing about verification, so the verified primary address is read from {@code
 * /user/emails} (scope {@code user:email}). Without one, the identity has no verified email.
 */
@Component
public class GitHubUserInfoExtractor implements OAuthUserInfoExtractor {

  static final String PROVIDER = "github";
  private static final Duration TIMEOUT = Duration.ofSeconds(5);
  private static final ParameterizedTypeReference<List<Map<String, Object>>> EMAILS =
      new ParameterizedTypeReference<>() {};

  private final RestClient http;

  public GitHubUserInfoExtractor() {
    SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
    requests.setConnectTimeout(TIMEOUT);
    requests.setReadTimeout(TIMEOUT);
    this.http = RestClient.builder().requestFactory(requests).build();
  }

  @Override
  public String provider() {
    return PROVIDER;
  }

  @Override
  public OAuthIdentity extract(OAuth2UserRequest request, OAuth2User user) {
    Map<String, Object> attributes = user.getAttributes();
    Optional<String> verifiedEmail = verifiedPrimaryEmail(request);
    Object name = attributes.get("name") == null ? attributes.get("login") : attributes.get("name");
    return new OAuthIdentity(
        PROVIDER,
        UserInfoErrors.requireString(attributes.get("id"), "id"),
        verifiedEmail.orElse(null),
        verifiedEmail.isPresent(),
        UserInfoErrors.stringOrNull(name));
  }

  private Optional<String> verifiedPrimaryEmail(OAuth2UserRequest request) {
    String emailsUri =
        request.getClientRegistration().getProviderDetails().getUserInfoEndpoint().getUri()
            + "/emails";
    try {
      List<Map<String, Object>> emails =
          http.get()
              .uri(emailsUri)
              .header(
                  HttpHeaders.AUTHORIZATION, "Bearer " + request.getAccessToken().getTokenValue())
              .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
              .retrieve()
              .body(EMAILS);
      return emails == null ? Optional.empty() : primaryVerified(emails);
    } catch (RestClientException unavailable) {
      throw UserInfoErrors.invalid("GitHub email addresses are unavailable", unavailable);
    }
  }

  private static Optional<String> primaryVerified(List<Map<String, Object>> emails) {
    return emails.stream()
        .filter(email -> Boolean.TRUE.equals(email.get("primary")))
        .filter(email -> Boolean.TRUE.equals(email.get("verified")))
        .map(email -> UserInfoErrors.stringOrNull(email.get("email")))
        .filter(Objects::nonNull)
        .findFirst();
  }
}
