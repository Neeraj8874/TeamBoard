package com.teamboard.security.authorization;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a security-settings endpoint (or a whole controller of them): a super-admin impersonating
 * someone gets {@code 403 not-allowed-while-impersonating}. Covers sessions, password, email, MFA,
 * linked providers, API keys, invitation acceptance and the admin API itself. Sudo-mode endpoints
 * ({@link RequiresRecentAuth}) are closed to impersonators as well.
 *
 * <p>An addition to the endpoint's own authorization check, never a replacement.
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface NotWhileImpersonating {}
