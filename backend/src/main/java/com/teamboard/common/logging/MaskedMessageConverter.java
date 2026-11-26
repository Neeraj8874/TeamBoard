package com.teamboard.common.logging;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

/** Logback {@code %maskedMsg} conversion word: the formatted message with secrets redacted. */
public class MaskedMessageConverter extends MessageConverter {

  @Override
  public String convert(ILoggingEvent event) {
    return SensitiveDataMasker.mask(super.convert(event));
  }
}
