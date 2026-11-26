package com.teamboard.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class TokenCryptoTest {

  @Test
  void shouldGenerate256BitUrlSafeTokens() {
    String token = new SecureTokenGenerator().newToken();

    assertThat(token).hasSize(43).matches("^[A-Za-z0-9_-]+$");
  }

  @Test
  void shouldNeverRepeatTokens() {
    SecureTokenGenerator generator = new SecureTokenGenerator();
    Set<String> tokens = new HashSet<>();

    IntStream.range(0, 10_000).forEach(i -> tokens.add(generator.newToken()));

    assertThat(tokens).hasSize(10_000);
  }

  @Test
  void shouldHashToKnownSha256Hex() {
    assertThat(TokenHashing.sha256Hex("abc"))
        .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
  }

  @Test
  void shouldCompareDigestsExactly() {
    String digest = TokenHashing.sha256Hex("token");

    assertThat(TokenHashing.digestsMatch(digest, TokenHashing.sha256Hex("token"))).isTrue();
    assertThat(TokenHashing.digestsMatch(digest, TokenHashing.sha256Hex("tokem"))).isFalse();
  }
}
