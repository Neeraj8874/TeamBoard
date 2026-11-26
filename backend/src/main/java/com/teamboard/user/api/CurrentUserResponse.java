package com.teamboard.user.api;

import java.util.UUID;

/**
 * The signed-in user.
 *
 * @param id user id
 * @param email email address
 * @param name display name
 * @param emailVerified whether the email address has been verified
 * @param hasPassword whether a password is set (accounts created through OAuth have none at first)
 * @param mfaEnabled whether sign-in requires a second factor
 * @param superAdmin whether the account is a platform super-admin (the UI shows the admin area; the
 *     server checks the flag itself on every admin request)
 */
public record CurrentUserResponse(
    UUID id,
    String email,
    String name,
    boolean emailVerified,
    boolean hasPassword,
    boolean mfaEnabled,
    boolean superAdmin) {}
