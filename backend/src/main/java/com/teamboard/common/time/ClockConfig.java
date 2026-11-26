package com.teamboard.common.time;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes a single UTC {@link Clock}. Every time-dependent decision (token expiry, lockout windows)
 * reads time from this bean so tests can pin it and no code depends on the host zone.
 */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}
