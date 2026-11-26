package com.teamboard.invitation.application;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param ttl how long an invitation link works (the spec: 72 hours)
 */
@Validated
@ConfigurationProperties("teamboard.invitation")
public record InvitationProperties(
    @NotNull @DurationMin(hours = 1) @DurationMax(days = 7) Duration ttl) {}
