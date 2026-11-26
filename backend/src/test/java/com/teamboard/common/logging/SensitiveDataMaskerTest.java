package com.teamboard.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SensitiveDataMaskerTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "password=hunter2hunter2 |hunter2hunter2",
        "{\"password\":\"hunter2hunter2\"} |hunter2hunter2",
        "refresh_token: abcDEF123456 |abcDEF123456",
        "apiKey=xyz987654 |xyz987654",
        "Authorization: Bearer abc.def.ghi |abc.def.ghi",
        "totp=123456 |123456",
        "GET /callback?state=s1&code=oneTimeCode42 |oneTimeCode42",
        "{\"mfaToken\":\"pendingTok3n\"} |pendingTok3n",
        "linkToken=linkTok3nValue |linkTok3nValue",
        "code_verifier=pkceVerifier99 |pkceVerifier99",
        "token eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiIxMjMifQ.c2lnbmF0dXJl here |c2lnbmF0dXJl",
      })
  void shouldRedactSecret(String input, String secret) {
    String masked = SensitiveDataMasker.mask(input.strip());

    assertThat(masked).doesNotContain(secret.strip()).contains(SensitiveDataMasker.REDACTED);
  }

  @Test
  void shouldKeepApiKeyPrefixButRedactSecretPart() {
    String masked = SensitiveDataMasker.mask("key tb_live_ab12cd_S3cr3tPart used");

    assertThat(masked).contains("tb_live_ab12cd_").doesNotContain("S3cr3tPart");
  }

  @Test
  void shouldLeaveOrdinaryTextUntouched() {
    String text = "User 42 created project 'Roadmap' with status code 201";

    assertThat(SensitiveDataMasker.mask(text)).isEqualTo(text);
  }

  @Test
  void shouldReturnNullForNullInput() {
    assertThat(SensitiveDataMasker.mask(null)).isNull();
  }
}
