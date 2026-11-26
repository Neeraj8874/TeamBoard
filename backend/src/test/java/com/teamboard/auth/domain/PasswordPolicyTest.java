package com.teamboard.auth.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.user.domain.EmailAddress;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTest {

  private static final EmailAddress OWNER = new EmailAddress("alice.smith@example.com");
  private final PasswordPolicy policy = new PasswordPolicy(12, Set.of("correcthorsebattery"));

  @Test
  void shouldAcceptLongUncommonPassphrase() {
    assertThatCode(() -> policy.check("violet-tram-orbit-91", OWNER)).doesNotThrowAnyException();
  }

  @Test
  void shouldRejectElevenCharacters() {
    assertThatThrownBy(() -> policy.check("abcdefghijk", OWNER))
        .isInstanceOf(WeakPasswordException.class)
        .hasMessageContaining("at least 12");
  }

  @Test
  void shouldCountCodePoints_notUtf16Units() {
    String twelveEmoji = "🔒".repeat(12);

    assertThatCode(() -> policy.check(twelveEmoji, OWNER)).doesNotThrowAnyException();
  }

  @Test
  void shouldRejectPasswordsLongerThanTheHashingCap() {
    assertThatThrownBy(() -> policy.check("x".repeat(PasswordPolicy.MAX_LENGTH + 1), OWNER))
        .isInstanceOf(WeakPasswordException.class)
        .hasMessageContaining("at most");
  }

  @ParameterizedTest
  @ValueSource(strings = {"correcthorsebattery", "CorrectHorseBattery"})
  void shouldRejectBlockListedPasswords_caseInsensitively(String password) {
    assertThatThrownBy(() -> policy.check(password, OWNER))
        .isInstanceOf(WeakPasswordException.class)
        .hasMessageContaining("too common");
  }

  @ParameterizedTest
  @ValueSource(strings = {"alice.smith-2026!", "ALICE.SMITH@example.com"})
  void shouldRejectPasswordsContainingTheEmail(String password) {
    assertThatThrownBy(() -> policy.check(password, OWNER))
        .isInstanceOf(WeakPasswordException.class)
        .hasMessageContaining("email");
  }

  @Test
  void shouldIgnoreVeryShortLocalParts_whichAppearInManyGoodPassphrases() {
    EmailAddress shortOwner = new EmailAddress("a@example.com");

    assertThatCode(() -> policy.check("violet-tram-orbit-91", shortOwner))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> policy.check("my a@example.com pass", shortOwner))
        .isInstanceOf(WeakPasswordException.class);
  }
}
