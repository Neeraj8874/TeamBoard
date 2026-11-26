package com.teamboard.common.async;

import java.lang.reflect.Method;
import java.util.Arrays;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables {@code @Async} (outgoing mail, so SMTP latency never shows in auth response times) and
 * {@code @Scheduled} (expired-token purging). With virtual threads enabled, Spring Boot's
 * auto-configured executor runs each task on its own virtual thread.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
@EnableScheduling
public class AsyncConfig implements AsyncConfigurer {

  private static final Logger LOG = LoggerFactory.getLogger(AsyncConfig.class);

  /** Failures of fire-and-forget work are logged with the method name; arguments never are. */
  @Override
  public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
    return AsyncConfig::logFailure;
  }

  private static void logFailure(Throwable failure, Method method, Object... arguments) {
    LOG.error(
        "Asynchronous task {}.{} failed ({} arguments withheld)",
        method.getDeclaringClass().getSimpleName(),
        method.getName(),
        Arrays.asList(arguments).size(),
        failure);
  }
}
