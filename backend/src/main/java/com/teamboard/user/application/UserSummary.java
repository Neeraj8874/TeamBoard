package com.teamboard.user.application;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * An account as the super-admin user list shows it: no credentials, no MFA secret.
 *
 * @param id identifier
 * @param email address
 * @param name display name
 * @param emailVerified whether the address is verified
 * @param mfaEnabled whether two-factor sign-in is on
 * @param superAdmin whether the account is a platform super-admin
 * @param lockedUntil end of a current lockout
 * @param createdAt registration time
 */
public record UserSummary(
    UUID id,
    String email,
    String name,
    boolean emailVerified,
    boolean mfaEnabled,
    boolean superAdmin,
    Optional<Instant> lockedUntil,
    Instant createdAt) {}
