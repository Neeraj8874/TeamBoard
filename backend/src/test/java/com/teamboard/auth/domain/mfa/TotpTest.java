package com.teamboard.auth.domain.mfa;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.common.crypto.Base32;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TotpTest {

  /** RFC 6238 appendix B, SHA-1 seed. */
  private static final String RFC_SECRET =
      Base32.encode("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

  /** The RFC's 8-digit values, truncated to the 6 digits we use (the same modulus applied). */
  @ParameterizedTest
  @CsvSource({
    "59, 287082",
    "1111111109, 081804",
    "1111111111, 050471",
    "1234567890, 005924",
    "2000000000, 279037",
    "20000000000, 353130"
  })
  void shouldMatchTheRfc6238TestVectors(long epochSeconds, String expected) {
    Instant at = Instant.ofEpochSecond(epochSeconds);

    assertThat(Totp.codeAt(Base32.decode(RFC_SECRET), Totp.stepAt(at))).isEqualTo(expected);
    assertThat(Totp.verify(RFC_SECRET, expected, at, OptionalLong.empty()))
        .hasValue(Totp.stepAt(at));
  }

  @Test
  void shouldAcceptOneStepOfDriftEitherSide_andNoMore() {
    Instant now = Instant.ofEpochSecond(1_700_000_000L);
    long step = Totp.stepAt(now);
    byte[] key = Base32.decode(RFC_SECRET);

    assertThat(Totp.verify(RFC_SECRET, Totp.codeAt(key, step - 1), now, OptionalLong.empty()))
        .hasValue(step - 1);
    assertThat(Totp.verify(RFC_SECRET, Totp.codeAt(key, step + 1), now, OptionalLong.empty()))
        .hasValue(step + 1);
    assertThat(Totp.verify(RFC_SECRET, Totp.codeAt(key, step + 2), now, OptionalLong.empty()))
        .isEmpty();
    assertThat(Totp.verify(RFC_SECRET, Totp.codeAt(key, step - 2), now, OptionalLong.empty()))
        .isEmpty();
  }

  @Test
  void shouldRejectTheLastUsedStep_andEveryEarlierOne() {
    Instant now = Instant.ofEpochSecond(1_700_000_000L);
    long step = Totp.stepAt(now);
    byte[] key = Base32.decode(RFC_SECRET);

    assertThat(Totp.verify(RFC_SECRET, Totp.codeAt(key, step), now, OptionalLong.of(step)))
        .isEmpty();
    assertThat(Totp.verify(RFC_SECRET, Totp.codeAt(key, step - 1), now, OptionalLong.of(step)))
        .isEmpty();
    assertThat(Totp.verify(RFC_SECRET, Totp.codeAt(key, step + 1), now, OptionalLong.of(step)))
        .hasValue(step + 1);
  }

  @Test
  void shouldRecogniseOnlySixDigitCodes() {
    assertThat(Totp.isCodeFormat("123 456")).isTrue();
    assertThat(Totp.isCodeFormat("12345")).isFalse();
    assertThat(Totp.isCodeFormat("ABCD-EFGH-JKMN-PQRS")).isFalse();
    assertThat(Totp.verify(RFC_SECRET, "12a456", Instant.now(), OptionalLong.empty())).isEmpty();
  }

  @Test
  void shouldGenerateRandom160BitSecrets_andAnAuthenticatorUri() {
    String secret = TotpSecret.generate(new SecureRandom());

    assertThat(Base32.decode(secret)).hasSize(20);
    assertThat(TotpSecret.generate(new SecureRandom())).isNotEqualTo(secret);
    assertThat(TotpSecret.otpauthUri("Team Board", "a+b@example.com", secret))
        .isEqualTo(
            "otpauth://totp/Team%20Board:a%2Bb%40example.com?secret="
                + secret
                + "&issuer=Team%20Board&algorithm=SHA1&digits=6&period=30");
  }
}
