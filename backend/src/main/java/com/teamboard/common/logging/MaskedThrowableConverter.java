package com.teamboard.common.logging;

import ch.qos.logback.classic.pattern.ExtendedThrowableProxyConverter;
import ch.qos.logback.classic.spi.IThrowableProxy;

/**
 * Logback {@code %maskedEx} conversion word. Exception messages often embed the offending input
 * (e.g. a malformed token), so stack traces are masked too.
 */
public class MaskedThrowableConverter extends ExtendedThrowableProxyConverter {

  @Override
  protected String throwableProxyToString(IThrowableProxy throwableProxy) {
    return SensitiveDataMasker.mask(super.throwableProxyToString(throwableProxy));
  }
}
