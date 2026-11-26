package com.teamboard.auth.application;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Sudo mode.
 *
 * @param window how long after a password check a session may perform sensitive actions (the spec:
 *     10 minutes); bounded so no deployment can make it meaningless
 */
@Validated
@ConfigurationProperties("teamboard.recent-auth")
public record RecentAuthenticationProperties(
    @NotNull @DurationMin(minutes = 1) @DurationMax(minutes = 30) Duration window) {}
