package com.teamboard.user.application;

import java.util.UUID;

/**
 * Read model of a user for the API: no password hash, no lockout state.
 *
 * @param id user id
 * @param email normalised email address
 * @param name display name
 * @param emailVerified whether the email address has been verified
 * @param hasPassword whether the account can sign in (and re-authenticate) with a password
 * @param mfaEnabled whether sign-in requires a TOTP or backup code
 * @param superAdmin whether the account is a platform super-admin (the UI shows the admin area; the
 *     server checks the flag itself on every admin request)
 */
public record UserProfile(
    UUID id,
    String email,
    String name,
    boolean emailVerified,
    boolean hasPassword,
    boolean mfaEnabled,
    boolean superAdmin) {}
