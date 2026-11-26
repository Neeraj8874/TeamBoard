package com.teamboard.auth.application.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class OAuthIdentityTest {

  @Test
  void shouldNormaliseTheEmail_andVouchOnlyForVerifiedOnes() {
    OAuthIdentity verified = new OAuthIdentity("google", "1", " Ann@Example.COM ", true, "Ann");
    OAuthIdentity unverified = new OAuthIdentity("google", "2", "bob@example.com", false, null);
    OAuthIdentity noEmail = new OAuthIdentity("github", "3", null, true, null);

    assertThat(verified.verifiedEmail()).hasValue("ann@example.com");
    assertThat(unverified.email()).hasValue("bob@example.com");
    assertThat(unverified.verifiedEmail()).isEmpty();
    assertThat(noEmail.verifiedEmail()).isEmpty();
  }

  @Test
  void shouldStripControlCharacters_andCapTheName() {
    OAuthIdentity identity =
        new OAuthIdentity("google", "1", null, false, " Eve\r\nAdmin\u0000 " + "x".repeat(200));

    assertThat(identity.name())
        .hasValueSatisfying(name -> {
          assertThat(name).doesNotContain("\r", "\n", "\u0000").startsWith("EveAdmin");
          assertThat(name).hasSize(100);
        });
    assertThat(new OAuthIdentity("google", "1", null, false, " \t ").name()).isEmpty();
  }

  @Test
  void shouldRejectInvalidProvidersAndSubjects() {
    assertThatThrownBy(() -> new OAuthIdentity("Google!", "1", null, false, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new OAuthIdentity("google", " ", null, false, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new OAuthIdentity("google", "1".repeat(256), null, false, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void shouldIdentifyByProviderAndSubject_andNeverLogTheEmail() {
    OAuthIdentity identity = new OAuthIdentity("google", "1", "ann@example.com", true, "Ann");

    assertThat(identity).isEqualTo(new OAuthIdentity("google", "1", null, false, null));
    assertThat(identity).hasSameHashCodeAs(new OAuthIdentity("google", "1", null, false, null));
    assertThat(identity).isNotEqualTo(new OAuthIdentity("github", "1", null, false, null));
    assertThat(identity.toString()).doesNotContain("ann", "Ann");
  }
}
