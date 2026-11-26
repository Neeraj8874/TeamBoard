package com.teamboard.admin.api;

import java.time.Instant;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * An account in the super-admin user list.
 *
 * @param id identifier
 * @param email address
 * @param name display name
 * @param emailVerified whether the address is verified
 * @param mfaEnabled whether two-factor sign-in is on
 * @param superAdmin whether the account is a super-admin (cannot be impersonated)
 * @param lockedUntil end of a current lockout, or null
 * @param createdAt registration time
 */
public record AdminUserResponse(
    UUID id,
    String email,
    String name,
    boolean emailVerified,
    boolean mfaEnabled,
    boolean superAdmin,
    @Nullable Instant lockedUntil,
    Instant createdAt) {}
