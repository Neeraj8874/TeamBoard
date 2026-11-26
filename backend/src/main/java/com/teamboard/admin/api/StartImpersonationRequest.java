package com.teamboard.admin.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param reason why the super-admin needs to act as this user (e.g. a support ticket reference);
 *     required, and kept in the audit log
 */
public record StartImpersonationRequest(@NotBlank @Size(min = 10, max = 500) String reason) {}
