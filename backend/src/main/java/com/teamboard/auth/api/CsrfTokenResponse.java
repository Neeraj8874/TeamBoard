package com.teamboard.auth.api;

/**
 * @param headerName the header to echo the token in ({@code X-XSRF-TOKEN})
 * @param token the token value
 */
public record CsrfTokenResponse(String headerName, String token) {}
