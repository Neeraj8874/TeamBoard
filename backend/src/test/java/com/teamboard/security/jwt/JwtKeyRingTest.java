package com.teamboard.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.jwk.JWK;
import com.teamboard.support.GeneratedKeyMaterial;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JwtKeyRingTest {

  @TempDir Path keys;

  @Test
  void shouldSignWithActiveKey_andVerifyWithActiveAndPrevious() {
    GeneratedKeyMaterial.writeRsaKeyPair(keys, "new");
    GeneratedKeyMaterial.writeRsaKeyPair(keys, "old");

    JwtKeyRing ring =
        JwtKeyRing.load(
            new JwtProperties("iss", "aud", Duration.ofMinutes(15), keys, "new", List.of("old")));

    assertThat(ring.signingKey().getKeyID()).isEqualTo("new");
    assertThat(ring.signingKey().isPrivate()).isTrue();
    assertThat(ring.verificationKeys().getKeys())
        .extracting(JWK::getKeyID)
        .containsExactly("new", "old");
    assertThat(ring.verificationKeys().getKeys()).noneMatch(JWK::isPrivate);
    assertThat(ring.toString()).doesNotContain("PRIVATE").contains("new");
  }
}
