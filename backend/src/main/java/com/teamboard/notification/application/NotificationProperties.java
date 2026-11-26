package com.teamboard.notification.application;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Outgoing email settings.
 *
 * @param fromAddress sender address of every email
 * @param frontendBaseUrl where links in emails point ({@code scheme://host[:port]}, no path); the
 *     {@code prod} profile requires https
 */
@Validated
@ConfigurationProperties("teamboard.notification")
public record NotificationProperties(
    @NotBlank @Email String fromAddress,
    @NotBlank @Pattern(regexp = "^https?://[A-Za-z0-9.-]+(:[0-9]{1,5})?$")
        String frontendBaseUrl) {}
