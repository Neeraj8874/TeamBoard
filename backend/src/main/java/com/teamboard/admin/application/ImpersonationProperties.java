package com.teamboard.admin.application;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param ttl lifetime of an impersonation token; the spec caps impersonation at 30 minutes, and
 *     there is no refresh: a longer impersonation needs a new start (and a new reason)
 */
@Validated
@ConfigurationProperties("teamboard.impersonation")
public record ImpersonationProperties(
    @NotNull @DurationMin(minutes = 1) @DurationMax(minutes = 30) Duration ttl) {}
