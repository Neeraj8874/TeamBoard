package com.teamboard.security.ratelimit;

import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.redis.lettuce.Bucket4jLettuce;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import java.time.Duration;
import org.springframework.boot.autoconfigure.data.redis.RedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Wires Bucket4j to the application's Redis and registers the IP rate-limit interceptor. */
@Configuration(proxyBeanMethods = false)
public class RateLimitConfig {

  /** Idle buckets are dropped from Redis shortly after they would have refilled completely. */
  private static final Duration BUCKET_EXPIRY_MARGIN = Duration.ofSeconds(10);

  private static final String DEFAULT_REDIS_USER = "default";

  /**
   * A dedicated Lettuce client for Bucket4j, which needs a {@code byte[]} codec. It reuses Spring
   * Boot's {@code spring.data.redis.*} settings, so there is one Redis configuration.
   */
  @Bean(destroyMethod = "shutdown")
  public RedisClient rateLimitRedisClient(RedisProperties redis) {
    RedisURI.Builder uri =
        RedisURI.Builder.redis(redis.getHost(), redis.getPort())
            .withSsl(redis.getSsl().isEnabled());
    if (redis.getPassword() != null) {
      String user = redis.getUsername() == null ? DEFAULT_REDIS_USER : redis.getUsername();
      uri.withAuthentication(user, redis.getPassword());
    }
    if (redis.getTimeout() != null) {
      uri.withTimeout(redis.getTimeout());
    }
    return RedisClient.create(uri.build());
  }

  @Bean
  public ProxyManager<byte[]> rateLimitBuckets(RedisClient rateLimitRedisClient) {
    return Bucket4jLettuce.casBasedBuilder(rateLimitRedisClient)
        .expirationAfterWrite(
            ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(BUCKET_EXPIRY_MARGIN))
        .build();
  }

  @Bean
  public RateLimiter rateLimiter(
      ProxyManager<byte[]> rateLimitBuckets, RateLimitProperties properties) {
    return new Bucket4jRedisRateLimiter(rateLimitBuckets, properties);
  }

  @Bean
  public WebMvcConfigurer rateLimitInterceptorRegistration(RateLimiter rateLimiter) {
    RateLimitInterceptor interceptor = new RateLimitInterceptor(rateLimiter);
    return new WebMvcConfigurer() {
      @Override
      public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor);
      }
    };
  }
}
