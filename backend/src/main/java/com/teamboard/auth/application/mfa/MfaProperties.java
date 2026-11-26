package com.teamboard.auth.application.mfa;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * TOTP settings.
 *
 * @param issuer name shown in authenticator apps; no colon (it separates issuer and account in the
 *     otpauth label)
 * @param challengeTtl lifetime of the {@code mfa_pending} token between password and code (the
 *     spec: 5 minutes, which is also the upper bound)
 */
@Validated
@ConfigurationProperties("teamboard.mfa")
public record MfaProperties(
    @NotBlank @Pattern(regexp = "^[^:]{1,40}$") String issuer,
    @NotNull @DurationMin(minutes = 1) @DurationMax(minutes = 5) Duration challengeTtl) {}
