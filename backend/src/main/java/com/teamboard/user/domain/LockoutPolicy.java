package com.teamboard.user.domain;

import java.time.Duration;

/**
 * When repeated password failures lock an account, and for how long.
 *
 * @param maxFailedAttempts consecutive failures that trigger a lock
 * @param lockDuration how long the account stays locked
 */
public record LockoutPolicy(int maxFailedAttempts, Duration lockDuration) {}
