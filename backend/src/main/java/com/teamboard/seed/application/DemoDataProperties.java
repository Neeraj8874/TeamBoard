package com.teamboard.seed.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Demo data for local development only (the seeder exists only in the {@code dev} profile).
 *
 * @param enabled whether to seed on start-up (idempotent: skipped when the demo accounts exist)
 * @param password the password of every demo account; public knowledge, never use it elsewhere
 * @param mfaSecret base32 TOTP secret of the MFA demo account, documented so it can be added to an
 *     authenticator app
 */
@Validated
@ConfigurationProperties("teamboard.seed")
public record DemoDataProperties(
    boolean enabled,
    @NotBlank @Size(min = 12) String password,
    @NotBlank @Pattern(regexp = "^[A-Z2-7]{32}$") String mfaSecret) {

  @Override
  public String toString() {
    return "DemoDataProperties[enabled=" + enabled + ", password=******, mfaSecret=******]";
  }
}
