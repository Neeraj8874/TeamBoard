package com.teamboard.common.web;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** Registers {@link RequestIdFilter} ahead of the Spring Security filter chain. */
@Configuration(proxyBeanMethods = false)
public class RequestIdFilterConfig {

  /**
   * Highest precedence so that authentication failures, rate-limit rejections and other
   * security-layer responses are already correlated with a request ID in logs and problems.
   */
  @Bean
  public FilterRegistrationBean<RequestIdFilter> requestIdFilterRegistration() {
    FilterRegistrationBean<RequestIdFilter> registration =
        new FilterRegistrationBean<>(new RequestIdFilter());
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
    return registration;
  }
}
