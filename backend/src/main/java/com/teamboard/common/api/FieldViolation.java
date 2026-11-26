package com.teamboard.common.api;

/**
 * One failed validation constraint, as reported in a problem's {@code errors} array.
 *
 * @param field the request field path, e.g. {@code email}
 * @param message the human-readable constraint message (never the rejected value)
 */
public record FieldViolation(String field, String message) {}
