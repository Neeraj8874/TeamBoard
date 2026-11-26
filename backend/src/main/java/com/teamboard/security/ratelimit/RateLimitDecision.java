package com.teamboard.security.ratelimit;

import java.time.Duration;

/**
 * Outcome of one rate-limit check, with what the {@code RateLimit-*} headers need.
 *
 * @param allowed whether the request may proceed
 * @param limit bucket capacity
 * @param remaining requests left in the bucket
 * @param resetAfter time until the bucket is full again
 * @param retryAfter when rejected, time until one request is allowed again
 */
public record RateLimitDecision(
    boolean allowed, long limit, long remaining, Duration resetAfter, Duration retryAfter) {}
