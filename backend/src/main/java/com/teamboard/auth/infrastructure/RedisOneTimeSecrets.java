package com.teamboard.auth.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamboard.common.crypto.SecureTokenGenerator;
import com.teamboard.common.crypto.TokenHashing;
import java.time.Duration;
import java.util.Optional;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Short-lived single-use secrets in Redis: the client gets a random 256-bit value, Redis holds a
 * JSON payload under the value's SHA-256, with a TTL. A Redis dump therefore yields no usable
 * secret, and expiry needs no cleanup job.
 */
@Component
class RedisOneTimeSecrets {

  private final StringRedisTemplate redis;
  private final ObjectMapper json;
  private final SecureTokenGenerator generator;

  RedisOneTimeSecrets(
      StringRedisTemplate redis, ObjectMapper json, SecureTokenGenerator generator) {
    this.redis = redis;
    this.json = json;
    this.generator = generator;
  }

  /** Stores {@code payload} under a fresh secret and returns the raw secret. */
  String issue(String prefix, Object payload, Duration ttl) {
    String raw = generator.newToken();
    redis.opsForValue().set(key(prefix, raw), write(payload), ttl);
    return raw;
  }

  <T> Optional<T> find(String prefix, String raw, Class<T> type) {
    return Optional.ofNullable(redis.opsForValue().get(key(prefix, raw))).map(v -> read(v, type));
  }

  /** Atomically reads and deletes (GETDEL): at most one caller ever gets the payload. */
  <T> Optional<T> take(String prefix, String raw, Class<T> type) {
    return Optional.ofNullable(redis.opsForValue().getAndDelete(key(prefix, raw)))
        .map(v -> read(v, type));
  }

  /** Deletes the secret; whether this call deleted it. */
  boolean delete(String prefix, String raw) {
    return Boolean.TRUE.equals(redis.delete(key(prefix, raw)));
  }

  private static String key(String prefix, String raw) {
    return prefix + TokenHashing.sha256Hex(raw);
  }

  private String write(Object payload) {
    try {
      return json.writeValueAsString(payload);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Cannot serialise one-time secret payload", e);
    }
  }

  private <T> T read(String value, Class<T> type) {
    try {
      return json.readValue(value, type);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Corrupt one-time secret payload", e);
    }
  }
}
