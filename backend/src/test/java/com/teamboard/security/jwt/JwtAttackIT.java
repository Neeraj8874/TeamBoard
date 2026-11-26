package com.teamboard.security.jwt;

import static com.teamboard.support.AuthTestClient.bearer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.test.web.servlet.MockMvc;

/** Every way of presenting a bad access token must end in the same generic 401. */
class JwtAttackIT extends AbstractIntegrationTest {

  private static final String ISSUER = "https://teamboard.local";
  private static final String AUDIENCE = "teamboard-api";

  @Autowired private MockMvc mockMvc;
  private AuthTestClient.Tokens session;
  private SignedJWT genuine;

  @BeforeEach
  void setUp() throws Exception {
    AuthTestClient client = new AuthTestClient(mockMvc);
    session = client.loginOk(client.registerVerifiedUser());
    genuine = SignedJWT.parse(session.accessToken());
  }

  @Test
  void shouldAcceptTheGenuineToken_withExpectedHeaderAndClaims() throws Exception {
    assertThat(genuine.getHeader().getKeyID()).isEqualTo(SIGNING_KEY.keyId());
    assertThat(genuine.getHeader().getType().getType()).isEqualTo("at+jwt");
    assertThat(genuine.getJWTClaimsSet().getClaims())
        .containsOnlyKeys("iss", "aud", "sub", "sid", "iat", "exp", "jti");

    expectAccepted(session.accessToken());
  }

  @Test
  void shouldReproduceTheGenuineToken_soForgeriesBelowDifferInOneAspectOnly() throws Exception {
    expectAccepted(forge(claims -> {}, SIGNING_KEY.keyId(), activePrivateKey(), "at+jwt"));
  }

  @Test
  void shouldReject_expiredToken() throws Exception {
    expectRejected(
        forge(
            claims ->
                claims
                    .issueTime(Date.from(Instant.now().minus(Duration.ofHours(1))))
                    .expirationTime(Date.from(Instant.now().minus(Duration.ofMinutes(5)))),
            SIGNING_KEY.keyId(),
            activePrivateKey(),
            "at+jwt"));
  }

  @Test
  void shouldReject_tamperedPayload() throws Exception {
    String[] parts = session.accessToken().split("\\.");
    String claimsJson =
        new JWTClaimsSet.Builder(genuine.getJWTClaimsSet())
            .subject(UUID.randomUUID().toString())
            .build()
            .toString();
    String tampered =
        parts[0]
            + "."
            + Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(claimsJson.getBytes(StandardCharsets.UTF_8))
            + "."
            + parts[2];

    expectRejected(tampered);
  }

  @Test
  void shouldReject_algNone() throws Exception {
    String unsigned = new PlainJWT(genuine.getJWTClaimsSet()).serialize();

    expectRejected(unsigned);
  }

  @Test
  void shouldReject_tokenSignedByAnotherKeyClaimingOurKid() throws Exception {
    KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    RSAPrivateKey attackerKey = (RSAPrivateKey) generator.generateKeyPair().getPrivate();

    expectRejected(forge(claims -> {}, SIGNING_KEY.keyId(), attackerKey, "at+jwt"));
  }

  @Test
  void shouldReject_unknownKid() throws Exception {
    expectRejected(forge(claims -> {}, "not-our-key", activePrivateKey(), "at+jwt"));
  }

  @Test
  void shouldReject_hmacTokenKeyedWithOurPublicKeyAlgorithmConfusion() throws Exception {
    byte[] publicKeyBytes = Files.readAllBytes(SIGNING_KEY.publicKey());
    SignedJWT confused =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.HS256)
                .keyID(SIGNING_KEY.keyId())
                .type(new JOSEObjectType("at+jwt"))
                .build(),
            genuine.getJWTClaimsSet());
    confused.sign(new MACSigner(publicKeyBytes));

    expectRejected(confused.serialize());
  }

  @Test
  void shouldReject_wrongIssuer() throws Exception {
    expectRejected(
        forge(
            claims -> claims.issuer("https://evil.example"),
            SIGNING_KEY.keyId(),
            activePrivateKey(),
            "at+jwt"));
  }

  @Test
  void shouldReject_wrongAudience() throws Exception {
    expectRejected(
        forge(
            claims -> claims.audience("another-api"),
            SIGNING_KEY.keyId(),
            activePrivateKey(),
            "at+jwt"));
  }

  @Test
  void shouldReject_missingSessionId() throws Exception {
    expectRejected(
        forge(
            claims -> claims.claim("sid", null),
            SIGNING_KEY.keyId(),
            activePrivateKey(),
            "at+jwt"));
  }

  @Test
  void shouldReject_tokensOfAnotherTypeSuchAsAFutureMfaPendingToken() throws Exception {
    expectRejected(forge(claims -> {}, SIGNING_KEY.keyId(), activePrivateKey(), "mfa-pending+jwt"));
    expectRejected(forge(claims -> {}, SIGNING_KEY.keyId(), activePrivateKey(), null));
  }

  @Test
  void shouldReject_revokedSessionsStillUnexpiredAccessToken() throws Exception {
    mockMvc
        .perform(bearer(delete("/api/sessions/current"), session.accessToken()))
        .andExpect(status().isNoContent());

    expectRejected(session.accessToken());
  }

  @Test
  void shouldIgnoreTokensInTheQueryString() throws Exception {
    mockMvc
        .perform(get("/api/users/me").param("access_token", session.accessToken()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void shouldReject_garbage() throws Exception {
    expectRejected("not-a-jwt");
  }

  private void expectAccepted(String token) throws Exception {
    mockMvc.perform(bearer(get("/api/users/me"), token)).andExpect(status().isOk());
  }

  private void expectRejected(String token) throws Exception {
    mockMvc
        .perform(bearer(get("/api/users/me"), token))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string("WWW-Authenticate", "Bearer realm=\"teamboard\""))
        .andExpect(jsonPath("$.type").value("urn:teamboard:problem:unauthenticated"))
        .andExpect(
            jsonPath("$.detail").value("Authentication is required to access this resource."));
  }

  // Nimbus' claims API is java.util.Date based.
  @SuppressWarnings("PMD.ReplaceJavaUtilDate")
  private String forge(
      Consumer<JWTClaimsSet.Builder> tweak, String keyId, RSAPrivateKey key, String type)
      throws Exception {
    JWTClaimsSet original = genuine.getJWTClaimsSet();
    JWTClaimsSet.Builder claims =
        new JWTClaimsSet.Builder()
            .issuer(ISSUER)
            .audience(AUDIENCE)
            .subject(original.getSubject())
            .claim("sid", original.getStringClaim("sid"))
            .issueTime(new Date())
            .expirationTime(Date.from(Instant.now().plus(Duration.ofMinutes(5))));
    tweak.accept(claims);
    JWSHeader.Builder header = new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(keyId);
    if (type != null) {
      header.type(new JOSEObjectType(type));
    }
    SignedJWT jwt = new SignedJWT(header.build(), claims.build());
    jwt.sign(new RSASSASigner(key));
    return jwt.serialize();
  }

  private static RSAPrivateKey activePrivateKey() throws Exception {
    try (InputStream in = Files.newInputStream(SIGNING_KEY.privateKey())) {
      return RsaKeyConverters.pkcs8().convert(in);
    }
  }
}
