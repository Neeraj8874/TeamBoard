package com.teamboard.security.config;

import org.springframework.security.web.csrf.CsrfException;

/** A state-changing request came from (or failed to name) an origin outside the allow-list. */
public class UntrustedOriginException extends CsrfException {

  private static final long serialVersionUID = 1L;

  public UntrustedOriginException() {
    super("Origin header missing or not allowed");
  }
}
