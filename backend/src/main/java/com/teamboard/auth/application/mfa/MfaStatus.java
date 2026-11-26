package com.teamboard.auth.application.mfa;

/**
 * @param enabled whether sign-in requires a second factor
 * @param backupCodesRemaining unused backup codes
 */
public record MfaStatus(boolean enabled, int backupCodesRemaining) {}
