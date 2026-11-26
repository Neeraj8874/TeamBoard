package com.teamboard.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Drives the browser half of OAuth sign-in like a browser would: follow the redirect to the
 * provider (here: read its parameters), come back to the callback with the request cookie, land on
 * the SPA with a one-time code and the handoff cookie, and exchange it.
 */
public final class OAuthTestClient {

  public static final String REQUEST_COOKIE = "tb_oauth_request";
  public static final String HANDOFF_COOKIE = "tb_oauth_handoff";

  private final MockMvc mockMvc;
  private final AuthTestClient auth;
  private final ObjectMapper json = new ObjectMapper();

  public OAuthTestClient(MockMvc mockMvc, AuthTestClient auth) {
    this.mockMvc = mockMvc;
    this.auth = auth;
  }

  /** The redirect to the provider: its query parameters and the browser-binding cookie. */
  public record Authorization(Map<String, String> parameters, Cookie requestCookie) {

    public String state() {
      return parameters.get("state");
    }

    public String nonce() {
      return parameters.getOrDefault("nonce", "");
    }
  }

  /** Where the callback sent the browser: the SPA URL and the handoff cookie, if any. */
  public record Landing(String location, Optional<Cookie> handoffCookie) {

    public Map<String, String> query() {
      return OAuthTestClient.query(location);
    }

    public String code() {
      return query().get("code");
    }
  }

  public Authorization start(String provider) throws Exception {
    MockHttpServletResponse response =
        mockMvc
            .perform(auth.withIp(get("/oauth2/authorization/" + provider)))
            .andReturn()
            .getResponse();
    return new Authorization(
        query(response.getRedirectedUrl()), response.getCookie(REQUEST_COOKIE));
  }

  /**
   * The provider redirecting back with {@code code}; {@code cookie} may be null (another browser).
   */
  public Landing callback(String provider, String code, String state, Cookie cookie)
      throws Exception {
    var request =
        auth.withIp(get("/login/oauth2/code/" + provider))
            .param("code", code)
            .param("state", state);
    if (cookie != null) {
      request.cookie(cookie);
    }
    MockHttpServletResponse response = mockMvc.perform(request).andReturn().getResponse();
    return new Landing(
        response.getRedirectedUrl(), Optional.ofNullable(response.getCookie(HANDOFF_COOKIE)));
  }

  /** A complete Google sign-in up to the SPA landing. */
  public Landing signInWithGoogle(FakeOAuthProvider provider, FakeOAuthProvider.GoogleUser user)
      throws Exception {
    Authorization authorization = start("google");
    String code = provider.grantGoogle(user, authorization.nonce());
    return callback("google", code, authorization.state(), authorization.requestCookie());
  }

  /** A complete GitHub sign-in up to the SPA landing. */
  public Landing signInWithGitHub(FakeOAuthProvider provider, FakeOAuthProvider.GitHubUser user)
      throws Exception {
    Authorization authorization = start("github");
    String code = provider.grantGitHub(user);
    return callback("github", code, authorization.state(), authorization.requestCookie());
  }

  /** The SPA's exchange call: allowed Origin, CSRF token, and the handoff cookie if given. */
  public ResultActions exchange(String code, Cookie handoffCookie) throws Exception {
    AuthTestClient.Csrf csrf = auth.csrf();
    var request =
        auth.withIp(post("/api/auth/oauth/exchange"))
            .header("Origin", AuthTestClient.ALLOWED_ORIGIN)
            .header("X-XSRF-TOKEN", csrf.headerValue())
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("code", code)));
    request.cookie(
        handoffCookie == null
            ? new Cookie[] {csrf.cookie()}
            : new Cookie[] {csrf.cookie(), handoffCookie});
    return mockMvc.perform(request);
  }

  /** Exchanges a landing's code with its cookie. */
  public ResultActions exchange(Landing landing) throws Exception {
    return exchange(landing.code(), landing.handoffCookie().orElseThrow());
  }

  static Map<String, String> query(String url) {
    Map<String, String> values = new HashMap<>();
    String rawQuery = URI.create(url).getRawQuery();
    if (rawQuery == null) {
      return values;
    }
    for (String pair : rawQuery.split("&")) {
      String[] parts = pair.split("=", 2);
      values.put(
          parts[0], parts.length == 2 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "");
    }
    return values;
  }
}
