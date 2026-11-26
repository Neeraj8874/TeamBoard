package com.teamboard.common.async;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class AsyncConfigTest {

  @Test
  void shouldLogFailedTaskByName_withoutItsArguments() throws Exception {
    Logger logger = (Logger) LoggerFactory.getLogger(AsyncConfig.class);
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
    Method method = Object.class.getMethod("toString");

    try {
      new AsyncConfig()
          .getAsyncUncaughtExceptionHandler()
          .handleUncaughtException(new IllegalStateException("smtp down"), method, "secret-token");
    } finally {
      logger.detachAppender(appender);
    }

    assertThat(appender.list)
        .singleElement()
        .satisfies(event -> {
          assertThat(event.getFormattedMessage())
              .contains("Object.toString")
              .doesNotContain("secret-token");
          assertThat(event.getThrowableProxy().getMessage()).isEqualTo("smtp down");
        });
  }
}
