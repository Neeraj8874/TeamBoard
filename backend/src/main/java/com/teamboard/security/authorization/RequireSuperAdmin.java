package com.teamboard.security.authorization;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Requires a platform super-admin, signed in as themselves (not impersonating, not an API key). The
 * flag is read from the database on every call ({@code users.is_super_admin}, which the application
 * can read but never write), never from the token.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireSuperAdmin {}
