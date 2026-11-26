package com.teamboard.common.id;

import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * RFC 9562 version 7 UUIDs: a 48-bit Unix millisecond timestamp followed by 74 random bits.
 *
 * <p>Time ordering keeps B-tree primary-key inserts append-mostly. The random part comes from
 * {@link SecureRandom} because identifiers appear in URLs and must not be guessable from their
 * neighbours (IDOR defence in depth; authorization is still checked on every access).
 */
@Component
public class UuidV7Generator implements IdGenerator {

  private static final int TIMESTAMP_SHIFT = 16;
  private static final long VERSION_7 = 0x7000L;
  private static final long RANDOM_A_MASK = 0x0FFFL;
  private static final long VARIANT_MASK = 0x3FFF_FFFF_FFFF_FFFFL;
  private static final long VARIANT_RFC_9562 = 0x8000_0000_0000_0000L;
  private static final int RANDOM_BYTES = 10;

  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  public UuidV7Generator(Clock clock) {
    this.clock = clock;
  }

  @Override
  public UUID newId() {
    byte[] randomBytes = new byte[RANDOM_BYTES];
    random.nextBytes(randomBytes);
    ByteBuffer buffer = ByteBuffer.wrap(randomBytes);
    long randomA = buffer.getShort() & RANDOM_A_MASK;
    long randomB = buffer.getLong();
    long mostSignificant = clock.millis() << TIMESTAMP_SHIFT | VERSION_7 | randomA;
    long leastSignificant = randomB & VARIANT_MASK | VARIANT_RFC_9562;
    return new UUID(mostSignificant, leastSignificant);
  }
}
