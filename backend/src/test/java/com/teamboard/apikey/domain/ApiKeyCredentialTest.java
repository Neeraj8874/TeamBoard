package com.teamboard.apikey.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.apikey.application.ApiKeyGenerator;
import com.teamboard.common.crypto.TokenHashing;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ApiKeyCredentialTest {

  private static final String PREFIX = "abcdefgh2345";
  private static final String SECRET = "a".repeat(ApiKeyCredential.SECRET_LENGTH);

  @Test
  void shouldRoundTrip_throughItsValue() {
    ApiKeyCredential credential = new ApiKeyCredential(PREFIX, SECRET);

    assertThat(credential.value()).isEqualTo("tb_live_" + PREFIX + "_" + SECRET);
    assertThat(ApiKeyCredential.parse(credential.value())).contains(credential);
  }

  @Test
  void shouldHashTheWholeKey_withSha256() {
    ApiKeyCredential credential = new ApiKeyCredential(PREFIX, SECRET);

    assertThat(credential.hash()).isEqualTo(TokenHashing.sha256Hex(credential.value()));
    assertThat(credential.hash())
        .hasSize(64)
        .isNotEqualTo(new ApiKeyCredential(PREFIX, "b" + SECRET.substring(1)).hash());
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(
      strings = {
        "",
        "tb_live_",
        "tb_test_abcdefgh2345_aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        "tb_live_ABCDEFGH2345_aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        "tb_live_abcdefgh2345_aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        "tb_live_abcdefgh2345_aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa ",
        "tb_live_abcdefgh2189_aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        " tb_live_abcdefgh2345_aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
      })
  void shouldRejectAnythingButTheExactFormat(String presented) {
    assertThat(ApiKeyCredential.parse(presented)).isEmpty();
  }

  @Test
  void shouldRefuseMalformedParts() {
    assertThatThrownBy(() -> new ApiKeyCredential("short", SECRET))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void shouldNeverPrintTheSecret() {
    assertThat(new ApiKeyCredential(PREFIX, SECRET).toString())
        .contains(PREFIX)
        .doesNotContain(SECRET);
  }

  @Test
  void shouldGenerateWellFormedDistinctKeys() {
    ApiKeyGenerator generator = new ApiKeyGenerator();
    Set<String> values = new HashSet<>();

    IntStream.range(0, 200)
        .mapToObj(i -> generator.newCredential())
        .forEach(credential -> {
          assertThat(ApiKeyCredential.parse(credential.value())).contains(credential);
          values.add(credential.value());
        });

    assertThat(values).hasSize(200);
  }
}
