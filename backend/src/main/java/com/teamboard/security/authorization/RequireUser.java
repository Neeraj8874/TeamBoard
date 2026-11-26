package com.teamboard.security.authorization;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Requires a signed-in <em>person</em>: a valid access token (an impersonation token included). An
 * API key is refused (403) even though it is authenticated: keys act only inside their org, through
 * {@link RequirePermission}, and never on account-level endpoints. An anonymous caller gets 401.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("principal instanceof T(com.teamboard.security.authentication.AuthenticatedUser)")
public @interface RequireUser {}
