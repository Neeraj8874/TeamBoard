package com.teamboard.auth.api;

/**
 * @param enabled whether sign-in requires a second factor
 * @param backupCodesRemaining unused backup codes (0 when MFA is off)
 */
public record MfaStatusResponse(boolean enabled, int backupCodesRemaining) {}
