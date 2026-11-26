package com.teamboard.security.authorization;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Sudo mode: the caller's session must have proved the password within the recent-authentication
 * window (10 minutes), by logging in or via {@code POST /api/sessions/current/reauthenticate}.
 * Otherwise the call fails with {@code 403 reauthentication-required}.
 *
 * <p>An addition to, never a replacement for, {@link RequirePermission} or {@code @PreAuthorize}.
 * It runs after them, so a non-member still gets 404 and a member without the permission 403 before
 * being asked for their password.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresRecentAuth {}
