package com.teamboard.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A minimal Google (OpenID Connect) and GitHub (OAuth 2.0) for integration tests: token endpoint,
 * signed ID tokens with a JWK set, user-info and GitHub's email list. A test grants a user to an
 * authorization code, then drives the real callback with that code. The provider records the PKCE
 * verifier it receives so tests can prove PKCE is used.
 */
public final class FakeOAuthProvider {

  public static final String GOOGLE_ISSUER = "https://accounts.google.com";
  public static final String GOOGLE_CLIENT_ID = "test-google-client";
  public static final String GITHUB_CLIENT_ID = "test-github-client";
  public static final String CLIENT_SECRET = "test-client-secret";

  private static final int KEY_AND_VALUE = 2;

  private final HttpServer server;
  private final RSAKey signingKey;
  private final ObjectMapper json = new ObjectMapper();
  private final Map<String, Map<String, Object>> idClaims = new ConcurrentHashMap<>();
  private final Map<String, Map<String, Object>> userInfo = new ConcurrentHashMap<>();
  private final Map<String, List<Map<String, Object>>> githubEmails = new ConcurrentHashMap<>();
  private final Map<String, String> verifiers = new ConcurrentHashMap<>();

  /** A Google account. */
  public record GoogleUser(String sub, String email, boolean emailVerified, String name) {}

  /** A GitHub account and its email list. */
  public record GitHubUser(long id, String login, String name, List<Map<String, Object>> emails) {}

  private FakeOAuthProvider() {
    try {
      signingKey = new RSAKeyGenerator(2048).keyID("fake-google-key").generate();
      server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
    server.createContext("/token", this::token);
    server.createContext(
        "/jwks",
        exchange -> respond(exchange, new JWKSet(signingKey.toPublicJWK()).toJSONObject()));
    server.createContext(
        "/userinfo", exchange -> respond(exchange, userInfo.get(bearer(exchange))));
    server.createContext(
        "/user/emails", exchange -> respond(exchange, githubEmails.get(bearer(exchange))));
    server.createContext("/user", exchange -> respond(exchange, userInfo.get(bearer(exchange))));
  }

  public static FakeOAuthProvider start() {
    FakeOAuthProvider provider = new FakeOAuthProvider();
    provider.server.start();
    return provider;
  }

  public String baseUrl() {
    return "http://127.0.0.1:" + server.getAddress().getPort();
  }

  /** Lets {@code user} sign in with the returned code; {@code nonce} must echo the request's. */
  public String grantGoogle(GoogleUser user, String nonce) {
    String code = UUID.randomUUID().toString();
    Map<String, Object> claims = new HashMap<>();
    claims.put("sub", user.sub());
    claims.put("email", user.email());
    claims.put("email_verified", user.emailVerified());
    claims.put("name", user.name());
    userInfo.put("at-" + code, Map.copyOf(claims));
    claims.put("nonce", nonce);
    idClaims.put(code, claims);
    return code;
  }

  /** Lets {@code user} sign in at GitHub with the returned code. */
  public String grantGitHub(GitHubUser user) {
    String code = UUID.randomUUID().toString();
    Map<String, Object> profile = new HashMap<>();
    profile.put("id", user.id());
    profile.put("login", user.login());
    profile.put("name", user.name());
    profile.put("email", null);
    userInfo.put("at-" + code, profile);
    githubEmails.put("at-" + code, user.emails());
    return code;
  }

  /** The PKCE {@code code_verifier} the application sent when redeeming {@code code}. */
  public Optional<String> codeVerifierFor(String code) {
    return Optional.ofNullable(verifiers.get(code));
  }

  private void token(HttpExchange exchange) throws IOException {
    Map<String, String> form =
        form(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
    String code = form.getOrDefault("code", "");
    Optional.ofNullable(form.get("code_verifier"))
        .ifPresent(verifier -> verifiers.put(code, verifier));
    Map<String, Object> body = new HashMap<>();
    body.put("access_token", "at-" + code);
    body.put("token_type", "Bearer");
    body.put("expires_in", 3600);
    Optional.ofNullable(idClaims.get(code))
        .ifPresent(claims -> body.put("id_token", idToken(claims)));
    respond(exchange, body);
  }

  private String idToken(Map<String, Object> claims) {
    Instant now = Instant.now();
    JWTClaimsSet.Builder builder =
        new JWTClaimsSet.Builder()
            .issuer(GOOGLE_ISSUER)
            .audience(GOOGLE_CLIENT_ID)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plusSeconds(300)));
    claims.forEach(builder::claim);
    SignedJWT jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signingKey.getKeyID()).build(),
            builder.build());
    try {
      jwt.sign(new RSASSASigner(signingKey));
    } catch (JOSEException e) {
      throw new IllegalStateException(e);
    }
    return jwt.serialize();
  }

  private void respond(HttpExchange exchange, Object body) throws IOException {
    byte[] bytes = json.writeValueAsBytes(body);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(body == null ? 401 : 200, bytes.length);
    exchange.getResponseBody().write(bytes);
    exchange.close();
  }

  private static String bearer(HttpExchange exchange) {
    String header = exchange.getRequestHeaders().getFirst("Authorization");
    return header == null ? "" : header.replaceFirst("(?i)^bearer ", "");
  }

  private static Map<String, String> form(String body) {
    Map<String, String> values = new HashMap<>();
    for (String pair : body.split("&")) {
      String[] parts = pair.split("=", 2);
      if (parts.length == KEY_AND_VALUE) {
        values.put(
            URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
            URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
      }
    }
    return values;
  }
}
