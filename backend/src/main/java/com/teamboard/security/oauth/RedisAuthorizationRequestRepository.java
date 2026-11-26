package com.teamboard.security.oauth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.common.crypto.SecureTokenGenerator;
import com.teamboard.common.crypto.TokenHashing;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;

/**
 * Keeps the pending authorization request (state, PKCE {@code code_verifier}, OIDC nonce) in Redis,
 * not in an HTTP session: every instance can finish a flow any instance started, and the API stays
 * sessionless. The request is bound to the browser that started it by a random HttpOnly cookie,
 * whose SHA-256 is the Redis key; without that cookie the callback finds nothing, which defeats
 * login CSRF (an attacker cannot make a victim's browser complete the attacker's flow).
 *
 * <p>Stored as plain JSON of strings, never Java-serialised, so the store cannot become a
 * deserialisation gadget. Single use: the callback removes it atomically (GETDEL).
 */
@Component
public class RedisAuthorizationRequestRepository
    implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

  static final String PREFIX = "tb:oauth-authz:";
  static final Duration TTL = Duration.ofMinutes(10);

  private final StringRedisTemplate redis;
  private final ObjectMapper json;
  private final SecureTokenGenerator generator;
  private final OAuthCookies cookies;

  public RedisAuthorizationRequestRepository(
      StringRedisTemplate redis,
      ObjectMapper json,
      SecureTokenGenerator generator,
      OAuthCookies cookies) {
    this.redis = redis;
    this.json = json;
    this.generator = generator;
    this.cookies = cookies;
  }

  @Override
  public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
    return binding(request)
        .flatMap(value -> Optional.ofNullable(redis.opsForValue().get(key(value))))
        .map(this::read)
        .orElse(null);
  }

  @Override
  public void saveAuthorizationRequest(
      OAuth2AuthorizationRequest authorizationRequest,
      HttpServletRequest request,
      HttpServletResponse response) {
    if (authorizationRequest == null) {
      removeAuthorizationRequest(request, response);
      return;
    }
    String binding = generator.newToken();
    redis.opsForValue().set(key(binding), write(authorizationRequest), TTL);
    response.addHeader(HttpHeaders.SET_COOKIE, cookies.authorizationRequest(binding, TTL));
  }

  @Override
  public OAuth2AuthorizationRequest removeAuthorizationRequest(
      HttpServletRequest request, HttpServletResponse response) {
    Optional<String> binding = binding(request);
    if (binding.isEmpty()) {
      return null;
    }
    response.addHeader(HttpHeaders.SET_COOKIE, cookies.authorizationRequest("", Duration.ZERO));
    return Optional.ofNullable(redis.opsForValue().getAndDelete(key(binding.get())))
        .map(this::read)
        .orElse(null);
  }

  private static Optional<String> binding(HttpServletRequest request) {
    Cookie[] all = request.getCookies();
    if (all == null) {
      return Optional.empty();
    }
    return Arrays.stream(all)
        .filter(cookie -> OAuthCookies.AUTHORIZATION_REQUEST_COOKIE.equals(cookie.getName()))
        .map(Cookie::getValue)
        .filter(value -> !value.isBlank())
        .findFirst();
  }

  private static String key(String binding) {
    return PREFIX + TokenHashing.sha256Hex(binding);
  }

  private String write(OAuth2AuthorizationRequest request) {
    try {
      return json.writeValueAsString(StoredRequest.of(request));
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Cannot store the authorization request", e);
    }
  }

  private OAuth2AuthorizationRequest read(String value) {
    try {
      return json.readValue(value, StoredRequest.class).toRequest();
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Corrupt authorization request", e);
    }
  }

  /** JSON shape. Every parameter and attribute Spring sets in this flow is a string. */
  record StoredRequest(
      String authorizationUri,
      String clientId,
      String redirectUri,
      Set<String> scopes,
      String state,
      Map<String, String> additionalParameters,
      Map<String, String> attributes,
      String authorizationRequestUri) {

    static StoredRequest of(OAuth2AuthorizationRequest request) {
      return new StoredRequest(
          request.getAuthorizationUri(),
          request.getClientId(),
          request.getRedirectUri(),
          Set.copyOf(request.getScopes()),
          request.getState(),
          strings(request.getAdditionalParameters()),
          strings(request.getAttributes()),
          request.getAuthorizationRequestUri());
    }

    OAuth2AuthorizationRequest toRequest() {
      return OAuth2AuthorizationRequest.authorizationCode()
          .authorizationUri(authorizationUri)
          .clientId(clientId)
          .redirectUri(redirectUri)
          .scopes(scopes)
          .state(state)
          .additionalParameters(Map.copyOf(additionalParameters))
          .attributes(Map.copyOf(attributes))
          .authorizationRequestUri(authorizationRequestUri)
          .build();
    }

    private static Map<String, String> strings(Map<String, Object> values) {
      return values.entrySet().stream()
          .collect(
              Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> asString(entry.getValue())));
    }

    private static String asString(Object value) {
      if (!(value instanceof String text)) {
        throw new IllegalStateException("Unexpected non-string authorization request value");
      }
      return text;
    }
  }
}
