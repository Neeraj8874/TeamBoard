package com.teamboard.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.utility.MountableFile;

/**
 * Base class for {@code *IT} tests: real PostgreSQL 16 and Redis 7 in containers, started once per
 * JVM and shared by every integration test class (singleton-container pattern).
 *
 * <p>Postgres is initialised with the <em>same</em> role script docker-compose uses, so the
 * application connects as the non-owner {@code teamboard_app} role and RLS behaves exactly as in
 * production. An in-memory database would make RLS tests meaningless. Mailpit catches outgoing
 * email, so flows that depend on emailed links are tested end to end.
 */
// Abstract only so it is never run directly; it deliberately has no abstract methods.
@SuppressWarnings("PMD.AbstractClassWithoutAbstractMethod")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

  protected static final String APP_USER = "teamboard_app";
  protected static final String OWNER_USER = "teamboard_owner";
  protected static final String DATABASE = "teamboard";

  private static final int REDIS_PORT = 6379;
  private static final int MAILPIT_SMTP_PORT = 1025;
  private static final int MAILPIT_API_PORT = 8025;
  private static final String ROLE_SCRIPT = "../docker/postgres/init/01-create-roles.sh";
  private static final int EXECUTABLE = Integer.parseInt("755", 8);

  protected static final String APP_PASSWORD = randomSecret();
  protected static final String OWNER_PASSWORD = randomSecret();
  private static final String REDIS_PASSWORD = randomSecret();

  /** The key the application signs access tokens with; attack tests forge tokens with it. */
  protected static final GeneratedKeyMaterial.PemKeyPair SIGNING_KEY =
      GeneratedKeyMaterial.writeRsaKeyPair(createKeyDirectory(), "test-key-1");

  @SuppressWarnings("resource") // Singleton containers live for the whole JVM; Ryuk reaps them.
  protected static final PostgreSQLContainer<?> POSTGRES =
      new PostgreSQLContainer<>("postgres:16-alpine")
          .withDatabaseName(DATABASE)
          .withUsername("postgres")
          .withPassword(randomSecret())
          .withEnv("TEAMBOARD_DB_OWNER_USER", OWNER_USER)
          .withEnv("TEAMBOARD_DB_OWNER_PASSWORD", OWNER_PASSWORD)
          .withEnv("TEAMBOARD_DB_APP_USER", APP_USER)
          .withEnv("TEAMBOARD_DB_APP_PASSWORD", APP_PASSWORD)
          .withCopyFileToContainer(
              MountableFile.forHostPath(ROLE_SCRIPT, EXECUTABLE),
              "/docker-entrypoint-initdb.d/01-create-roles.sh");

  @SuppressWarnings("resource")
  private static final GenericContainer<?> REDIS =
      new GenericContainer<>("redis:7-alpine")
          .withCommand("redis-server", "--requirepass", REDIS_PASSWORD)
          .withExposedPorts(REDIS_PORT);

  @SuppressWarnings("resource")
  private static final GenericContainer<?> MAILPIT =
      new GenericContainer<>("axllent/mailpit:v1.34")
          .withExposedPorts(MAILPIT_SMTP_PORT, MAILPIT_API_PORT);

  /** Reads what the application emailed, through Mailpit's HTTP API. */
  protected static final MailpitClient MAILBOX;

  /** Google and GitHub stand-ins; OAuth sign-in is configured against them for every IT. */
  protected static final FakeOAuthProvider OAUTH_PROVIDER = FakeOAuthProvider.start();

  static {
    Startables.deepStart(POSTGRES, REDIS, MAILPIT).join();
    MAILBOX =
        new MailpitClient(
            "http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(MAILPIT_API_PORT));
  }

  @DynamicPropertySource
  static void registerInfrastructure(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", () -> APP_USER);
    registry.add("spring.datasource.password", () -> APP_PASSWORD);
    registry.add("spring.flyway.user", () -> OWNER_USER);
    registry.add("spring.flyway.password", () -> OWNER_PASSWORD);
    registry.add("spring.data.redis.host", REDIS::getHost);
    registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(REDIS_PORT));
    registry.add("spring.data.redis.password", () -> REDIS_PASSWORD);
    registry.add("spring.mail.host", MAILPIT::getHost);
    registry.add("spring.mail.port", () -> MAILPIT.getMappedPort(MAILPIT_SMTP_PORT));
    registry.add("teamboard.jwt.key-directory", () -> SIGNING_KEY.privateKey().getParent());
    registry.add("teamboard.jwt.active-key-id", SIGNING_KEY::keyId);
    registry.add(
        "teamboard.crypto.mfa-encryption-key", GeneratedKeyMaterial::randomAes256KeyBase64);
    registerOAuthProviders(registry);
  }

  private static void registerOAuthProviders(DynamicPropertyRegistry registry) {
    String base = OAUTH_PROVIDER.baseUrl();
    String google = "teamboard.oauth.providers.google.";
    registry.add(google + "client-id", () -> FakeOAuthProvider.GOOGLE_CLIENT_ID);
    registry.add(google + "client-secret", () -> FakeOAuthProvider.CLIENT_SECRET);
    registry.add(google + "authorization-uri", () -> base + "/authorize");
    registry.add(google + "token-uri", () -> base + "/token");
    registry.add(google + "user-info-uri", () -> base + "/userinfo");
    registry.add(google + "jwk-set-uri", () -> base + "/jwks");
    String github = "teamboard.oauth.providers.github.";
    registry.add(github + "client-id", () -> FakeOAuthProvider.GITHUB_CLIENT_ID);
    registry.add(github + "client-secret", () -> FakeOAuthProvider.CLIENT_SECRET);
    registry.add(github + "authorization-uri", () -> base + "/github/authorize");
    registry.add(github + "token-uri", () -> base + "/token");
    registry.add(github + "user-info-uri", () -> base + "/user");
  }

  private static String randomSecret() {
    return UUID.randomUUID().toString();
  }

  private static Path createKeyDirectory() {
    try {
      Path directory = Files.createTempDirectory("teamboard-test-keys");
      directory.toFile().deleteOnExit();
      return directory;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
