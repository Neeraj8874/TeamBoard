package com.teamboard.common.logging;

import com.fasterxml.jackson.core.JsonStreamContext;
import net.logstash.logback.mask.ValueMasker;

/**
 * Plugs {@link SensitiveDataMasker} into the logstash JSON encoder, so every string value (message,
 * MDC entries, stack trace) is masked with the same rules as the console output.
 */
public class SensitiveValueMasker implements ValueMasker {

  /**
   * Returns the masked value, or {@code null} when nothing needed masking. The {@code null}
   * contract comes from {@link ValueMasker} ("leave the value as is"); it is not a lookup miss.
   */
  @Override
  public Object mask(JsonStreamContext context, Object value) {
    if (!(value instanceof CharSequence text)) {
      return null;
    }
    String original = text.toString();
    String masked = SensitiveDataMasker.mask(original);
    return masked.equals(original) ? null : masked;
  }
}
